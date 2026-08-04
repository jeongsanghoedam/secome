package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.ProjectInterviewAnswer;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 추가 조사 라운드의 문답을 기존 인터뷰 뒤에 이어 붙인다.
 *
 * <p>AI 를 부르지 않아 {@code ai} 를 import 하지 않는다 — 질문 추천(ai 소유)과 갈라 두는 이유가
 * 그것이다. 인터뷰는 project 소유라 리포지토리를 직접 쓰는 것이 규칙에 맞다(타 도메인용 창구인
 * {@link ProjectInterviewQueryService} 와는 별개다).
 */
@Service
@RequiredArgsConstructor
public class ProjectInterviewAppendService {

    private final ProjectRepository projectRepository;
    private final ProjectInterviewAnswerRepository projectInterviewAnswerRepository;
    private final ProjectMemberService projectMemberService;

    /**
     * 노출된 질문 전부를 받아 저장하고, 누적 문답 수를 돌려준다.
     *
     * <p><b>같은 질문을 다시 보내도 결과가 같다(멱등).</b> 재시도·더블클릭이 정상 사용 패턴인
     * 저장 API 라 중복을 오류가 아니라 무시·완성으로 다룬다. 특히 <b>중복 제거가 상한 검사보다
     * 먼저</b>다 — 순서가 반대면 가득 찬 프로젝트에 성공한 배치를 재전송했을 때 409 가 나와
     * 멱등 계약이 깨진다. 올바른 결과는 아무것도 하지 않고 현재 개수를 돌려주는 것이다.
     *
     * <p>상한·중복 검사와 저장 사이가 read-then-write 라 <b>프로젝트 행을 잠근 한 트랜잭션</b>으로
     * 묶는다. 초대 코드 합류의 정원 검사가 같은 문제를 같은 방법으로 이미 풀었다. 트랜잭션 안은
     * 순수 DB 작업뿐이라(AI 호출이 없다) 잠금이 짧다.
     *
     * <p>리더 전용이다 — 인터뷰는 프로젝트 정의를 바꾸는 일이고 생성 흐름의 연장이라 생성자
     * 소관이다. 조회 성격인 질문 추천이 멤버면 되는 것과 권한이 다른 게 의도다.
     */
    @Transactional
    public int appendAnswers(Long projectId, Long requesterId, List<AppendInterviewAnswerCommand> commands) {
        // 잠금 조회가 문답 조회보다 먼저여야 한다 — 뒤집히면 읽고 나서 잠그는 꼴이라 잠금이 무의미해진다.
        // 프로젝트가 없으면 여기서 404 로 끝나 존재 확인을 겸한다.
        projectRepository.findWithLockById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        projectMemberService.requireLeader(projectId, requesterId);

        // 한 번만 읽어 세 가지에 쓴다 — 누적 개수, sort_order 시작점, 중복 검사.
        // 상한이 30 이라 전체 로드가 count 쿼리보다 싸다.
        List<ProjectInterviewAnswer> existing =
                projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(projectId);

        List<Completion> toComplete = new ArrayList<>();
        List<AppendInterviewAnswerCommand> toCreate = new ArrayList<>();
        classify(dedupe(commands), existing, toComplete, toCreate);

        validateLimit(projectId, existing.size(), toCreate.size());

        // 여기서부터 상태를 바꾼다 — 상한 검사를 통과한 뒤여야 "초과면 저장 없음"이 성립한다.
        toComplete.forEach(completion -> completion.target().completeAnswer(completion.answerText()));
        save(projectId, existing, toCreate);

        return existing.size() + toCreate.size();
    }

    // 채울 빈 행과 채워 넣을 값. 분류와 적용을 나누느라 잠깐 들고 있는 쌍이다.
    private record Completion(ProjectInterviewAnswer target, String answerText) {
    }

    /**
     * 요청 안의 같은 질문을 하나로 줄인다 — <b>답이 있는 첫 원소를 채택</b>한다. 같은 화면에서
     * 같은 질문이 두 번 실려 오면 답한 쪽이 사용자의 의사다.
     */
    private static List<AppendInterviewAnswerCommand> dedupe(List<AppendInterviewAnswerCommand> commands) {
        Map<String, AppendInterviewAnswerCommand> byQuestion = new LinkedHashMap<>();
        for (AppendInterviewAnswerCommand command : commands) {
            AppendInterviewAnswerCommand kept = byQuestion.get(command.questionText());
            if (kept == null || (!isPresent(kept.answerText()) && isPresent(command.answerText()))) {
                byQuestion.put(command.questionText(), command);
            }
        }
        return List.copyOf(byQuestion.values());
    }

    /**
     * 기존 행과 대조해 신규 / 완성 / 무시로 가른다. 규칙은 넷이고 순서가 중요하다.
     *
     * <ul>
     *   <li>① 같은 질문에 답 있는 행이 하나라도 있으면 <b>무시</b> — append 는 덮어쓰지 않는다
     *   <li>② 빈 행만 있는데 이번에 답이 왔으면 <b>가장 앞선 빈 행 하나를 완성</b>. ①이 먼저라
     *       완성 뒤의 재시도는 ①로 흡수된다(멱등)
     *   <li>③ 빈 행만 있고 이번에도 답이 없으면 <b>무시</b> — 건너뜀 재전송은 no-op 이다
     *   <li>④ 기존에 없으면 <b>신규</b> — 답이 있든 건너뜀이든 저장한다
     * </ul>
     */
    private static void classify(List<AppendInterviewAnswerCommand> commands,
            List<ProjectInterviewAnswer> existing,
            List<Completion> toComplete,
            List<AppendInterviewAnswerCommand> toCreate) {
        for (AppendInterviewAnswerCommand command : commands) {
            List<ProjectInterviewAnswer> sameQuestion = existing.stream()
                    .filter(answer -> command.questionText().equals(answer.getQuestionText()))
                    .toList();

            if (sameQuestion.isEmpty()) {
                toCreate.add(command);                                       // ④
            } else if (sameQuestion.stream().noneMatch(ProjectInterviewAnswer::hasAnswer)
                    && isPresent(command.answerText())) {
                // 목록이 sort_order 순이라 getFirst() 가 "가장 앞선 빈 행"이다 — 빈 행이 여럿이어도 결정적이다
                toComplete.add(new Completion(sameQuestion.getFirst(), command.answerText().trim()));   // ②
            }
            // ①·③ 은 아무것도 하지 않는다
        }
    }

    // 완성은 행이 늘지 않아 상한과 무관하다. 세는 기준은 물리 행 수 하나 — 건너뜀 행도,
    // 질문 문구가 없는 레거시 행도 포함한다.
    private static void validateLimit(Long projectId, int existingCount, int creatingCount) {
        if (existingCount + creatingCount > ProjectInterviewPolicy.MAX_ANSWER_COUNT) {
            throw new InterviewAnswerLimitExceededException(projectId, existingCount, creatingCount);
        }
    }

    // sort_order 는 기존 최대값 다음부터 이어 붙인다 — 전체 목록이 인터뷰 진행 순서를 유지해야
    // AI 페이로드가 문답의 맥락을 보존한다.
    private void save(Long projectId, List<ProjectInterviewAnswer> existing,
            List<AppendInterviewAnswerCommand> toCreate) {
        int nextSortOrder = existing.stream()
                .mapToInt(ProjectInterviewAnswer::getSortOrder)
                .max()
                .orElse(-1) + 1;

        for (AppendInterviewAnswerCommand command : toCreate) {
            projectInterviewAnswerRepository.save(ProjectInterviewAnswer.create(
                    projectId, command.questionText(), trimmed(command.answerText()), nextSortOrder++));
        }
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    // 건너뜀은 null 로 통일해 저장한다 — 공백만 남은 답변과 "답 없음"을 같은 상태로 둔다.
    private static String trimmed(String value) {
        return isPresent(value) ? value.trim() : null;
    }
}

package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectInterviewAnswer;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectInterviewAppendServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long LEADER_ID = 10L;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectInterviewAnswerRepository projectInterviewAnswerRepository;

    @Mock
    private ProjectMemberService projectMemberService;

    @InjectMocks
    private ProjectInterviewAppendService projectInterviewAppendService;

    private void 프로젝트가_있고_리더다(ProjectInterviewAnswer... existing) {
        given(projectRepository.findWithLockById(PROJECT_ID))
                .willReturn(Optional.of(Project.create(LEADER_ID, "세컴 회의 비서", "설명")));
        given(projectInterviewAnswerRepository.findByProjectIdOrderBySortOrderAsc(PROJECT_ID))
                .willReturn(new ArrayList<>(List.of(existing)));
    }

    private static ProjectInterviewAnswer 행(String questionText, String answerText, int sortOrder) {
        return ProjectInterviewAnswer.create(PROJECT_ID, questionText, answerText, sortOrder);
    }

    private static AppendInterviewAnswerCommand 요청(String questionText, String answerText) {
        return new AppendInterviewAnswerCommand(questionText, answerText);
    }

    private int append(AppendInterviewAnswerCommand... commands) {
        return projectInterviewAppendService.appendAnswers(PROJECT_ID, LEADER_ID, List.of(commands));
    }

    private List<ProjectInterviewAnswer> 저장된_행() {
        ArgumentCaptor<ProjectInterviewAnswer> captor = ArgumentCaptor.forClass(ProjectInterviewAnswer.class);
        verify(projectInterviewAnswerRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        return captor.getAllValues();
    }

    @Test
    @DisplayName("기존 문답 뒤에 sort_order 를 이어 붙인다")
    void 이어붙임() {
        프로젝트가_있고_리더다(행("Q1", "A1", 0), 행("Q2", "A2", 1), 행("Q3", "A3", 2));

        int total = append(요청("Q4", "A4"), 요청("Q5", "A5"));

        assertThat(저장된_행())
                .extracting(ProjectInterviewAnswer::getQuestionText, ProjectInterviewAnswer::getSortOrder)
                .containsExactly(tuple("Q4", 3), tuple("Q5", 4));
        assertThat(total).isEqualTo(5);
    }

    @Test
    @DisplayName("잠금 조회가 문답 조회보다 먼저다 - 뒤집히면 읽고 나서 잠그는 꼴이라 잠금이 무의미해진다")
    void 잠금_순서() {
        프로젝트가_있고_리더다();

        append(요청("Q1", "A1"));

        InOrder order = inOrder(projectRepository, projectInterviewAnswerRepository);
        order.verify(projectRepository).findWithLockById(PROJECT_ID);
        order.verify(projectInterviewAnswerRepository).findByProjectIdOrderBySortOrderAsc(PROJECT_ID);
    }

    @Test
    @DisplayName("건너뛴 질문도 빈 답변 행으로 저장한다 - 재추천을 막는 근거다")
    void 건너뜀_저장() {
        프로젝트가_있고_리더다();

        int total = append(요청("답한 질문", "답변"), 요청("null 건너뜀", null), 요청("공백 건너뜀", "   "));

        assertThat(저장된_행())
                .extracting(ProjectInterviewAnswer::getQuestionText, ProjectInterviewAnswer::getAnswerText)
                // 공백만 남은 답변은 null 로 통일해 "답 없음"과 같은 상태로 둔다
                .containsExactly(tuple("답한 질문", "답변"), tuple("null 건너뜀", null), tuple("공백 건너뜀", null));
        assertThat(total).isEqualTo(3);
    }

    @Test
    @DisplayName("건너뛴 행에 뒤늦게 온 답은 그 행을 채운다 - 행 수는 늘지 않는다")
    void 완성() {
        ProjectInterviewAnswer 빈행 = 행("건너뛴 질문", null, 0);
        프로젝트가_있고_리더다(빈행);

        int total = append(요청("건너뛴 질문", "뒤늦은 답"));

        assertThat(빈행.getAnswerText()).isEqualTo("뒤늦은 답");
        verify(projectInterviewAnswerRepository, never()).save(any());
        assertThat(total).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 질문의 빈 행이 여럿이면 가장 앞선 하나만 채운다")
    void 완성_결정성() {
        ProjectInterviewAnswer 앞행 = 행("건너뛴 질문", null, 0);
        ProjectInterviewAnswer 뒷행 = 행("건너뛴 질문", null, 1);
        프로젝트가_있고_리더다(앞행, 뒷행);

        append(요청("건너뛴 질문", "답"));

        assertThat(앞행.getAnswerText()).isEqualTo("답");
        assertThat(뒷행.getAnswerText()).isNull();
    }

    @Test
    @DisplayName("건너뜀을 다시 보내면 아무것도 하지 않는다 - 완성이 아니라 no-op")
    void 건너뜀_재전송_noop() {
        ProjectInterviewAnswer 빈행 = 행("건너뛴 질문", null, 0);
        프로젝트가_있고_리더다(빈행);

        int total = append(요청("건너뛴 질문", null));

        assertThat(빈행.getAnswerText()).isNull();
        verify(projectInterviewAnswerRepository, never()).save(any());
        assertThat(total).isEqualTo(1);
    }

    @Test
    @DisplayName("답이 있는 행은 덮어쓰지 않는다 - append 는 갱신하지 않는다")
    void 덮어쓰기_금지() {
        ProjectInterviewAnswer 답있는행 = 행("Q", "원래 답", 0);
        프로젝트가_있고_리더다(답있는행);

        append(요청("Q", "새 답"), 요청("Q2", null));

        assertThat(답있는행.getAnswerText()).isEqualTo("원래 답");
        assertThat(저장된_행()).extracting(ProjectInterviewAnswer::getQuestionText).containsExactly("Q2");
    }

    @Test
    @DisplayName("답 있는 행과 빈 행이 공존하면 빈 행도 채우지 않는다 - 무시가 완성을 이긴다")
    void 무시가_완성보다_우선() {
        ProjectInterviewAnswer 답있는행 = 행("Q", "원래 답", 0);
        ProjectInterviewAnswer 빈행 = 행("Q", null, 1);
        프로젝트가_있고_리더다(답있는행, 빈행);

        int total = append(요청("Q", "새 답"));

        assertThat(답있는행.getAnswerText()).isEqualTo("원래 답");
        assertThat(빈행.getAnswerText()).isNull();
        verify(projectInterviewAnswerRepository, never()).save(any());
        assertThat(total).isEqualTo(2);
    }

    @Test
    @DisplayName("요청 안에 같은 질문이 여럿이면 답이 있는 첫 원소를 채택한다")
    void 요청내_중복() {
        프로젝트가_있고_리더다();

        append(요청("Q", null), 요청("Q", "진짜 답"), 요청("Q", "나중 답"));

        assertThat(저장된_행())
                .extracting(ProjectInterviewAnswer::getQuestionText, ProjectInterviewAnswer::getAnswerText)
                .containsExactly(tuple("Q", "진짜 답"));
    }

    @Test
    @DisplayName("누적 30개를 넘으면 409 로 끝내고 아무것도 저장하지 않는다")
    void 상한_초과() {
        프로젝트가_있고_리더다(기존_행(29));

        assertThatThrownBy(() -> append(요청("새 질문1", "답"), 요청("새 질문2", "답")))
                .isInstanceOf(InterviewAnswerLimitExceededException.class);

        verify(projectInterviewAnswerRepository, never()).save(any());
    }

    @Test
    @DisplayName("건너뜀 행도 상한에 포함한다 - 프롬프트에 실리는 슬롯이라 함께 센다")
    void 상한_건너뜀_포함() {
        // 30행 전부 건너뜀(빈 답변)이어도 가득 찬 것이다
        ProjectInterviewAnswer[] 빈행들 = IntStream.range(0, 30)
                .mapToObj(i -> 행("건너뛴 질문" + i, null, i))
                .toArray(ProjectInterviewAnswer[]::new);
        프로젝트가_있고_리더다(빈행들);

        assertThatThrownBy(() -> append(요청("새 질문", "답")))
                .isInstanceOf(InterviewAnswerLimitExceededException.class);
    }

    @Test
    @DisplayName("가득 찬 상태에서 성공한 배치를 재전송하면 409 가 아니라 no-op 이다")
    void 가득참_재전송_멱등() {
        프로젝트가_있고_리더다(기존_행(30));

        // 중복 제거가 상한 검사보다 먼저라 신규 행이 0 이 되고, 그래서 상한을 건드리지 않는다
        int total = append(요청("Q0", "A0"), 요청("Q1", "A1"));

        assertThat(total).isEqualTo(30);
        verify(projectInterviewAnswerRepository, never()).save(any());
    }

    @Test
    @DisplayName("완성은 행이 늘지 않아 가득 찬 상태에서도 통과한다")
    void 가득참_완성_허용() {
        ProjectInterviewAnswer[] 행들 = IntStream.range(0, 30)
                .mapToObj(i -> 행("Q" + i, i == 0 ? null : "A" + i, i))
                .toArray(ProjectInterviewAnswer[]::new);
        프로젝트가_있고_리더다(행들);

        int total = append(요청("Q0", "뒤늦은 답"));

        assertThat(행들[0].getAnswerText()).isEqualTo("뒤늦은 답");
        assertThat(total).isEqualTo(30);
    }

    @Test
    @DisplayName("없는 프로젝트면 404 로 끝낸다")
    void 프로젝트_없음() {
        given(projectRepository.findWithLockById(PROJECT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> append(요청("Q", "A")))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(projectInterviewAnswerRepository, never()).save(any());
    }

    @Test
    @DisplayName("리더가 아니면 저장하지 않는다")
    void 리더_아님() {
        given(projectRepository.findWithLockById(PROJECT_ID))
                .willReturn(Optional.of(Project.create(LEADER_ID, "세컴 회의 비서", "설명")));
        willThrow(new NotProjectLeaderException(99L))
                .given(projectMemberService).requireLeader(PROJECT_ID, LEADER_ID);

        assertThatThrownBy(() -> append(요청("Q", "A")))
                .isInstanceOf(NotProjectLeaderException.class);

        verify(projectInterviewAnswerRepository, never()).save(any());
    }

    private static ProjectInterviewAnswer[] 기존_행(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> 행("Q" + i, "A" + i, i))
                .toArray(ProjectInterviewAnswer[]::new);
    }
}

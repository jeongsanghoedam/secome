package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectImage;
import com.ssafy.secome.project.domain.ProjectRepository;
import com.ssafy.secome.support.storage.FileContent;
import com.ssafy.secome.support.storage.FileStorage;
import com.ssafy.secome.support.storage.FileStorageException;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectImageService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberService projectMemberService;
    private final FileStorage fileStorage;

    /**
     * 프로젝트 멤버가 대표 이미지를 올린다. 이미 있으면 새 파일로 바꾸고 옛 파일을 지운다.
     *
     * <p>프로젝트 존재 → 멤버 권한 순으로 검증한다. "없는 프로젝트"와 "권한 없음"을 구분해서
     * 알려주려는 것으로, {@link ProjectUpdateService} 와 같은 순서다.
     */
    @Transactional
    public URI changeImage(ChangeProjectImageCommand command) {
        Project project = projectRepository.findById(command.projectId())
                .orElseThrow(() -> new ProjectNotFoundException(command.projectId()));

        projectMemberService.requireMember(command.projectId(), command.requesterId());

        ProjectImage image = ProjectImage.of(command.bytes());
        String previousKey = project.getImageKey();
        String newKey = newObjectKey(command.projectId(), image.extension());

        // 저장 → DB → 옛 파일 삭제 순서다. 저장이 먼저여야 DB 가 없는 파일을 가리키지 않고,
        // 삭제가 마지막이어야 아직 참조 중인 파일을 지우지 않는다. 반대로 저장이 성공하고 DB 가
        // 실패하면 새 파일이 고아로 남는데, 그건 받아들이기로 한 값이다(ADR 0016).
        fileStorage.store(newKey, new FileContent(
                new ByteArrayInputStream(image.bytes()), image.contentType(), image.size()));
        project.changeImage(newKey);
        deleteQuietly(previousKey);

        return fileStorage.publicUrl(newKey);
    }

    // UUID 를 섞는다. 이 버킷은 파일 단위 접근 제어가 없어서 키를 추측할 수 없다는 것이 유일한
    // 보호막이다(ADR 0016). 교체할 때마다 키가 바뀌므로 무기한 캐시 헤더도 안전해진다.
    private String newObjectKey(Long projectId, String extension) {
        return "projects/" + projectId + "/image/" + UUID.randomUUID() + "." + extension;
    }

    // 새 이미지가 올라갔으면 교체는 성공한 것이다. 옛 파일이 남는 것은 용량만 새는 문제라
    // 유스케이스를 실패시키지 않는다 — 실패를 예외로 볼지 정하는 것은 부르는 쪽의 몫이고,
    // 여기서 그 판단을 한다(ADR 0013).
    private void deleteQuietly(String previousKey) {
        if (previousKey == null) {
            return;
        }
        try {
            fileStorage.delete(previousKey);
        } catch (FileStorageException e) {
            log.warn("옛 대표 이미지를 지우지 못했습니다. 파일이 남습니다: {}", previousKey, e);
        }
    }
}

package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectRepository;
import com.ssafy.secome.project.domain.UnsupportedProjectImageTypeException;
import com.ssafy.secome.support.storage.FileContent;
import com.ssafy.secome.support.storage.FileStorage;
import com.ssafy.secome.support.storage.FileStorageException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectImageServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long REQUESTER_ID = 10L;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberService projectMemberService;

    @Mock
    private FileStorage fileStorage;

    @InjectMocks
    private ProjectImageService projectImageService;

    private static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3};
    }

    private ChangeProjectImageCommand command() {
        return new ChangeProjectImageCommand(PROJECT_ID, REQUESTER_ID, png());
    }

    private Project 프로젝트() {
        return Project.create(REQUESTER_ID, "프로젝트", "설명");
    }

    @Test
    @DisplayName("멤버가 올리면 새 키에 저장되고 그 키가 프로젝트에 붙는다")
    void 대표_이미지_등록_성공() {
        Project project = 프로젝트();
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(project));
        given(fileStorage.publicUrl(anyString())).willReturn(URI.create("https://secome.io/upload/k"));

        URI url = projectImageService.changeImage(command());

        verify(projectMemberService).requireMember(PROJECT_ID, REQUESTER_ID);
        assertThat(project.getImageKey()).isNotNull();
        assertThat(url).hasToString("https://secome.io/upload/k");
    }

    @Test
    @DisplayName("저장 요청에 판별된 Content-Type 과 길이가 실린다")
    void 저장_요청_내용() {
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(프로젝트()));
        given(fileStorage.publicUrl(anyString())).willReturn(URI.create("https://secome.io/upload/k"));

        projectImageService.changeImage(command());

        ArgumentCaptor<FileContent> captor = ArgumentCaptor.forClass(FileContent.class);
        verify(fileStorage).store(anyString(), captor.capture());
        assertThat(captor.getValue().contentType()).isEqualTo("image/png");
        assertThat(captor.getValue().size()).isEqualTo(png().length);
    }

    @Test
    @DisplayName("키에 프로젝트 ID·확장자가 들어가고 UUID 로 매번 달라진다")
    void 키는_매번_다르다() {
        Project project = 프로젝트();
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(project));
        given(fileStorage.publicUrl(anyString())).willReturn(URI.create("https://secome.io/upload/k"));

        projectImageService.changeImage(command());
        String first = project.getImageKey();
        projectImageService.changeImage(command());
        String second = project.getImageKey();

        assertThat(first).startsWith("projects/1/image/").endsWith(".png");
        // 같은 키에 덮어쓰면 무기한 캐시 헤더 때문에 낡은 이미지가 남는다.
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    @DisplayName("교체하면 옛 파일을 지운다")
    void 교체하면_옛_파일을_지운다() {
        Project project = 프로젝트();
        project.changeImage("projects/1/image/old.png");
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(project));
        given(fileStorage.publicUrl(anyString())).willReturn(URI.create("https://secome.io/upload/k"));

        projectImageService.changeImage(command());

        verify(fileStorage).delete("projects/1/image/old.png");
    }

    @Test
    @DisplayName("처음 등록이면 지울 것이 없으므로 삭제를 부르지 않는다")
    void 처음_등록이면_삭제하지_않는다() {
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(프로젝트()));
        given(fileStorage.publicUrl(anyString())).willReturn(URI.create("https://secome.io/upload/k"));

        projectImageService.changeImage(command());

        verify(fileStorage, never()).delete(anyString());
    }

    @Test
    @DisplayName("옛 파일 삭제가 실패해도 교체는 성공한다 — 용량만 새고 기능은 정상이다")
    void 삭제_실패는_유스케이스를_실패시키지_않는다() {
        Project project = 프로젝트();
        project.changeImage("projects/1/image/old.png");
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(project));
        given(fileStorage.publicUrl(anyString())).willReturn(URI.create("https://secome.io/upload/k"));
        willThrow(new FileStorageException("연결 끊김", new RuntimeException()))
                .given(fileStorage).delete(anyString());

        assertThatCode(() -> projectImageService.changeImage(command())).doesNotThrowAnyException();
        assertThat(project.getImageKey()).doesNotContain("old");
    }

    @Test
    @DisplayName("이미지가 아니면 저장소를 부르지 않는다")
    void 형식이_틀리면_저장하지_않는다() {
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(프로젝트()));
        byte[] html = "<html></html>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> projectImageService.changeImage(
                new ChangeProjectImageCommand(PROJECT_ID, REQUESTER_ID, html)))
                .isInstanceOf(UnsupportedProjectImageTypeException.class);

        verify(fileStorage, never()).store(anyString(), any(FileContent.class));
    }

    @Test
    @DisplayName("없는 프로젝트면 권한을 보기 전에 404 다")
    void 없는_프로젝트면_404() {
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectImageService.changeImage(command()))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(projectMemberService, never()).requireMember(any(), any());
    }

    @Test
    @DisplayName("멤버가 아니면 저장소를 부르지 않는다")
    void 멤버가_아니면_저장하지_않는다() {
        given(projectRepository.findById(PROJECT_ID)).willReturn(Optional.of(프로젝트()));
        willThrow(new NotProjectMemberException(REQUESTER_ID))
                .given(projectMemberService).requireMember(PROJECT_ID, REQUESTER_ID);

        assertThatThrownBy(() -> projectImageService.changeImage(command()))
                .isInstanceOf(NotProjectMemberException.class);

        verify(fileStorage, never()).store(anyString(), any(FileContent.class));
    }
}

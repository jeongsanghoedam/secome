package com.ssafy.secome.graph.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.folder.application.FolderNode;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingReferenceDocument;
import com.ssafy.secome.meeting.domain.MeetingReferenceDocumentRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.minutes.domain.MeetingMinutes;
import com.ssafy.secome.minutes.domain.MeetingMinutesRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class GraphServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 10L;
    private static final UUID FOLDER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DOC_A_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID DOC_B_ID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectMembershipReader projectMembershipReader;
    @Mock private FolderReader folderReader;
    @Mock private DocumentRepository documentRepository;
    @Mock private MeetingRepository meetingRepository;
    @Mock private MeetingMinutesRepository meetingMinutesRepository;
    @Mock private MeetingReferenceDocumentRepository meetingReferenceDocumentRepository;

    @InjectMocks
    private GraphService graphService;

    @Test
    @DisplayName("프로젝트가 없으면 ProjectNotFoundException")
    void 프로젝트_없음() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(false);

        assertThatThrownBy(() -> graphService.getGraph(PROJECT_ID, MEMBER_ID))
                .isInstanceOf(ProjectNotFoundException.class);
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 NotProjectMemberException")
    void 멤버_아님() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);
        when(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).thenReturn(false);

        assertThatThrownBy(() -> graphService.getGraph(PROJECT_ID, MEMBER_ID))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("문서·폴더가 없으면 빈 그래프를 돌려준다")
    void 빈_프로젝트() {
        givenProjectAndMember();
        when(folderReader.nodesOf(PROJECT_ID)).thenReturn(List.of());
        when(documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(PROJECT_ID, null))
                .thenReturn(List.of());
        when(meetingRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of());

        GraphResult result = graphService.getGraph(PROJECT_ID, MEMBER_ID);

        assertThat(result.nodes()).isEmpty();
        assertThat(result.links()).isEmpty();
    }

    @Test
    @DisplayName("폴더 소속은 HIERARCHY, 위키링크는 REFERENCE 엣지가 된다")
    void 구조와_참조_엣지() {
        givenProjectAndMember();
        when(folderReader.nodesOf(PROJECT_ID))
                .thenReturn(List.of(new FolderNode(FOLDER_ID, null, "설계")));
        Document docA = document(DOC_A_ID, "API 명세", "<p>[[회의 정리]] 참고</p>", FOLDER_ID);
        Document docB = document(DOC_B_ID, "회의 정리", "<p>내용</p>", null);
        when(documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(PROJECT_ID, null))
                .thenReturn(List.of(docA, docB));
        when(meetingRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of());

        GraphResult result = graphService.getGraph(PROJECT_ID, MEMBER_ID);

        assertThat(result.nodes()).hasSize(3);
        assertThat(result.links()).containsExactlyInAnyOrder(
                new GraphLink("doc:" + DOC_A_ID, "folder:" + FOLDER_ID, GraphEdgeType.HIERARCHY, 3.0),
                new GraphLink("doc:" + DOC_A_ID, "doc:" + DOC_B_ID, GraphEdgeType.REFERENCE, 2.0));
    }

    @Test
    @DisplayName("회의 참조 문서는 그 회의의 회의록과 MEETING_REF 로 이어진다")
    void 회의록_엣지() {
        givenProjectAndMember();
        when(folderReader.nodesOf(PROJECT_ID)).thenReturn(List.of());
        Document doc = document(DOC_A_ID, "API 명세", "<p>명세 내용</p>", null);
        when(documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(PROJECT_ID, null))
                .thenReturn(List.of(doc));
        Meeting meeting = Meeting.create(PROJECT_ID, "주간 회의",
                Instant.now().plusSeconds(3600), Instant.now());
        ReflectionTestUtils.setField(meeting, "id", 100L);
        when(meetingRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of(meeting));
        MeetingMinutes minutes = MeetingMinutes.create(100L, "주간 회의록", "<p>회의 요약</p>", MEMBER_ID);
        ReflectionTestUtils.setField(minutes, "id", 200L);
        when(meetingMinutesRepository.findByMeetingIdIn(List.of(100L))).thenReturn(List.of(minutes));
        when(meetingReferenceDocumentRepository.findByMeetingIdIn(List.of(100L)))
                .thenReturn(List.of(MeetingReferenceDocument.create(100L, DOC_A_ID)));

        GraphResult result = graphService.getGraph(PROJECT_ID, MEMBER_ID);

        assertThat(result.links()).contains(
                new GraphLink("minutes:200", "doc:" + DOC_A_ID, GraphEdgeType.MEETING_REF, 2.0));
        // 회의록 노드의 refId 는 상세 페이지 라우팅에 쓰는 meetingId 다
        assertThat(result.nodes()).filteredOn(node -> node.type() == GraphNodeType.MINUTES)
                .singleElement()
                .satisfies(node -> assertThat(node.refId()).isEqualTo("100"));
    }

    @Test
    @DisplayName("공통 키워드가 2개 이상이면 KEYWORD 엣지가 되고 degree 에 반영된다")
    void 키워드_엣지와_degree() {
        givenProjectAndMember();
        when(folderReader.nodesOf(PROJECT_ID)).thenReturn(List.of());
        // 두 문서가 "로그인"·"토큰"을 공유하고, 서로 참조·같은 폴더는 아니다
        Document docA = document(DOC_A_ID, "로그인 설계", "<p>토큰 발급 흐름과 토큰 만료</p>", null);
        Document docB = document(DOC_B_ID, "로그인 회고", "<p>토큰 재발급 이슈</p>", null);
        when(documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(PROJECT_ID, null))
                .thenReturn(List.of(docA, docB));
        when(meetingRepository.findByProjectId(PROJECT_ID)).thenReturn(List.of());

        GraphResult result = graphService.getGraph(PROJECT_ID, MEMBER_ID);

        assertThat(result.links()).singleElement().satisfies(link -> {
            assertThat(link.type()).isEqualTo(GraphEdgeType.KEYWORD);
            assertThat(link.weight()).isGreaterThanOrEqualTo(1.0);
        });
        assertThat(result.nodes()).allSatisfy(node -> assertThat(node.degree()).isEqualTo(1));
    }

    private void givenProjectAndMember() {
        when(projectRepository.existsById(PROJECT_ID)).thenReturn(true);
        when(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).thenReturn(true);
    }

    // DB 채번 필드(id, updatedAt)만 리플렉션으로 채운다 — 정식 팩토리로 만들 수 없는 값이라서
    private Document document(UUID id, String title, String content, UUID folderId) {
        Document document = Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.SPECIFICATION)
                .title(title)
                .content(content)
                .authorId(MEMBER_ID)
                .folderId(folderId)
                .build();
        ReflectionTestUtils.setField(document, "id", id);
        ReflectionTestUtils.setField(document, "updatedAt", LocalDateTime.now());
        return document;
    }
}

package com.ssafy.secome.graph.application;

import com.ssafy.secome.document.domain.Document;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 프로젝트의 폴더·문서·회의록을 노드로, 소속·참조·키워드 유사도를 엣지로 엮는다.
 * 요청마다 전부 다시 계산한다 — 프로젝트당 문서 수백 개 규모에서는 이게 인덱스 유지보다 싸다.
 *
 * <p>휴지통에 있는 폴더·문서는 엔티티의 {@code @SQLRestriction} 이 자동으로 걸러 준다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GraphService {

    // 엣지 타입별 가중치. 프론트 물리 계수의 입력이므로 절대값보다 비율이 중요하다.
    private static final double HIERARCHY_WEIGHT = 3.0;
    private static final double REFERENCE_WEIGHT = 2.0;
    private static final double MEETING_REF_WEIGHT = 2.0;
    private static final int KEYWORDS_PER_NODE = 20;

    private final ProjectRepository projectRepository;
    private final ProjectMembershipReader projectMembershipReader;
    private final FolderReader folderReader;
    private final DocumentRepository documentRepository;
    private final MeetingRepository meetingRepository;
    private final MeetingMinutesRepository meetingMinutesRepository;
    private final MeetingReferenceDocumentRepository meetingReferenceDocumentRepository;

    /** 프로젝트 하나의 그래프 전체. 멤버가 아니면 아무것도 보여주지 않는다. */
    public GraphResult getGraph(Long projectId, Long memberId) {
        if (!projectRepository.existsById(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }
        if (!projectMembershipReader.isMember(projectId, memberId)) {
            throw new NotProjectMemberException(projectId, memberId);
        }

        List<FolderNode> folders = folderReader.nodesOf(projectId);
        List<Document> documents =
                documentRepository.findByProjectIdAndCategoryOrderByCreatedAtDesc(projectId, null);
        List<MeetingMinutes> minutes = minutesOf(projectId);
        List<MeetingReferenceDocument> meetingRefs = meetingReferencesOf(projectId, minutes);

        // 본문 평문은 REFERENCE 와 KEYWORD 두 군데서 쓰니 한 번만 만든다
        Map<UUID, String> plainTextByDocument = documents.stream()
                .collect(Collectors.toMap(Document::getId,
                        document -> HtmlTextExtractor.toPlainText(document.getContent())));

        List<GraphLink> links = new ArrayList<>();
        // 방향 무시 중복·자기 참조를 막는 기록. KEYWORD 단계에서 "이미 이어진 쌍" 판단에도 그대로 쓴다.
        Set<String> linkedPairs = new HashSet<>();

        addHierarchyLinks(folders, documents, links, linkedPairs);
        addReferenceLinks(documents, plainTextByDocument, links, linkedPairs);
        addMeetingRefLinks(minutes, meetingRefs, documents, links, linkedPairs);
        addKeywordLinks(documents, plainTextByDocument, minutes, links, linkedPairs);

        return new GraphResult(buildNodes(folders, documents, minutes, links), List.copyOf(links));
    }

    /** 프로젝트의 회의에 딸린 회의록. 회의가 없으면 조회하지 않는다(빈 IN 절 방지). */
    private List<MeetingMinutes> minutesOf(Long projectId) {
        List<Long> meetingIds = meetingRepository.findByProjectId(projectId).stream()
                .map(Meeting::getId)
                .toList();
        return meetingIds.isEmpty() ? List.of() : meetingMinutesRepository.findByMeetingIdIn(meetingIds);
    }

    /** 회의록이 있는 회의의 참고 문서만. 회의록 노드가 없으면 이을 상대가 없어 읽을 필요도 없다. */
    private List<MeetingReferenceDocument> meetingReferencesOf(Long projectId, List<MeetingMinutes> minutes) {
        List<Long> meetingIds = minutes.stream().map(MeetingMinutes::getMeetingId).toList();
        return meetingIds.isEmpty()
                ? List.of() : meetingReferenceDocumentRepository.findByMeetingIdIn(meetingIds);
    }

    // 폴더→상위폴더, 문서→소속폴더. 폴더 노드가 허브가 되어 같은 폴더 문서를 뭉치게 하는 축이다.
    private void addHierarchyLinks(List<FolderNode> folders, List<Document> documents,
            List<GraphLink> links, Set<String> linkedPairs) {
        Set<UUID> folderIds = folders.stream().map(FolderNode::id).collect(Collectors.toSet());
        for (FolderNode folder : folders) {
            if (folder.parentId() != null && folderIds.contains(folder.parentId())) {
                addLink(links, linkedPairs, folderNodeId(folder.id()), folderNodeId(folder.parentId()),
                        GraphEdgeType.HIERARCHY, HIERARCHY_WEIGHT);
            }
        }
        for (Document document : documents) {
            if (document.getFolderId() != null && folderIds.contains(document.getFolderId())) {
                addLink(links, linkedPairs, documentNodeId(document.getId()),
                        folderNodeId(document.getFolderId()), GraphEdgeType.HIERARCHY, HIERARCHY_WEIGHT);
            }
        }
    }

    // 본문의 [[제목]] 과 내부 <a href> 링크. 동명 문서는 최근에 수정한 쪽으로 해석한다.
    private void addReferenceLinks(List<Document> documents, Map<UUID, String> plainTextByDocument,
            List<GraphLink> links, Set<String> linkedPairs) {
        Map<String, UUID> documentIdByTitle = new HashMap<>();
        documents.stream()
                .sorted(Comparator.comparing(Document::getUpdatedAt).reversed())
                .forEach(document -> documentIdByTitle.putIfAbsent(
                        ReferenceParser.normalizeTitle(document.getTitle()), document.getId()));

        for (Document document : documents) {
            for (String title : ReferenceParser.wikiTitles(plainTextByDocument.get(document.getId()))) {
                UUID targetId = documentIdByTitle.get(title);
                if (targetId != null) {
                    addLink(links, linkedPairs, documentNodeId(document.getId()),
                            documentNodeId(targetId), GraphEdgeType.REFERENCE, REFERENCE_WEIGHT);
                }
            }
            // 링크 대상이 이 프로젝트 밖이거나 휴지통에 있으면 노드가 없으니 버린다
            for (UUID targetId : ReferenceParser.linkedDocumentIds(document.getContent())) {
                if (plainTextByDocument.containsKey(targetId)) {
                    addLink(links, linkedPairs, documentNodeId(document.getId()),
                            documentNodeId(targetId), GraphEdgeType.REFERENCE, REFERENCE_WEIGHT);
                }
            }
        }
    }

    // 회의가 참조한 문서 ↔ 그 회의의 회의록.
    private void addMeetingRefLinks(List<MeetingMinutes> minutes, List<MeetingReferenceDocument> meetingRefs,
            List<Document> documents, List<GraphLink> links, Set<String> linkedPairs) {
        Map<Long, Long> minutesIdByMeetingId = minutes.stream()
                .collect(Collectors.toMap(MeetingMinutes::getMeetingId, MeetingMinutes::getId));
        Set<UUID> documentIds = documents.stream().map(Document::getId).collect(Collectors.toSet());
        for (MeetingReferenceDocument ref : meetingRefs) {
            Long minutesId = minutesIdByMeetingId.get(ref.getMeetingId());
            if (minutesId != null && documentIds.contains(ref.getDocumentId())) {
                addLink(links, linkedPairs, minutesNodeId(minutesId),
                        documentNodeId(ref.getDocumentId()), GraphEdgeType.MEETING_REF, MEETING_REF_WEIGHT);
            }
        }
    }

    // 공통 키워드 기반 유사도. 이미 구조·참조로 이어진 쌍은 KeywordEdgeBuilder 가 건너뛴다.
    private void addKeywordLinks(List<Document> documents, Map<UUID, String> plainTextByDocument,
            List<MeetingMinutes> minutes, List<GraphLink> links, Set<String> linkedPairs) {
        Map<String, Set<String>> keywordsByNode = new HashMap<>();
        for (Document document : documents) {
            keywordsByNode.put(documentNodeId(document.getId()), KeywordExtractor.extract(
                    document.getTitle(), plainTextByDocument.get(document.getId()), KEYWORDS_PER_NODE));
        }
        for (MeetingMinutes minute : minutes) {
            keywordsByNode.put(minutesNodeId(minute.getId()), KeywordExtractor.extract(
                    minute.getTitle(), HtmlTextExtractor.toPlainText(minute.getContent()), KEYWORDS_PER_NODE));
        }
        for (KeywordEdgeBuilder.KeywordPair pair : KeywordEdgeBuilder.build(keywordsByNode, linkedPairs)) {
            addLink(links, linkedPairs, pair.a(), pair.b(), GraphEdgeType.KEYWORD,
                    Math.min(1.5, 0.5 * pair.commonCount()));
        }
    }

    // 자기 참조와 (방향 무시) 중복 쌍을 걸러서 넣는다. 먼저 들어온 타입이 이긴다.
    private void addLink(List<GraphLink> links, Set<String> linkedPairs,
            String source, String target, GraphEdgeType type, double weight) {
        if (source.equals(target)) {
            return;
        }
        if (!linkedPairs.add(KeywordEdgeBuilder.pairKey(source, target))) {
            return;
        }
        links.add(new GraphLink(source, target, type, weight));
    }

    // 엣지가 다 정해진 뒤에야 degree 를 셀 수 있어서 노드 조립이 마지막이다
    private List<GraphNode> buildNodes(List<FolderNode> folders, List<Document> documents,
            List<MeetingMinutes> minutes, List<GraphLink> links) {
        Map<String, Integer> degrees = new HashMap<>();
        for (GraphLink link : links) {
            degrees.merge(link.source(), 1, Integer::sum);
            degrees.merge(link.target(), 1, Integer::sum);
        }

        List<GraphNode> nodes = new ArrayList<>();
        for (FolderNode folder : folders) {
            String id = folderNodeId(folder.id());
            nodes.add(new GraphNode(id, GraphNodeType.FOLDER, folder.name(), null, null,
                    folder.id().toString(), degrees.getOrDefault(id, 0)));
        }
        for (Document document : documents) {
            String id = documentNodeId(document.getId());
            nodes.add(new GraphNode(id, GraphNodeType.DOCUMENT, document.getTitle(),
                    document.getCategory(), document.getFolderId(),
                    document.getId().toString(), degrees.getOrDefault(id, 0)));
        }
        for (MeetingMinutes minute : minutes) {
            String id = minutesNodeId(minute.getId());
            nodes.add(new GraphNode(id, GraphNodeType.MINUTES, minute.getTitle(), null, null,
                    minute.getMeetingId().toString(), degrees.getOrDefault(id, 0)));
        }
        return nodes;
    }

    private static String folderNodeId(UUID id) {
        return "folder:" + id;
    }

    private static String documentNodeId(UUID id) {
        return "doc:" + id;
    }

    private static String minutesNodeId(Long id) {
        return "minutes:" + id;
    }
}

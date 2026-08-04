package com.ssafy.secome.document.domain;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    // 트리 조회용. 계층을 엮는 데 필요한 세 필드만 읽어 content(TEXT) 로딩을 피한다
    @Query("SELECT new com.ssafy.secome.document.domain.DocumentTreeNode(d.id, d.title, d.folderId) "
            + "FROM Document d "
            + "WHERE d.projectId = :projectId "
            + "ORDER BY d.createdAt ASC")
    List<DocumentTreeNode> findTreeNodesByProjectId(@Param("projectId") Long projectId);

    @Query("SELECT d FROM Document d "
            + "WHERE d.projectId = :projectId "
            + "AND (:category IS NULL OR d.category = :category) "
            + "ORDER BY d.createdAt DESC")
    List<Document> findByProjectIdAndCategoryOrderByCreatedAtDesc(
            @Param("projectId") Long projectId,
            @Param("category") DocumentCategory category
    );

    /**
     * 주어진 폴더들 안의 문서를 한 번에 휴지통으로 보낸다. 폴더 삭제가 하위 문서까지 끌고 갈 때 쓴다.
     *
     * <p>DB 의 ON DELETE CASCADE 를 대신한다 — soft delete 는 행을 지우지 않아 FK 연쇄가 돌지 않는다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Document d SET d.deletedAt = :deletedAt "
            + "WHERE d.folderId IN :folderIds AND d.deletedAt IS NULL")
    int softDeleteAllByFolderIds(
            @Param("folderIds") Collection<UUID> folderIds,
            @Param("deletedAt") LocalDateTime deletedAt
    );
}

package com.ssafy.secome.document.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    Optional<Document> findByIdAndProjectId(UUID id, Long projectId);

    // 트리 조회용. 계층을 엮는 데 필요한 세 필드만 읽어 content(TEXT) 로딩을 피한다
    @Query("SELECT new com.ssafy.secome.document.domain.DocumentTreeNode(d.id, d.title, d.parentId) "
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
}

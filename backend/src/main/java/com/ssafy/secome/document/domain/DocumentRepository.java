package com.ssafy.secome.document.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    List<Document> findByProjectId(Long projectId);

    List<Document> findByProjectIdOrderByCreatedAtAsc(Long projectId);

    Optional<Document> findByIdAndProjectId(UUID id, Long projectId);

    @Query("SELECT d FROM Document d "
            + "WHERE d.projectId = :projectId "
            + "AND (:category IS NULL OR d.category = :category) "
            + "ORDER BY d.createdAt DESC")
    List<Document> findByProjectIdAndCategoryOrderByCreatedAtDesc(
            @Param("projectId") Long projectId,
            @Param("category") DocumentCategory category
    );
}

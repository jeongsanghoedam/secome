package com.ssafy.secome.folder.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FolderRepository extends JpaRepository<Folder, UUID> {

    Optional<Folder> findByIdAndProjectId(UUID id, Long projectId);

    boolean existsByIdAndProjectId(UUID id, Long projectId);

    // 트리 조회용. 계층을 엮는 데 필요한 세 필드만 읽는다
    @Query("SELECT new com.ssafy.secome.folder.domain.FolderTreeNode(f.id, f.parentId, f.name) "
            + "FROM Folder f "
            + "WHERE f.projectId = :projectId "
            + "ORDER BY f.createdAt ASC")
    List<FolderTreeNode> findTreeNodesByProjectId(@Param("projectId") Long projectId);
}

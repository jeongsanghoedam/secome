package com.ssafy.secome.folder.domain;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FolderRepository extends JpaRepository<Folder, UUID> {

    boolean existsByIdAndProjectId(UUID id, Long projectId);

    // 트리 조회용. 계층을 엮는 데 필요한 세 필드만 읽는다
    @Query("SELECT new com.ssafy.secome.folder.domain.FolderTreeNode(f.id, f.parentId, f.name) "
            + "FROM Folder f "
            + "WHERE f.projectId = :projectId "
            + "ORDER BY f.createdAt ASC")
    List<FolderTreeNode> findTreeNodesByProjectId(@Param("projectId") Long projectId);

    /**
     * 주어진 폴더들을 한 번에 휴지통으로 보낸다. 자손 id 는 부르는 쪽이 메모리에서 모아 넘긴다.
     *
     * <p>이미 지워진 폴더는 건드리지 않는다({@code deletedAt IS NULL}). 최초 삭제 시각이 남아야
     * 나중에 "이 묶음만 복구" 가 가능하다.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Folder f SET f.deletedAt = :deletedAt "
            + "WHERE f.id IN :ids AND f.deletedAt IS NULL")
    int softDeleteAllByIds(@Param("ids") Collection<UUID> ids, @Param("deletedAt") LocalDateTime deletedAt);
}

package com.ssafy.secome.folder.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ssafy.secome.global.JpaConfig;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@code @SQLRestriction} 이 실제로 조회를 거르는지 확인한다. 서비스 테스트는 리포지토리를 흉내내므로
 * 이 필터가 도는지 알 수 없다 — DB 계층에서 걸리기 때문에 여기서만 검증된다.
 */
@DataJpaTest
@Import(JpaConfig.class)
class FolderSoftDeleteTest {

    private static final LocalDateTime DELETED_AT = LocalDateTime.parse("2026-08-03T10:00:00");

    @Autowired
    private FolderRepository folderRepository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    @DisplayName("지운 폴더는 findById 로 잡히지 않는다")
    void 삭제된_폴더는_단건_조회에서_빠진다() {
        Folder folder = folderRepository.saveAndFlush(Folder.create(1L, null, "기획"));
        UUID id = folder.getId();

        folder.delete(DELETED_AT);
        entityManager.flush();
        entityManager.clear();

        assertThat(folderRepository.findById(id)).isEmpty();
    }

    @Test
    @DisplayName("지운 폴더는 트리 조회에서도 빠진다")
    void 삭제된_폴더는_트리에서_빠진다() {
        Folder planning = folderRepository.saveAndFlush(Folder.create(1L, null, "기획"));
        Folder dev = folderRepository.saveAndFlush(Folder.create(1L, null, "개발"));

        dev.delete(DELETED_AT);
        entityManager.flush();
        entityManager.clear();

        List<FolderTreeNode> nodes = folderRepository.findTreeNodesByProjectId(1L);

        assertThat(nodes).extracting(FolderTreeNode::name).containsExactly("기획");
        assertThat(nodes).extracting(FolderTreeNode::id).containsExactly(planning.getId());
    }

    @Test
    @DisplayName("지운 폴더는 existsByIdAndProjectId 에서도 없는 것으로 본다 — 그 아래에 문서를 못 넣는다")
    void 삭제된_폴더에는_문서를_넣을_수_없다() {
        Folder folder = folderRepository.saveAndFlush(Folder.create(1L, null, "기획"));
        UUID id = folder.getId();

        folder.delete(DELETED_AT);
        entityManager.flush();
        entityManager.clear();

        assertThat(folderRepository.existsByIdAndProjectId(id, 1L)).isFalse();
    }

    @Test
    @DisplayName("이미 지워진 폴더를 다시 지워도 최초 시각이 유지된다 — 복구 묶음을 가르는 기준이다")
    void 재삭제는_시각을_덮어쓰지_않는다() {
        Folder folder = Folder.create(1L, null, "기획");
        folder.delete(DELETED_AT);
        folder.delete(DELETED_AT.plusDays(1));

        assertThat(folder.getDeletedAt()).isEqualTo(DELETED_AT);
    }
}

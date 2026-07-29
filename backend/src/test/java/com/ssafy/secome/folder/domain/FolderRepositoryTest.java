package com.ssafy.secome.folder.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.ssafy.secome.global.JpaConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

// @DataJpaTest 슬라이스는 JpaConfig 를 싣지 않아 Auditing 이 꺼진다.
// createdAt 이 null 로 들어가 NOT NULL 위반이 나므로 설정을 명시적으로 넣는다.
@DataJpaTest
@Import(JpaConfig.class)
class FolderRepositoryTest {

    @Autowired
    private FolderRepository folderRepository;

    @Test
    @DisplayName("프로젝트의 폴더를 생성순으로 반환하고, 다른 프로젝트는 섞이지 않는다")
    void 트리_노드_조회() {
        Folder planning = folderRepository.saveAndFlush(Folder.create(1L, null, "기획"));
        folderRepository.saveAndFlush(Folder.create(1L, planning.getId(), "MVP"));
        folderRepository.saveAndFlush(Folder.create(2L, null, "다른 프로젝트"));

        List<FolderTreeNode> nodes = folderRepository.findTreeNodesByProjectId(1L);

        assertThat(nodes)
                .extracting(FolderTreeNode::name, FolderTreeNode::parentId)
                .containsExactly(
                        tuple("기획", null),
                        tuple("MVP", planning.getId())
                );
    }

    @Test
    @DisplayName("createdAt 은 Auditing 이 채운다 — 트리 정렬 기준이라 비어 있으면 안 된다")
    void 생성시각_자동_주입() {
        Folder folder = folderRepository.saveAndFlush(Folder.create(1L, null, "기획"));

        assertThat(folder.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("폴더가 없는 프로젝트는 빈 목록을 반환한다")
    void 트리_노드_없음() {
        assertThat(folderRepository.findTreeNodesByProjectId(999L)).isEmpty();
    }

    @Test
    @DisplayName("existsByIdAndProjectId 는 다른 프로젝트의 폴더를 false 로 판정한다")
    void 프로젝트_소속_확인() {
        Folder folder = folderRepository.saveAndFlush(Folder.create(1L, null, "기획"));

        assertThat(folderRepository.existsByIdAndProjectId(folder.getId(), 1L)).isTrue();
        assertThat(folderRepository.existsByIdAndProjectId(folder.getId(), 2L)).isFalse();
        assertThat(folderRepository.existsByIdAndProjectId(UUID.randomUUID(), 1L)).isFalse();
    }
}

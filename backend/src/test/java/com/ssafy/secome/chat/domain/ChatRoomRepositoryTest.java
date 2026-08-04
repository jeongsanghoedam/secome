package com.ssafy.secome.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class ChatRoomRepositoryTest {

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Test
    @DisplayName("프로젝트의 기본 방을 찾는다")
    void 프로젝트로_조회() {
        chatRoomRepository.saveAndFlush(ChatRoom.createFor(1L));

        assertThat(chatRoomRepository.findByProjectId(1L)).isPresent();
    }

    @Test
    @DisplayName("방이 없는 프로젝트는 빈 값")
    void 방_없음() {
        assertThat(chatRoomRepository.findByProjectId(999L)).isEmpty();
    }

    @Test
    @DisplayName("같은 프로젝트에 방이 두 개 생기지 않는다 — 동시 생성 방어선")
    void 프로젝트당_한_방() {
        chatRoomRepository.saveAndFlush(ChatRoom.createFor(1L));

        assertThatThrownBy(() -> chatRoomRepository.saveAndFlush(ChatRoom.createFor(1L)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

package com.ssafy.secome.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
class ChatRoomMemberRepositoryTest {

    @Autowired
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Test
    @DisplayName("방에 가입한 회원이면 true — 구독·전송 권한이 이 한 줄로 결정된다")
    void 방_멤버() {
        chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, null));

        assertThat(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(1L, 10L)).isTrue();
    }

    @Test
    @DisplayName("다른 방의 멤버는 이 방의 멤버가 아니다")
    void 다른_방_멤버() {
        chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, null));

        assertThat(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(2L, 10L)).isFalse();
    }

    @Test
    @DisplayName("같은 사람이 같은 방에 두 번 가입되지 않는다")
    void 중복_가입_거부() {
        chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, null));

        assertThatThrownBy(() -> chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

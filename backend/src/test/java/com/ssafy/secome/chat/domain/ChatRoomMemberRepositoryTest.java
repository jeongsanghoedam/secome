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

    @Test
    @DisplayName("읽음 위치가 없으면(NULL) 어떤 값으로든 전진한다")
    void 읽음_위치_최초_전진() {
        Long id = chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, null)).getId();

        int updated = chatRoomMemberRepository.advanceLastReadMessageId(1L, 10L, 5L);

        assertThat(updated).isEqualTo(1);
        assertThat(chatRoomMemberRepository.findById(id).orElseThrow().getLastReadMessageId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("더 큰 값으로 전진한다")
    void 읽음_위치_전진() {
        Long id = chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, 5L)).getId();

        int updated = chatRoomMemberRepository.advanceLastReadMessageId(1L, 10L, 7L);

        assertThat(updated).isEqualTo(1);
        assertThat(chatRoomMemberRepository.findById(id).orElseThrow().getLastReadMessageId()).isEqualTo(7L);
    }

    @Test
    @DisplayName("과거 값은 무시한다(0 반환) — 여러 기기의 늦은 요청이 읽음 위치를 되돌리지 못한다")
    void 읽음_위치_후진_무시() {
        Long id = chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, 7L)).getId();

        int updated = chatRoomMemberRepository.advanceLastReadMessageId(1L, 10L, 5L);

        assertThat(updated).isZero();
        assertThat(chatRoomMemberRepository.findById(id).orElseThrow().getLastReadMessageId()).isEqualTo(7L);
    }

    @Test
    @DisplayName("남의 행은 건드리지 않는다")
    void 읽음_위치_남의_행_미변경() {
        chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 10L, null));
        Long otherId = chatRoomMemberRepository.saveAndFlush(ChatRoomMember.join(1L, 20L, null)).getId();

        chatRoomMemberRepository.advanceLastReadMessageId(1L, 10L, 5L);

        assertThat(chatRoomMemberRepository.findById(otherId).orElseThrow().getLastReadMessageId()).isNull();
    }
}

package com.ssafy.secome.chat.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MarkChatRoomReadServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;

    @Mock
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @InjectMocks
    private MarkChatRoomReadService markChatRoomReadService;

    @Test
    @DisplayName("멤버면 읽음 위치를 전진시킨다")
    void 멤버_읽음_처리() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 10L)).willReturn(true);

        markChatRoomReadService.markRead(new MarkChatRoomReadCommand(3L, 10L, 7L));

        verify(chatRoomMemberRepository).advanceLastReadMessageId(3L, 10L, 7L);
    }

    @Test
    @DisplayName("이미 그 이상 읽은 값이어도 예외 없이 지나간다 — 멱등")
    void 재호출_멱등() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 10L)).willReturn(true);
        given(chatRoomMemberRepository.advanceLastReadMessageId(3L, 10L, 7L)).willReturn(0);

        assertThatCode(() -> markChatRoomReadService.markRead(new MarkChatRoomReadCommand(3L, 10L, 7L)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("남의 방에 읽음 처리하면 CHAT_002 — 읽음 위치는 건드리지 않는다")
    void 비멤버_거부() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 10L)).willReturn(false);
        given(chatRoomRepository.existsById(3L)).willReturn(true);

        assertThatThrownBy(() -> markChatRoomReadService.markRead(new MarkChatRoomReadCommand(3L, 10L, 7L)))
                .isInstanceOf(NotChatRoomMemberException.class);
        verify(chatRoomMemberRepository, never()).advanceLastReadMessageId(anyLong(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("없는 방에 읽음 처리하면 CHAT_001")
    void 없는_방_거부() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 10L)).willReturn(false);
        given(chatRoomRepository.existsById(3L)).willReturn(false);

        assertThatThrownBy(() -> markChatRoomReadService.markRead(new MarkChatRoomReadCommand(3L, 10L, 7L)))
                .isInstanceOf(ChatRoomNotFoundException.class);
    }
}

package com.ssafy.secome.chat.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.chat.domain.ChatMessage;
import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class SendChatMessageServiceTest {

    @Mock
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private SenderReader senderReader;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private SendChatMessageService sendChatMessageService;

    // @Transactional 없이 도는 단위 테스트라 동기화를 직접 열어준다. 이걸 안 열면
    // registerSynchronization 자체가 예외다.
    @BeforeEach
    void 트랜잭션_동기화_시작() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void 트랜잭션_동기화_정리() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    @DisplayName("커밋 전에는 방송하지 않는다 — 롤백되면 유령 메시지가 된다")
    void 커밋_전_미발송() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 10L)).willReturn(true);
        given(chatMessageRepository.save(any())).willReturn(ChatMessage.send(3L, 10L, "안녕"));
        given(senderReader.profileOf(10L)).willReturn(new SenderProfile(10L, "재은", "http://img/1.png"));

        sendChatMessageService.send(new SendChatMessageCommand(3L, 10L, "안녕"));

        verify(messagingTemplate, never()).convertAndSend(anyString(), (Object) any());
    }

    @Test
    @DisplayName("커밋 후에 그 방 토픽으로 방송한다")
    void 커밋_후_발송() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 10L)).willReturn(true);
        given(chatMessageRepository.save(any())).willReturn(ChatMessage.send(3L, 10L, "안녕"));
        given(senderReader.profileOf(10L)).willReturn(new SenderProfile(10L, "재은", "http://img/1.png"));
        sendChatMessageService.send(new SendChatMessageCommand(3L, 10L, "안녕"));

        commit();

        verify(messagingTemplate).convertAndSend("/topic/chatrooms/3",
                (Object) new ChatMessageResult(null, 3L, 10L, "재은", "http://img/1.png", "안녕", null));
    }

    @Test
    @DisplayName("방 멤버가 아니면 저장도 방송도 하지 않는다")
    void 비멤버_거부() {
        given(chatRoomMemberRepository.existsByChatRoomIdAndMemberId(3L, 99L)).willReturn(false);

        assertThatThrownBy(() -> sendChatMessageService.send(new SendChatMessageCommand(3L, 99L, "안녕")))
                .isInstanceOf(NotChatRoomMemberException.class);

        verify(chatMessageRepository, never()).save(any());
        verify(senderReader, never()).profileOf(anyLong());
        commit();
        verify(messagingTemplate, never()).convertAndSend(anyString(), (Object) any());
    }

    private void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }
}

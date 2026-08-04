package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatMessage;
import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class SendChatMessageService {

    private final ChatRoomMemberRepository chatRoomMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final SenderReader senderReader;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * 검증 → 저장 → (커밋 후) 브로드캐스트.
     *
     * <p>인터셉터가 목적지를 걸러주지만 멤버십은 여기서 다시 본다 — 구독 이후 강퇴됐을 수 있고,
     * 저장하는 쪽이 진짜 검증 지점이다.
     */
    @Transactional
    public void send(SendChatMessageCommand command) {
        if (!chatRoomMemberRepository.existsByChatRoomIdAndMemberId(command.chatRoomId(), command.senderId())) {
            throw new NotChatRoomMemberException(command.chatRoomId(), command.senderId());
        }
        ChatMessage saved = chatMessageRepository.save(
                ChatMessage.send(command.chatRoomId(), command.senderId(), command.content()));
        ChatMessageResult result = ChatMessageResult.of(saved, senderReader.profileOf(command.senderId()));

        broadcastAfterCommit(result);
    }

    /**
     * 커밋 전에 쏘면 롤백 시 "화면엔 있는데 DB 엔 없는" 유령 메시지가 남는다. 반대 방향(커밋은
     * 됐는데 방송이 유실)은 재연결 catch-up 이 복구한다.
     *
     * <p>브로드캐스트는 이 한 곳뿐이다 — 서버를 여러 대로 늘릴 때 외부 브로커로 바꿀 지점도 여기다.
     */
    private void broadcastAfterCommit(ChatMessageResult result) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                messagingTemplate.convertAndSend("/topic/chatrooms/" + result.chatRoomId(), result);
            }
        });
    }
}

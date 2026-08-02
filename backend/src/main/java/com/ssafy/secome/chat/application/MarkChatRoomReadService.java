package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarkChatRoomReadService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMemberRepository chatRoomMemberRepository;

    @Transactional
    public void markRead(MarkChatRoomReadCommand command) {
        requireMember(command.chatRoomId(), command.memberId());
        chatRoomMemberRepository.advanceLastReadMessageId(
                command.chatRoomId(), command.memberId(), command.lastReadMessageId());
        // 반환값(0/1)은 보지 않는다 — 0 = 이미 그 이상 읽음(정상, 멱등)
    }

    // 없는 방과 남의 방을 구분해서 알린다. 존재 조회는 멤버가 아닐 때만 — 정상 경로에 쿼리를 늘리지 않는다.
    private void requireMember(Long chatRoomId, Long memberId) {
        if (chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomId, memberId)) {
            return;
        }
        if (!chatRoomRepository.existsById(chatRoomId)) {
            throw new ChatRoomNotFoundException(chatRoomId);
        }
        throw new NotChatRoomMemberException(chatRoomId, memberId);
    }
}

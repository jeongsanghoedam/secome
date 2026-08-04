package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatMessage;
import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomQueryService {

    public static final int MAX_PAGE_SIZE = 50;

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMemberRepository chatRoomMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final SenderReader senderReader;

    /** 읽기(구독·조회)와 쓰기(전송) 권한이 전부 이 한 줄의 존재 여부로 결정된다. */
    public boolean isMember(Long chatRoomId, Long memberId) {
        return chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomId, memberId);
    }

    public List<ChatRoomResult> myChatRooms(Long memberId) {
        List<ChatRoomMember> memberships = chatRoomMemberRepository.findByMemberId(memberId);
        // Collectors.toMap 은 null 값에서 NPE — lastReadMessageId 는 nullable 이라 못 쓴다
        Map<Long, Long> lastReadOf = new HashMap<>();
        memberships.forEach(m -> lastReadOf.put(m.getChatRoomId(), m.getLastReadMessageId()));
        Map<Long, Long> unreadCounts = chatMessageRepository.countUnreadByMemberId(memberId).stream()
                .collect(Collectors.toMap(
                        ChatMessageRepository.UnreadCountProjection::getChatRoomId,
                        ChatMessageRepository.UnreadCountProjection::getUnreadCount));

        return chatRoomRepository.findAllById(lastReadOf.keySet()).stream()
                .map(room -> new ChatRoomResult(room.getId(), room.getProjectId(),
                        unreadCounts.getOrDefault(room.getId(), 0L),   // 집계에 없는 방 = 안 읽은 것 없음
                        lastReadOf.get(room.getId())))
                .toList();
    }

    /**
     * 과거 내역 한 페이지. {@code after} 가 있으면 그 이후를 오름차순으로(재연결 catch-up),
     * 없으면 {@code before} 기준으로 과거를 내림차순으로 준다. 둘 다 오면 {@code after} 를 쓴다.
     *
     * <p>정렬 방향이 갈리므로 프론트는 항상 messageId 오름차순으로 다시 정렬한다(설계 §2).
     */
    public List<ChatMessageResult> messages(Long chatRoomId, Long memberId, Long before, Long after, int size) {
        requireMember(chatRoomId, memberId);
        Limit limit = Limit.of(Math.clamp(size, 1, MAX_PAGE_SIZE));

        List<ChatMessage> messages = findPage(chatRoomId, before, after, limit);
        Map<Long, SenderProfile> senders = senderReader.senderProfilesOf(senderIdsOf(messages));
        return messages.stream()
                .map(message -> ChatMessageResult.of(message, senders.get(message.getSenderId())))
                .toList();
    }

    private List<ChatMessage> findPage(Long chatRoomId, Long before, Long after, Limit limit) {
        if (after != null) {
            return chatMessageRepository.findByChatRoomIdAndIdGreaterThanOrderByIdAsc(chatRoomId, after, limit);
        }
        if (before != null) {
            return chatMessageRepository.findByChatRoomIdAndIdLessThanOrderByIdDesc(chatRoomId, before, limit);
        }
        return chatMessageRepository.findByChatRoomIdOrderByIdDesc(chatRoomId, limit);
    }

    // 없는 방과 남의 방을 구분해서 알린다. 존재 조회는 멤버가 아닐 때만 — 정상 경로에 쿼리를 늘리지 않는다.
    private void requireMember(Long chatRoomId, Long memberId) {
        if (isMember(chatRoomId, memberId)) {
            return;
        }
        if (!chatRoomRepository.existsById(chatRoomId)) {
            throw new ChatRoomNotFoundException(chatRoomId);
        }
        throw new NotChatRoomMemberException(chatRoomId, memberId);
    }

    private Set<Long> senderIdsOf(List<ChatMessage> messages) {
        return messages.stream().map(ChatMessage::getSenderId).collect(Collectors.toSet());
    }
}

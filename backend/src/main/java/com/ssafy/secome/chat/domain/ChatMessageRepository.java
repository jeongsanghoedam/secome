package com.ssafy.secome.chat.domain;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** 합류 시점의 시작 읽음 위치용 — 방의 현재 마지막 메시지 id. 메시지가 없으면 null. */
    @Query("select max(m.id) from ChatMessage m where m.chatRoomId = :chatRoomId")
    Long findMaxIdByChatRoomId(Long chatRoomId);

    /**
     * 내 모든 방의 안 읽은 수를 한 번에 — 방 수만큼 반복하지 않는다. 안 읽은 게 없는 방은
     * 결과에 아예 없다(호출부가 0 으로 채운다). 내가 보낸 메시지는 배지의 의미("남이 보낸,
     * 내가 안 본")에 안 맞으므로 뺀다 — 다른 기기에서 내 말이 안 읽음으로 잡히는 걸 막는다.
     */
    @Query("""
            select m.chatRoomId as chatRoomId, count(m) as unreadCount
              from ChatMessage m, ChatRoomMember rm
             where rm.memberId = :memberId
               and m.chatRoomId = rm.chatRoomId
               and m.id > coalesce(rm.lastReadMessageId, 0)
               and m.senderId <> :memberId
             group by m.chatRoomId
            """)
    List<UnreadCountProjection> countUnreadByMemberId(Long memberId);

    interface UnreadCountProjection {
        Long getChatRoomId();

        Long getUnreadCount();
    }

    /** 방에 처음 들어갔을 때의 최근 N 개. */
    List<ChatMessage> findByChatRoomIdOrderByIdDesc(Long chatRoomId, Limit limit);

    /** 위로 스크롤 — 커서보다 과거. */
    List<ChatMessage> findByChatRoomIdAndIdLessThanOrderByIdDesc(Long chatRoomId, Long before, Limit limit);

    /** 재연결 catch-up — 커서 이후. 오름차순이라 페이지 커서를 응답 마지막 값으로 전진시킬 수 있다. */
    List<ChatMessage> findByChatRoomIdAndIdGreaterThanOrderByIdAsc(Long chatRoomId, Long after, Limit limit);
}

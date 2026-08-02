package com.ssafy.secome.chat.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ChatRoomMemberRepository extends JpaRepository<ChatRoomMember, Long> {

    boolean existsByChatRoomIdAndMemberId(Long chatRoomId, Long memberId);

    List<ChatRoomMember> findByMemberId(Long memberId);

    void deleteByChatRoomIdAndMemberId(Long chatRoomId, Long memberId);

    /**
     * 읽음 위치 전진. 엔티티 read-modify-write 는 여러 탭·기기의 동시 read 에서 마지막 커밋이
     * 이겨 읽음 위치가 뒤로 갈 수 있다 — 단조 증가 조건을 UPDATE 에 넣어 DB 가 보장하게 한다.
     *
     * @return 1 = 전진, 0 = 이미 그 이상 읽음(정상, 멱등)
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            update ChatRoomMember m
               set m.lastReadMessageId = :messageId
             where m.chatRoomId = :chatRoomId and m.memberId = :memberId
               and (m.lastReadMessageId is null or m.lastReadMessageId < :messageId)
            """)
    int advanceLastReadMessageId(Long chatRoomId, Long memberId, Long messageId);
}

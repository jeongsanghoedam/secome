package com.ssafy.secome.chat.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRoomMemberRepository extends JpaRepository<ChatRoomMember, Long> {

    boolean existsByChatRoomIdAndMemberId(Long chatRoomId, Long memberId);

    List<ChatRoomMember> findByMemberId(Long memberId);

    void deleteByChatRoomIdAndMemberId(Long chatRoomId, Long memberId);
}

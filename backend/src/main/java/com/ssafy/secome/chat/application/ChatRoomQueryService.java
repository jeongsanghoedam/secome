package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatRoomQueryService {

    private final ChatRoomMemberRepository chatRoomMemberRepository;

    /** 읽기(구독·조회)와 쓰기(전송) 권한이 전부 이 한 줄의 존재 여부로 결정된다. */
    public boolean isMember(Long chatRoomId, Long memberId) {
        return chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomId, memberId);
    }
}

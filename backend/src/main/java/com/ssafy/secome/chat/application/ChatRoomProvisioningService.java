package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatRoom;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * project 가 부르는 동기화 창구. 방 멤버를 명시적 테이블로 두기로 한 대가가 여기 모여 있다 —
 * 프로젝트 멤버가 바뀔 때마다 채팅방 멤버도 따라 움직여야 한다.
 *
 * <p>project 의 트랜잭션 안에서 호출되므로 "프로젝트 멤버는 추가됐는데 채팅방엔 없는" 부분
 * 성공이 생기지 않는다.
 */
@Service
@RequiredArgsConstructor
public class ChatRoomProvisioningService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatRoomMemberRepository chatRoomMemberRepository;

    @Transactional
    public void createFor(Long projectId, Long leaderId) {
        ChatRoom chatRoom = chatRoomRepository.save(ChatRoom.createFor(projectId));
        chatRoomMemberRepository.save(ChatRoomMember.join(chatRoom.getId(), leaderId));
    }

    @Transactional
    public void addMember(Long projectId, Long memberId) {
        Long chatRoomId = chatRoomIdOf(projectId);
        if (chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomId, memberId)) {
            return;
        }
        chatRoomMemberRepository.save(ChatRoomMember.join(chatRoomId, memberId));
    }

    /** 빼먹으면 나간 사람이 계속 채팅을 본다. 이미 없으면 조용히 지나간다. */
    @Transactional
    public void removeMember(Long projectId, Long memberId) {
        chatRoomRepository.findByProjectId(projectId)
                .ifPresent(chatRoom ->
                        chatRoomMemberRepository.deleteByChatRoomIdAndMemberId(chatRoom.getId(), memberId));
    }

    // 프로젝트에는 기본 방이 반드시 하나 있다(생성 시 만들고, 기존 프로젝트는 마이그레이션에서 백필).
    // 없다면 그 전제가 깨진 것이라 조용히 만들어 덮지 않고 드러낸다.
    private Long chatRoomIdOf(Long projectId) {
        return chatRoomRepository.findByProjectId(projectId)
                .orElseThrow(() -> new IllegalStateException("프로젝트 " + projectId + " 의 기본 채팅방이 없습니다."))
                .getId();
    }
}

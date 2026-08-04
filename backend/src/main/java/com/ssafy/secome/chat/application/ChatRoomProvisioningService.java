package com.ssafy.secome.chat.application;

import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoom;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import com.ssafy.secome.global.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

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
    private final ChatMessageRepository chatMessageRepository;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    @Transactional
    public void createFor(Long projectId, Long leaderId) {
        ChatRoom chatRoom = chatRoomRepository.save(ChatRoom.createFor(projectId));
        chatRoomMemberRepository.save(
                ChatRoomMember.join(chatRoom.getId(), leaderId, startReadPositionOf(chatRoom.getId())));
    }

    @Transactional
    public void addMember(Long projectId, Long memberId) {
        Long chatRoomId = chatRoomIdOf(projectId);
        if (chatRoomMemberRepository.existsByChatRoomIdAndMemberId(chatRoomId, memberId)) {
            return;
        }
        chatRoomMemberRepository.save(ChatRoomMember.join(chatRoomId, memberId, startReadPositionOf(chatRoomId)));
    }

    /** 빼먹으면 나간 사람이 계속 채팅을 본다. 이미 없으면 조용히 지나간다. */
    @Transactional
    public void removeMember(Long projectId, Long memberId) {
        chatRoomRepository.findByProjectId(projectId)
                .ifPresent(chatRoom -> {
                    chatRoomMemberRepository.deleteByChatRoomIdAndMemberId(chatRoom.getId(), memberId);
                    closeSessionsAfterCommit(memberId);
                });
    }

    // 행만 지우면 브로커에 이미 등록된 구독이 남는다 — 강퇴됐는데 계속 읽는다(도청). 커밋 후에
    // 끊는 이유: 롤백됐는데 끊거나, 행이 남은 채 재구독에 성공하는 역전을 막는다. 다른 방 세션도
    // 같이 끊기지만 프론트 자동 재연결이 즉시 복구한다 — 방 단위 세션 관리보다 훨씬 단순하다.
    private void closeSessionsAfterCommit(Long memberId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                webSocketSessionRegistry.closeAll(memberId);
            }
        });
    }

    // 합류 이전 대화는 "내 안 읽은 것"이 아니다 — 방의 현재 마지막 메시지에서 시작한다.
    // null(빈 방)로 시작하면 대화 많은 방에 합류하는 순간 전체 메시지 수만큼 배지가 뜬다.
    private Long startReadPositionOf(Long chatRoomId) {
        return chatMessageRepository.findMaxIdByChatRoomId(chatRoomId);
    }

    // 프로젝트에는 기본 방이 반드시 하나 있다(생성 시 만들고, 기존 프로젝트는 마이그레이션에서 백필).
    // 없다면 그 전제가 깨진 것이라 조용히 만들어 덮지 않고 드러낸다.
    private Long chatRoomIdOf(Long projectId) {
        return chatRoomRepository.findByProjectId(projectId)
                .orElseThrow(() -> new IllegalStateException("프로젝트 " + projectId + " 의 기본 채팅방이 없습니다."))
                .getId();
    }
}

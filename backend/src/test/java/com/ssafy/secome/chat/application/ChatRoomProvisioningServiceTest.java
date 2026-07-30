package com.ssafy.secome.chat.application;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.chat.domain.ChatRoom;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import com.ssafy.secome.global.WebSocketSessionRegistry;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 세션 강제 종료 타이밍만 본다 — 행 생성·삭제 동기화는 {@link ChatRoomProvisioningIntegrationTest}
 * 가 실제 DB 로 확인한다.
 */
@ExtendWith(MockitoExtension.class)
class ChatRoomProvisioningServiceTest {

    @Mock
    private ChatRoomRepository chatRoomRepository;

    @Mock
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private ChatRoomProvisioningService chatRoomProvisioningService;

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
    @DisplayName("커밋 전에는 세션을 끊지 않는다 — 롤백되면 멤버인데 쫓겨난 상태가 된다")
    void 커밋_전_미종료() {
        given(chatRoomRepository.findByProjectId(5L)).willReturn(Optional.of(ChatRoom.createFor(5L)));

        chatRoomProvisioningService.removeMember(5L, 10L);

        verify(webSocketSessionRegistry, never()).closeAll(anyLong());
    }

    @Test
    @DisplayName("커밋 후에 그 회원의 세션을 끊는다 — 행만 지우면 남은 구독으로 계속 읽는다")
    void 커밋_후_종료() {
        given(chatRoomRepository.findByProjectId(5L)).willReturn(Optional.of(ChatRoom.createFor(5L)));
        chatRoomProvisioningService.removeMember(5L, 10L);

        commit();

        verify(webSocketSessionRegistry).closeAll(10L);
    }

    @Test
    @DisplayName("방이 없으면 세션도 건드리지 않는다")
    void 방_없음_무해() {
        given(chatRoomRepository.findByProjectId(5L)).willReturn(Optional.empty());

        chatRoomProvisioningService.removeMember(5L, 10L);

        commit();
        verify(webSocketSessionRegistry, never()).closeAll(anyLong());
    }

    private void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }
}

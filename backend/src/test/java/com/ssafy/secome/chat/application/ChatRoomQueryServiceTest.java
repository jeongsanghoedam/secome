package com.ssafy.secome.chat.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ssafy.secome.chat.domain.ChatMessage;
import com.ssafy.secome.chat.domain.ChatMessageRepository;
import com.ssafy.secome.chat.domain.ChatRoom;
import com.ssafy.secome.chat.domain.ChatRoomMember;
import com.ssafy.secome.chat.domain.ChatRoomMemberRepository;
import com.ssafy.secome.chat.domain.ChatRoomRepository;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ChatRoomQueryServiceTest {

    @Autowired
    private ChatRoomQueryService chatRoomQueryService;

    @Autowired
    private ChatRoomRepository chatRoomRepository;

    @Autowired
    private ChatRoomMemberRepository chatRoomMemberRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private MemberRepository memberRepository;

    private Long chatRoomId;
    private Long otherChatRoomId;
    private Long memberId;
    private Long leaverId;

    @BeforeEach
    void 방과_회원_준비() {
        chatRoomId = chatRoomRepository.save(ChatRoom.createFor(1_001L)).getId();
        otherChatRoomId = chatRoomRepository.save(ChatRoom.createFor(1_002L)).getId();
        memberId = memberRepository.save(
                Member.register("google", "q-1", "q1@test.com", "재은", "http://img/1.png")).getId();
        leaverId = memberRepository.save(
                Member.register("google", "q-2", "q2@test.com", "나간사람", null)).getId();
        chatRoomMemberRepository.save(ChatRoomMember.join(chatRoomId, memberId, null));
    }

    @Test
    @DisplayName("내가 멤버인 방만 반환한다")
    void 내_방_목록() {
        List<ChatRoomResult> rooms = chatRoomQueryService.myChatRooms(memberId);

        assertThat(rooms).extracting(ChatRoomResult::chatRoomId).containsExactly(chatRoomId);
        assertThat(rooms).extracting(ChatRoomResult::projectId).containsExactly(1_001L);
    }

    @Test
    @DisplayName("메시지 없는 방은 unreadCount 0, lastReadMessageId null — 아직 그을 구분선이 없다")
    void 빈_방_카운트_0() {
        List<ChatRoomResult> rooms = chatRoomQueryService.myChatRooms(memberId);

        assertThat(rooms).singleElement().satisfies(room -> {
            assertThat(room.unreadCount()).isZero();
            assertThat(room.lastReadMessageId()).isNull();
        });
    }

    @Test
    @DisplayName("안 읽은 수는 남이 보낸 것만 센다 — 내가 보낸 메시지는 다른 기기에서도 배지에 안 잡힌다")
    void 내_메시지_미카운트() {
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "남의 말 1"));
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "남의 말 2"));
        chatMessageRepository.save(ChatMessage.send(chatRoomId, memberId, "내 말"));

        List<ChatRoomResult> rooms = chatRoomQueryService.myChatRooms(memberId);

        assertThat(rooms).singleElement()
                .extracting(ChatRoomResult::unreadCount)
                .isEqualTo(2L);
    }

    @Test
    @DisplayName("읽음 처리하면 unreadCount 가 줄고 lastReadMessageId 가 구분선 위치로 내려온다")
    void 읽으면_감소() {
        Long first = chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "읽을 것")).getId();
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "안 읽을 것"));

        chatRoomMemberRepository.advanceLastReadMessageId(chatRoomId, memberId, first);

        List<ChatRoomResult> rooms = chatRoomQueryService.myChatRooms(memberId);
        assertThat(rooms).singleElement().satisfies(room -> {
            assertThat(room.unreadCount()).isEqualTo(1L);
            assertThat(room.lastReadMessageId()).isEqualTo(first);
        });
    }

    @Test
    @DisplayName("합류 이전 대화는 안 읽은 수에 잡히지 않는다 — 합류 후 수신분만 센다")
    void 합류_이전_미카운트() {
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "합류 전 대화"));
        Long joinAt = chatMessageRepository.findMaxIdByChatRoomId(chatRoomId);
        Long lateComerId = memberRepository.save(
                Member.register("google", "q-3", "q3@test.com", "늦은합류", null)).getId();
        chatRoomMemberRepository.save(ChatRoomMember.join(chatRoomId, lateComerId, joinAt));
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "합류 후 수신"));

        List<ChatRoomResult> rooms = chatRoomQueryService.myChatRooms(lateComerId);

        assertThat(rooms).singleElement().satisfies(room -> {
            assertThat(room.unreadCount()).isEqualTo(1L);
            assertThat(room.lastReadMessageId()).isEqualTo(joinAt);
        });
    }

    @Test
    @DisplayName("커서가 없으면 최신 size 개를 최신순으로 준다")
    void 최근_메시지() {
        List<Long> ids = 메시지_저장(5);

        List<ChatMessageResult> page = chatRoomQueryService.messages(chatRoomId, memberId, null, null, 3);

        assertThat(page).extracting(ChatMessageResult::messageId)
                .containsExactly(ids.get(4), ids.get(3), ids.get(2));
    }

    @Test
    @DisplayName("before 커서는 그보다 과거만 준다")
    void 과거_페이지() {
        List<Long> ids = 메시지_저장(5);

        List<ChatMessageResult> page = chatRoomQueryService.messages(chatRoomId, memberId, ids.get(2), null, 50);

        assertThat(page).extracting(ChatMessageResult::messageId)
                .containsExactly(ids.get(1), ids.get(0));
    }

    @Test
    @DisplayName("after 커서는 그 이후를 오름차순으로 준다 — 페이지 커서를 전진시킬 수 있어야 한다")
    void 공백_메꿈() {
        List<Long> ids = 메시지_저장(5);

        List<ChatMessageResult> page = chatRoomQueryService.messages(chatRoomId, memberId, null, ids.get(1), 2);

        assertThat(page).extracting(ChatMessageResult::messageId)
                .containsExactly(ids.get(2), ids.get(3));
    }

    @Test
    @DisplayName("catch-up: after 를 반복하면 공백이 전부 회수되고 마지막엔 빈 응답이 온다")
    void catch_up_반복() {
        List<Long> ids = 메시지_저장(120);
        Long cursor = ids.get(0);

        List<Integer> pageSizes = new ArrayList<>();
        while (true) {
            List<ChatMessageResult> page = chatRoomQueryService.messages(chatRoomId, memberId, null, cursor, 50);
            pageSizes.add(page.size());
            if (page.isEmpty()) {
                break;
            }
            cursor = page.get(page.size() - 1).messageId();
        }

        assertThat(pageSizes).containsExactly(50, 50, 19, 0);
    }

    @Test
    @DisplayName("size 는 1..50 으로 조인다")
    void 페이지_크기_제한() {
        메시지_저장(60);

        assertThat(chatRoomQueryService.messages(chatRoomId, memberId, null, null, 999)).hasSize(50);
        assertThat(chatRoomQueryService.messages(chatRoomId, memberId, null, null, 0)).hasSize(1);
    }

    @Test
    @DisplayName("방을 나간 사람이 보낸 과거 메시지에도 이름이 붙는다")
    void 탈퇴자_이름() {
        chatMessageRepository.save(ChatMessage.send(chatRoomId, leaverId, "먼저 갑니다"));

        List<ChatMessageResult> page = chatRoomQueryService.messages(chatRoomId, memberId, null, null, 50);

        assertThat(page).singleElement()
                .extracting(ChatMessageResult::senderName)
                .isEqualTo("나간사람");
    }

    @Test
    @DisplayName("다른 방의 메시지는 섞이지 않는다")
    void 방_격리() {
        메시지_저장(2);
        chatMessageRepository.save(ChatMessage.send(otherChatRoomId, memberId, "남의 방"));

        List<ChatMessageResult> page = chatRoomQueryService.messages(chatRoomId, memberId, null, null, 50);

        assertThat(page).extracting(ChatMessageResult::content).containsExactly("메시지 2", "메시지 1");
    }

    @Test
    @DisplayName("비멤버 조회는 CHAT_002")
    void 비멤버_조회() {
        assertThatThrownBy(() -> chatRoomQueryService.messages(chatRoomId, leaverId, null, null, 50))
                .isInstanceOf(NotChatRoomMemberException.class);
    }

    @Test
    @DisplayName("없는 방 조회는 CHAT_001 — 남의 방(403)과 구분한다")
    void 없는_방_조회() {
        assertThatThrownBy(() -> chatRoomQueryService.messages(999_999L, memberId, null, null, 50))
                .isInstanceOf(ChatRoomNotFoundException.class);
    }

    private List<Long> 메시지_저장(int count) {
        List<Long> ids = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            ids.add(chatMessageRepository.save(ChatMessage.send(chatRoomId, memberId, "메시지 " + i)).getId());
        }
        return ids;
    }
}

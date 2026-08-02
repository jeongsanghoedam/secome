package com.ssafy.secome.chat.presentation;

import com.ssafy.secome.chat.application.ChatMessageResult;
import com.ssafy.secome.chat.application.ChatRoomQueryService;
import com.ssafy.secome.chat.application.ChatRoomResult;
import com.ssafy.secome.chat.application.MarkChatRoomReadCommand;
import com.ssafy.secome.chat.application.MarkChatRoomReadService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * WebSocket 은 연결된 동안 흘러가는 것만 배달한다. 방 목록과 과거 대화는 일반 REST 다 —
 * 인증·에러 처리도 기존 HTTP 체계 그대로다.
 */
@RestController
@RequestMapping("/chatrooms")
@RequiredArgsConstructor
public class ChatRoomController {

    private final ChatRoomQueryService chatRoomQueryService;
    private final MarkChatRoomReadService markChatRoomReadService;

    @GetMapping
    public ResponseEntity<List<ChatRoomResult>> myChatRooms(@AuthenticationPrincipal Long requesterId) {
        return ResponseEntity.ok(chatRoomQueryService.myChatRooms(requesterId));
    }

    /**
     * 커서 페이지네이션. {@code before} 는 위로 스크롤(과거), {@code after} 는 재연결 후
     * 공백 메꿈이다. 번호 페이지를 쓰지 않는 이유는 조회 중 새 메시지가 끼어들면 페이지가
     * 밀려 같은 메시지가 중복돼 보이기 때문.
     */
    @GetMapping("/{chatRoomId}/messages")
    public ResponseEntity<List<ChatMessageResult>> messages(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long chatRoomId,
            @RequestParam(required = false) Long before,
            @RequestParam(required = false) Long after,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ResponseEntity.ok(
                chatRoomQueryService.messages(chatRoomId, requesterId, before, after, size));
    }

    /** 읽음 위치 전진. 멱등이고 뒤로 가지 않는다 — 같은 값·과거 값으로 다시 불러도 무해. */
    @PutMapping("/{chatRoomId}/read")
    public ResponseEntity<Void> markRead(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long chatRoomId,
            @Valid @RequestBody MarkReadRequest request
    ) {
        markChatRoomReadService.markRead(
                new MarkChatRoomReadCommand(chatRoomId, requesterId, request.lastReadMessageId()));
        return ResponseEntity.noContent().build();
    }
}

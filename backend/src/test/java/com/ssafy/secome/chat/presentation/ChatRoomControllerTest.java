package com.ssafy.secome.chat.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.chat.application.ChatMessageResult;
import com.ssafy.secome.chat.application.ChatRoomNotFoundException;
import com.ssafy.secome.chat.application.ChatRoomQueryService;
import com.ssafy.secome.chat.application.ChatRoomResult;
import com.ssafy.secome.chat.application.MarkChatRoomReadCommand;
import com.ssafy.secome.chat.application.MarkChatRoomReadService;
import com.ssafy.secome.chat.application.NotChatRoomMemberException;
import org.springframework.http.MediaType;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ChatRoomController.class)
@AutoConfigureMockMvc(addFilters = false)
class ChatRoomControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ChatRoomQueryService chatRoomQueryService;

    @MockitoBean
    private MarkChatRoomReadService markChatRoomReadService;

    @Test
    @DisplayName("방 목록은 200 과 방 배열을 반환한다 — 배지용 unreadCount 와 구분선용 lastReadMessageId 포함")
    void 방_목록() throws Exception {
        when(chatRoomQueryService.myChatRooms(any())).thenReturn(List.of(new ChatRoomResult(3L, 7L, 2L, 5L)));

        mockMvc.perform(get("/chatrooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].chatRoomId").value(3))
                .andExpect(jsonPath("$[0].projectId").value(7))
                .andExpect(jsonPath("$[0].unreadCount").value(2))
                .andExpect(jsonPath("$[0].lastReadMessageId").value(5));
    }

    @Test
    @DisplayName("커서와 size 를 그대로 유스케이스에 넘긴다")
    void 커서_전달() throws Exception {
        when(chatRoomQueryService.messages(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of(message()));

        mockMvc.perform(get("/chatrooms/3/messages").param("before", "100").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].messageId").value(11))
                .andExpect(jsonPath("$[0].senderName").value("재은"));

        verify(chatRoomQueryService).messages(eq(3L), any(), eq(100L), eq(null), eq(20));
    }

    @Test
    @DisplayName("커서가 없으면 기본 size 50 으로 최근 내역을 조회한다")
    void 기본_size() throws Exception {
        when(chatRoomQueryService.messages(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of());

        mockMvc.perform(get("/chatrooms/3/messages")).andExpect(status().isOk());

        verify(chatRoomQueryService).messages(eq(3L), any(), eq(null), eq(null), eq(50));
    }

    @Test
    @DisplayName("비멤버 조회는 403 CHAT_002")
    void 비멤버_403() throws Exception {
        when(chatRoomQueryService.messages(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenThrow(new NotChatRoomMemberException(3L, 10L));

        mockMvc.perform(get("/chatrooms/3/messages"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CHAT_002"));
    }

    @Test
    @DisplayName("없는 방 조회는 404 CHAT_001")
    void 없는_방_404() throws Exception {
        when(chatRoomQueryService.messages(any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyInt()))
                .thenThrow(new ChatRoomNotFoundException(3L));

        mockMvc.perform(get("/chatrooms/3/messages"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CHAT_001"));
    }

    @Test
    @DisplayName("읽음 처리는 204 — 경로의 방과 본문의 메시지 id 를 유스케이스에 넘긴다")
    void 읽음_처리_204() throws Exception {
        mockMvc.perform(put("/chatrooms/3/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lastReadMessageId\": 7}"))
                .andExpect(status().isNoContent());

        verify(markChatRoomReadService).markRead(new MarkChatRoomReadCommand(3L, null, 7L));
    }

    @Test
    @DisplayName("lastReadMessageId 가 없으면 400 — 유스케이스에 닿지 않는다")
    void 읽음_처리_본문_누락_400() throws Exception {
        mockMvc.perform(put("/chatrooms/3/read")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());

        verify(markChatRoomReadService, never()).markRead(any());
    }

    private ChatMessageResult message() {
        return new ChatMessageResult(11L, 3L, 10L, "재은", "http://img/1.png", "안녕",
                Instant.parse("2026-07-30T01:00:00Z"));
    }
}

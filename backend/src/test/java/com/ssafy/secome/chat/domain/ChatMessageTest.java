package com.ssafy.secome.chat.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ChatMessageTest {

    @Test
    @DisplayName("보낸 방·사람·내용이 그대로 담긴다")
    void 메시지_생성() {
        ChatMessage message = ChatMessage.send(1L, 10L, "안녕하세요");

        assertThat(message.getChatRoomId()).isEqualTo(1L);
        assertThat(message.getSenderId()).isEqualTo(10L);
        assertThat(message.getContent()).isEqualTo("안녕하세요");
    }

    @Test
    @DisplayName("공백뿐인 내용은 거부한다")
    void 공백_내용() {
        assertThatThrownBy(() -> ChatMessage.send(1L, 10L, "  \n "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("빈 내용은 거부한다")
    void 빈_내용() {
        assertThatThrownBy(() -> ChatMessage.send(1L, 10L, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("내용이 없으면 거부한다")
    void 내용_없음() {
        assertThatThrownBy(() -> ChatMessage.send(1L, 10L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("길이 상한까지는 허용한다")
    void 상한_길이() {
        String content = "가".repeat(ChatMessage.MAX_CONTENT_LENGTH);

        assertThat(ChatMessage.send(1L, 10L, content).getContent()).hasSize(ChatMessage.MAX_CONTENT_LENGTH);
    }

    @Test
    @DisplayName("길이 상한을 넘는 내용은 거부한다 — 폭탄 메시지 차단")
    void 상한_초과() {
        String content = "가".repeat(ChatMessage.MAX_CONTENT_LENGTH + 1);

        assertThatThrownBy(() -> ChatMessage.send(1L, 10L, content))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("채팅방이 없으면 거부한다")
    void 채팅방_없음() {
        assertThatThrownBy(() -> ChatMessage.send(null, 10L, "안녕"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("보낸 사람이 없으면 거부한다")
    void 보낸_사람_없음() {
        assertThatThrownBy(() -> ChatMessage.send(1L, null, "안녕"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

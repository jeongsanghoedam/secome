package com.ssafy.secome.chat.domain;

import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** 방에 처음 들어갔을 때의 최근 N 개. */
    List<ChatMessage> findByChatRoomIdOrderByIdDesc(Long chatRoomId, Limit limit);

    /** 위로 스크롤 — 커서보다 과거. */
    List<ChatMessage> findByChatRoomIdAndIdLessThanOrderByIdDesc(Long chatRoomId, Long before, Limit limit);

    /** 재연결 catch-up — 커서 이후. 오름차순이라 페이지 커서를 응답 마지막 값으로 전진시킬 수 있다. */
    List<ChatMessage> findByChatRoomIdAndIdGreaterThanOrderByIdAsc(Long chatRoomId, Long after, Limit limit);
}

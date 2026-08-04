package com.ssafy.secome.chat.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 방 멤버가 아닌 사람의 조회·구독·전송. STOMP 경로에서는 허용 목록 밖의 목적지·명령을
 * 거부할 때도 이 예외를 쓴다 — 클라이언트가 받는 결과(프레임 거부)가 같고, 거부 사유는
 * 메시지로 로그에 남는다.
 */
public class NotChatRoomMemberException extends BusinessException {

    public NotChatRoomMemberException(Long chatRoomId, Long memberId) {
        super(ErrorCode.CHAT_002, "회원 " + memberId + " 는 채팅방 " + chatRoomId + " 의 멤버가 아닙니다.");
    }

    public NotChatRoomMemberException(String reason) {
        super(ErrorCode.CHAT_002, reason);
    }
}

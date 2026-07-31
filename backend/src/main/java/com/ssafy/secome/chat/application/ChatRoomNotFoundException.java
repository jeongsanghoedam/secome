package com.ssafy.secome.chat.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

public class ChatRoomNotFoundException extends BusinessException {

    public ChatRoomNotFoundException(Long chatRoomId) {
        super(ErrorCode.CHAT_001, "채팅방 " + chatRoomId + " 를 찾을 수 없습니다.");
    }
}

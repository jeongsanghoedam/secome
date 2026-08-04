package com.ssafy.secome.support.storage;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/** 저장소 경계에서 변환된 예외. AWS SDK 예외가 이 타입 밖으로 나가지 않는다. */
public class FileStorageException extends BusinessException {

    public FileStorageException(String message, Throwable cause) {
        super(ErrorCode.FILE_001, message, cause);
    }
}

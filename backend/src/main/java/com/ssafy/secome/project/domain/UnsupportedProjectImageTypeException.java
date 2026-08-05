package com.ssafy.secome.project.domain;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/** 파일 앞부분이 허용 형식(png·jpeg·webp) 중 어느 것도 아닐 때. */
public class UnsupportedProjectImageTypeException extends BusinessException {

    public UnsupportedProjectImageTypeException() {
        super(ErrorCode.PROJECT_009);
    }
}

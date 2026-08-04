package com.ssafy.secome.project.domain;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 대표 이미지 상한({@link ProjectImage#MAX_BYTES})을 넘었을 때.
 *
 * <p>multipart 상한({@code spring.servlet.multipart.max-file-size})보다 작다. 그쪽은 채팅 첨부까지
 * 받아야 해서 더 크고, 그걸 넘으면 우리 코드에 닿기 전에 Spring 이 거부한다.
 */
public class ProjectImageTooLargeException extends BusinessException {

    public ProjectImageTooLargeException(int size) {
        super(ErrorCode.PROJECT_010, "대표 이미지가 상한을 넘었습니다: " + size + " 바이트");
    }
}

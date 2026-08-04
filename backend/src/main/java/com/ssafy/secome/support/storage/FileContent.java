package com.ssafy.secome.support.storage;

import java.io.InputStream;

/**
 * 저장할 파일의 내용. 세 값이 늘 함께 움직여서 묶어 둔다.
 *
 * <p>{@code size} 는 필수다. 없으면 SDK 가 길이를 알아내려고 스트림 전체를 메모리에 담는다.
 *
 * <p>{@code contentType} 은 저장소에 그대로 기록되고, 나중에 브라우저가 이 파일을 받을 때
 * 그 값으로 내려온다. 그래서 <b>여기 담긴 값이 브라우저의 해석 방식을 정한다</b> —
 * 무엇을 허용할지는 부르는 쪽이 검증한다.
 */
public record FileContent(InputStream stream, String contentType, long size) {
}

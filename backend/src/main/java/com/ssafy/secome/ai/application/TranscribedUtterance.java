package com.ssafy.secome.ai.application;

/**
 * STT 가 돌려준 발화 하나. 시각은 <b>오디오 시작 기준 초</b>다.
 *
 * <p>절대 시각으로 바꾸는 것은 부르는 쪽 몫이다 — {@code ai} 서버는 녹음이 언제 시작됐는지 알
 * 필요가 없고, 알려주지도 않았다.
 *
 * <p>화자 필드는 없다. 방 전체 소리를 하나로 섞어 녹음하므로 "누가" 는 알 수 없다.
 */
public record TranscribedUtterance(double startSeconds, double endSeconds, String text) {
}

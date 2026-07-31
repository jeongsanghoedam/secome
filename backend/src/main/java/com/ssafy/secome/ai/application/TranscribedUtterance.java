package com.ssafy.secome.ai.application;

/**
 * STT 가 돌려준 발화 하나. 시각은 <b>오디오 시작 기준 초</b>다.
 */
public record TranscribedUtterance(double startSeconds, double endSeconds, String text) {
}

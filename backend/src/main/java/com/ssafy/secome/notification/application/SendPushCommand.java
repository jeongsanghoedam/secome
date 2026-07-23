package com.ssafy.secome.notification.application;

import java.util.List;

/**
 * "이 회원들에게 이 알림을 보내라." 다른 도메인이 notification 을 부르는 유일한 진입 형태.
 * url 은 알림 클릭 시 열 경로(예: /meetings/42). 없으면 null.
 */
public record SendPushCommand(List<Long> memberIds, String title, String body, String url) {
}

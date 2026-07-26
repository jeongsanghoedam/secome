package com.ssafy.secome.meeting.application;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// 시작 몇 분 전부터 미리 입장을 허용할지. 리마인더 리드타임과는 별개의 노브다.
@ConfigurationProperties(prefix = "meeting")
public record MeetingProperties(@DefaultValue("5") int earlyJoinMinutes) {
}

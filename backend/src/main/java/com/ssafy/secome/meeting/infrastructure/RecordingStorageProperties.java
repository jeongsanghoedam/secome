package com.ssafy.secome.meeting.infrastructure;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * LiveKit 이 녹음 파일을 올릴 S3 호환 저장소. 개발·운영 모두 MinIO 를 쓰지만 프로토콜이 S3 라서
 * 나중에 실제 S3 로 바꿀 때 이 값들만 갈아끼우면 된다.
 *
 * <p>이 자격증명은 LiveKit 에게 넘어간다 — 우리 서버가 업로드하는 것이 아니라 LiveKit 이 직접
 * 올리기 때문이다. 그래서 LiveKit 이 저장소에 네트워크로 닿을 수 있어야 한다.
 *
 * <p>{@code endpoint} 는 업로드와 열람 주소 서명({@link PresignedRecordingFileLocator}) 양쪽에
 * 쓰인다. 서명 대상에 host 가 들어가 발급 후에는 주소를 바꿀 수 없으므로, <b>공개 HTTPS 주소
 * 하나로 통일</b>하고 둘로 나누지 않는다.
 *
 * <p>값이 비면 부팅이 실패한다. 설정 누락은 회의 도중이 아니라 배포 시점에 드러나야 한다 —
 * {@code SessionRecorder} 는 녹음 실패를 삼키므로, 여기서 막지 않으면 아무 세션도 녹음되지
 * 않는 상태로 조용히 운영된다.
 */
@Validated
@ConfigurationProperties(prefix = "recording.storage")
public record RecordingStorageProperties(
        @NotBlank String endpoint,
        @NotBlank String bucket,
        @NotBlank String accessKey,
        @NotBlank String secretKey,
        @DefaultValue("us-east-1") @NotBlank String region,
        // MinIO 는 버킷을 호스트명이 아닌 경로로 받는다 (http://host/bucket/key).
        @DefaultValue("true") boolean forcePathStyle
) {
}

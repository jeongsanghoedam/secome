package com.ssafy.secome.support.storage;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 사용자가 올린 파일을 담는 S3 호환 저장소. 개발·운영 모두 MinIO 다.
 *
 * <p><b>녹음({@code recording.storage})과 값을 공유하지 않는다.</b> 두 저장소는 정책이 갈린다 —
 * 녹음 버킷은 익명 읽기를 끊고 서명 주소로만 열지만, 이 버킷은 익명 읽기를 열어 만료 없는 주소를
 * 쓴다. 한 벌로 묶으면 그 차이가 설정에서 사라진다.
 *
 * <p>{@code endpoint} 는 <b>공개 주소</b>여야 한다. MinIO 의 컨테이너 내부 주소를 넣으면
 * {@code publicUrl} 이 브라우저가 닿을 수 없는 주소를 만든다.
 *
 * <p>{@code bucket} 이름은 그대로 <b>공개 URL 의 경로 prefix</b> 가 된다
 * ({@code https://<endpoint>/<bucket>/<key>}). 그래서 리버스 프록시에 같은 이름의 라우트가
 * 있어야 하고, dev 와 prod 의 버킷 이름이 서로 달라야 한다 — 같으면 라우트 하나가 두 스택을
 * 가리킨다. 자세한 이유는 {@code infra/README.md} 의 "녹음 저장소는 경로가 곧 버킷 이름이다".
 *
 * <p>값이 비면 부팅이 실패한다. 설정 누락은 사용자가 업로드를 누른 순간이 아니라 배포 시점에
 * 드러나야 한다.
 */
@Validated
@ConfigurationProperties(prefix = "file.storage")
public record FileStorageProperties(
        @NotBlank String endpoint,
        @NotBlank String bucket,
        @NotBlank String accessKey,
        @NotBlank String secretKey,
        // MinIO 는 무엇을 넣어도 받지만 SDK 가 값을 요구한다.
        @DefaultValue("us-east-1") @NotBlank String region
) {
}

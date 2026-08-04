package com.ssafy.secome.support.storage;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 사용자가 올린 파일을 담는 S3 호환 저장소. 개발·운영 모두 MinIO 다.
 *
 * <p>이 버킷은 익명 읽기를 열어 만료 없는 주소를 쓴다.
 *
 * <p>{@code endpoint} 는 <b>공개 주소</b>여야 한다. MinIO 의 컨테이너 내부 주소를 넣으면
 * {@code publicUrl} 이 브라우저가 닿을 수 없는 주소를 만든다.
 *
 * <p>{@code bucket} <b>공개 URL 의 경로 prefix</b> 가 된다
 * ({@code https://<endpoint>/<bucket>/<key>}).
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

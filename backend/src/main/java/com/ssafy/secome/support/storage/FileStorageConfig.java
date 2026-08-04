package com.ssafy.secome.support.storage;

import java.net.URI;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

/**
 * {@link MinioFileStorage} 가 쓸 S3 클라이언트를 만든다. 클라이언트를 밖에서 넣어 주면
 * {@code MinioFileStorage} 를 SDK 없이 테스트할 수 있다.
 */
@Configuration
public class FileStorageConfig {

    @Bean
    public S3Client fileS3Client(FileStorageProperties properties) {
        return S3Client.builder()
                .endpointOverride(URI.create(properties.endpoint()))
                .region(Region.of(properties.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                // 버킷을 호스트명이 아닌 경로로 받는다 (https://host/bucket/key). MinIO 가 그렇게
                // 동작하고, 공개 주소의 경로 규칙도 여기에 맞춰져 있다.
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }
}

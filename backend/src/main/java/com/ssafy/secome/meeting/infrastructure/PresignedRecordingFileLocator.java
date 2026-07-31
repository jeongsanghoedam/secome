package com.ssafy.secome.meeting.infrastructure;

import com.ssafy.secome.meeting.application.RecordingFileLocator;
import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

/**
 * {@link RecordingFileLocator} 를 S3 서명 주소(presigned URL)로 구현한다.
 *
 * <p>서명 대상에 <b>host 가 들어간다.</b> 그래서 발급한 뒤 주소만 다른 것으로 갈아끼울 수 없고,
 * 업로드용과 열람용 주소가 다르면 프로퍼티를 둘로 나눠야 한다. 우리는 공개 HTTPS 주소 하나로
 * 통일하기로 해서 {@link RecordingStorageProperties#endpoint()} 를 그대로 쓴다.
 */
@Component
public class PresignedRecordingFileLocator implements RecordingFileLocator {

    // 발급하자마자 쓰이므로 짧아도 된다. ai 서버의 다운로드 타임아웃(120초)보다는 넉넉해야 한다.
    private static final Duration VALID_FOR = Duration.ofMinutes(15);

    private final S3Presigner presigner;
    private final String bucket;

    public PresignedRecordingFileLocator(RecordingStorageProperties storage) {
        this.bucket = storage.bucket();
        this.presigner = S3Presigner.builder()
                .endpointOverride(URI.create(storage.endpoint()))
                .region(Region.of(storage.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(storage.accessKey(), storage.secretKey())))
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(storage.forcePathStyle())
                        .build())
                .build();
    }

    @Override
    public URI temporaryUrl(String objectKey) {
        GetObjectPresignRequest request = GetObjectPresignRequest.builder()
                .signatureDuration(VALID_FOR)
                .getObjectRequest(GetObjectRequest.builder()
                        .bucket(bucket)
                        .key(objectKey)
                        .build())
                .build();
        return URI.create(presigner.presignGetObject(request).url().toString());
    }

    @PreDestroy
    void close() {
        presigner.close();
    }
}

package com.ssafy.secome.support.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@ExtendWith(MockitoExtension.class)
class MinioFileStorageTest {

    private static final String OBJECT_KEY = "projects/12/image/0b7d.png";

    @Mock
    private S3Client s3Client;

    private MinioFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new MinioFileStorage(s3Client, properties("https://secome.io", "upload"));
    }

    private FileStorageProperties properties(String endpoint, String bucket) {
        return new FileStorageProperties(endpoint, bucket, "key", "secret", "us-east-1");
    }

    private FileContent content() {
        byte[] bytes = "png-bytes".getBytes(StandardCharsets.UTF_8);
        return new FileContent(new ByteArrayInputStream(bytes), "image/png", bytes.length);
    }

    @Test
    @DisplayName("저장할 때 버킷·키·Content-Type 을 함께 보낸다")
    void store_sendsBucketKeyAndContentType() {
        storage.store(OBJECT_KEY, content());

        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(captor.capture(), any(RequestBody.class));

        PutObjectRequest request = captor.getValue();
        assertThat(request.bucket()).isEqualTo("upload");
        assertThat(request.key()).isEqualTo(OBJECT_KEY);
        // 이 값이 없으면 브라우저가 이미지를 인라인으로 띄우지 않는다.
        assertThat(request.contentType()).isEqualTo("image/png");
    }

    @Test
    @DisplayName("주소가 영구·불변이므로 무기한 캐시 헤더를 객체에 함께 기록한다")
    void store_marksObjectCacheableForever() {
        storage.store(OBJECT_KEY, content());

        ArgumentCaptor<PutObjectRequest> captor = ArgumentCaptor.forClass(PutObjectRequest.class);
        verify(s3Client).putObject(captor.capture(), any(RequestBody.class));

        assertThat(captor.getValue().cacheControl()).isEqualTo("public, max-age=31536000, immutable");
    }

    @Test
    @DisplayName("저장이 실패하면 SDK 예외가 밖으로 새지 않고 FileStorageException 이 된다")
    void store_translatesSdkFailure() {
        when(s3Client.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
                .thenThrow(SdkClientException.create("연결 끊김"));

        assertThatThrownBy(() -> storage.store(OBJECT_KEY, content()))
                .isInstanceOf(FileStorageException.class)
                .hasMessageContaining(OBJECT_KEY)
                .hasRootCauseInstanceOf(SdkClientException.class);
    }

    @Test
    @DisplayName("삭제할 때 버킷과 키를 보낸다")
    void delete_sendsBucketAndKey() {
        storage.delete(OBJECT_KEY);

        ArgumentCaptor<DeleteObjectRequest> captor = ArgumentCaptor.forClass(DeleteObjectRequest.class);
        verify(s3Client).deleteObject(captor.capture());

        assertThat(captor.getValue().bucket()).isEqualTo("upload");
        assertThat(captor.getValue().key()).isEqualTo(OBJECT_KEY);
    }

    @Test
    @DisplayName("삭제가 실패하면 FileStorageException 이 된다 — 무시할지는 부르는 쪽이 정한다")
    void delete_translatesSdkFailure() {
        when(s3Client.deleteObject(any(DeleteObjectRequest.class)))
                .thenThrow(SdkClientException.create("연결 끊김"));

        assertThatThrownBy(() -> storage.delete(OBJECT_KEY))
                .isInstanceOf(FileStorageException.class);
    }

    @Test
    @DisplayName("공개 주소는 endpoint/버킷/키 를 그대로 이은 것이고 서명이 붙지 않는다")
    void publicUrl_isPlainPathStyleAddress() {
        assertThat(storage.publicUrl(OBJECT_KEY))
                .hasToString("https://secome.io/upload/" + OBJECT_KEY);
    }

    @Test
    @DisplayName("endpoint 끝의 슬래시가 주소에 겹쳐 들어가지 않는다")
    void publicUrl_normalizesTrailingSlash() {
        MinioFileStorage withSlash =
                new MinioFileStorage(s3Client, properties("https://secome.io/", "upload"));

        assertThat(withSlash.publicUrl(OBJECT_KEY))
                .hasToString("https://secome.io/upload/" + OBJECT_KEY);
    }

    @Test
    @DisplayName("같은 키는 항상 같은 주소가 된다 — 브라우저가 캐시할 수 있는 이유")
    void publicUrl_isStableAcrossCalls() {
        assertThat(storage.publicUrl(OBJECT_KEY)).isEqualTo(storage.publicUrl(OBJECT_KEY));
    }
}

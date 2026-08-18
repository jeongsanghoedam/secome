package com.ssafy.secome.support.storage;

import java.net.URI;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * {@link FileStorage} 를 S3 프로토콜로 구현한다.
 *
 * <p>{@code publicUrl} 은 서명하지 않으므로 저장소에 닿지 않는다. 대신 버킷이 익명 읽기로
 * 열려 있다는 전제에 기대므로, 그 설정이 꺼지면 여기서는 아무 증상이 없고 브라우저에서만
 * 403 이 보인다 (버킷 정책은 {@code docker-compose*.yml} 의 {@code minio-init} 에 있다).
 */
@Component
public class MinioFileStorage implements FileStorage {

    /**
     * 주소가 영구·불변이라 브라우저가 다시 물어볼 이유가 없다. Caddy 대신 객체에 기록해 두면
     * 프록시를 우회해도 유지되고, 설정이 한 군데 늘지 않는다.
     *
     * <p>{@code immutable} 이 안전한 것은 <b>업로드마다 새 키를 쓰기 때문</b>이다. 대표 이미지를
     * 교체하면 주소가 달라지므로 같은 주소의 내용이 바뀌는 일이 없다. 같은 키에 덮어쓰는 방식으로
     * 바꾼다면 이 값을 먼저 지워야 한다 — 안 그러면 낡은 이미지가 1년간 남는다.
     */
    private static final String CACHE_FOREVER = "public, max-age=31536000, immutable";

    private final S3Client s3Client;
    private final String bucket;
    private final String endpoint;

    public MinioFileStorage(S3Client fileS3Client, FileStorageProperties properties) {
        this.s3Client = fileS3Client;
        this.bucket = properties.bucket();
        // 주소를 조립할 때 "//" 가 생기지 않게 여기서 한 번만 다듬는다.
        this.endpoint = properties.endpoint().replaceAll("/+$", "");
    }

    @Override
    public void store(String objectKey, FileContent content) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                // 브라우저가 이 값으로 파일을 해석한다. 넣지 않으면 MinIO 가
                // application/octet-stream 으로 기록해서 이미지가 인라인으로 뜨지 않는다.
                .contentType(content.contentType())
                .cacheControl(CACHE_FOREVER)
                .build();
        try {
            s3Client.putObject(request, RequestBody.fromInputStream(content.stream(), content.size()));
        } catch (SdkException e) {
            throw new FileStorageException("파일을 저장하지 못했습니다: " + objectKey, e);
        }
    }

    @Override
    public void delete(String objectKey) {
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .build();
        try {
            s3Client.deleteObject(request);
        } catch (SdkException e) {
            throw new FileStorageException("파일을 삭제하지 못했습니다: " + objectKey, e);
        }
    }

    @Override
    public URI publicUrl(String objectKey) {
        return URI.create(endpoint + "/" + bucket + "/" + objectKey);
    }
}

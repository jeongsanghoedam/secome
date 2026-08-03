package com.ssafy.secome.support.storage;

import java.net.URI;

/**
 * 파일을 바깥 저장소에 넣고, 꺼낼 주소를 만든다.
 *
 * <p>파일 저장은 어느 도메인의 일도 아니고 Spring 설정도 아니라서 {@code support} 에 있다.
 * 도메인이 아니므로 {@code application} ↔ {@code infrastructure} 로 갈라 두지 않았고, 따라서
 * 여기서는 컴파일러가 의존 방향을 막아 주지 않는다. 그럼에도 인터페이스를 두는 이유는 부르는
 * 쪽이 <b>우리 언어로 된 이름 하나만</b> 보게 하려는 것이다 — MinIO 와 AWS SDK 는
 * {@link MinioFileStorage} 한 파일 안에만 있다.
 *
 * <p><b>주소는 만료되지 않는다.</b> 버킷이 익명 읽기로 열려 있어서 주소에 우리 권한이 실리지
 * 않기 때문이다 — 서명하지 않으므로 같은 {@code objectKey} 는 항상 같은 주소가 되고, 브라우저와
 * CDN 이 캐시할 수 있다. 녹음({@code RecordingFileLocator})이 서명 주소를 쓰는 것과 다르다.
 * 거기는 AI 서버가 발급 직후 한 번 내려받고 끝이지만, 여기 파일은 사용자 브라우저가 페이지가
 * 열려 있는 동안 반복해서 읽는다.
 *
 * <p>대가는 <b>키를 아는 사람은 누구나 읽는다</b>는 것이다. 파일 하나를 닫는 방법은
 * {@link #delete} 뿐이다. 그래서 {@code objectKey} 는 열거로 찾을 수 없어야 하고, 부르는 쪽이
 * UUID 를 섞어 만든다.
 *
 * <p>DB 에는 주소가 아니라 <b>{@code objectKey} 를 저장한다.</b> 주소에는 endpoint 와 버킷
 * 이름이 섞여 있어서, 저장해 두면 배포 환경을 옮기거나 도메인이 바뀔 때 과거 데이터가 전부
 * 낡은 주소를 가리킨다.
 */
public interface FileStorage {

    /**
     * {@code objectKey} 자리에 파일을 놓는다. 같은 키가 이미 있으면 덮어쓴다.
     *
     * <p>{@code objectKey} 는 URL 경로에 그대로 들어가므로 URL 에 안전한 문자만 쓴다 — 우리가
     * 키를 만들기 때문에 이스케이프하지 않는다.
     *
     * <p><b>키는 업로드마다 새로 만든다.</b> 같은 키에 덮어쓰면 브라우저가 낡은 내용을 계속
     * 보여준다 — 저장된 파일에 무기한 캐시 헤더가 붙기 때문이다
     * ({@code MinioFileStorage} 의 {@code CACHE_FOREVER}).
     *
     * @throws FileStorageException 저장에 실패했을 때. 파일이 안 올라갔으면 유스케이스도 실패한
     *         것이라 결과값이 아니라 예외로 알린다.
     */
    void store(String objectKey, FileContent content);

    /**
     * 이미 없는 키를 지워도 성공이다.
     *
     * @throws FileStorageException 삭제에 실패했을 때. <b>이 실패가 유스케이스의 실패인지는
     *         부르는 쪽이 정한다</b> — 대표 이미지를 교체할 때 새 파일이 올라갔다면 옛 파일이
     *         안 지워진 것은 대개 유스케이스의 실패가 아니다.
     */
    void delete(String objectKey);

    /** 만료되지 않는 공개 주소. 저장소에 닿지 않는 문자열 조립이라 파일이 있는지는 확인하지 않는다. */
    URI publicUrl(String objectKey);
}

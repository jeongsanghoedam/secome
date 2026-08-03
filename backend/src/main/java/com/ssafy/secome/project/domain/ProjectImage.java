package com.ssafy.secome.project.domain;

/**
 * 대표 이미지가 될 수 있는 파일. 이 타입이 만들어졌다면 형식과 크기가 이미 통과한 것이다.
 *
 * <p>바이트를 전부 들고 있다. 형식 판별에 앞부분이 필요하고 저장에 길이가 필요해서, 스트림으로
 * 흘리면 두 번 읽거나 되감아야 한다. 상한이 {@value #MAX_BYTES} 바이트라 그냥 담는 편이 싸다.
 */
public final class ProjectImage {

    public static final int MAX_BYTES = 5 * 1024 * 1024;

    private final byte[] bytes;
    private final ProjectImageType type;

    private ProjectImage(byte[] bytes, ProjectImageType type) {
        this.bytes = bytes;
        this.type = type;
    }

    /**
     * 크기 → 형식 순으로 본다. 큰 파일을 판별부터 하면 5MB 짜리 HTML 이 "형식이 틀렸다"는 답을
     * 받는데, 올린 사람이 알아야 하는 건 대개 먼저 걸린 쪽이다.
     */
    public static ProjectImage of(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new IllegalArgumentException("이미지 파일이 비어 있습니다.");
        }
        if (bytes.length > MAX_BYTES) {
            throw new ProjectImageTooLargeException(bytes.length);
        }
        return new ProjectImage(bytes, ProjectImageType.detect(bytes));
    }

    public byte[] bytes() {
        return bytes;
    }

    public int size() {
        return bytes.length;
    }

    /** 저장소에 기록되고, 나중에 브라우저가 이 값으로 파일을 해석한다. */
    public String contentType() {
        return type.contentType();
    }

    public String extension() {
        return type.extension();
    }
}

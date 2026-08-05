package com.ssafy.secome.project.domain;

import com.ssafy.secome.support.media.ImageType;
import java.util.EnumSet;
import java.util.Set;

/**
 * 대표 이미지가 될 수 있는 파일. 이 타입이 만들어졌다면 형식과 크기가 이미 통과한 것이다.
 *
 * <p>형식 판별은 {@link ImageType} 이 바이트로 하고, <b>무엇을 받을지는 여기서 정한다.</b>
 * 판별과 정책을 나눠 둔 이유는 채팅 첨부가 같은 판별을 쓰면서 다른 목록을 갖기 때문이다.
 *
 * <p>바이트를 전부 들고 있다. 형식 판별에 앞부분이 필요하고 저장에 길이가 필요해서, 스트림으로
 * 흘리면 두 번 읽거나 되감아야 한다. 상한이 {@value #MAX_BYTES} 바이트라 그냥 담는 편이 싸다.
 */
public final class ProjectImage {

    public static final int MAX_BYTES = 5 * 1024 * 1024;

    // 대표 이미지는 사진이라 이 셋으로 충분하다. GIF 를 넣지 않은 것은 지금 쓸 이유가 없어서다.
    private static final Set<ImageType> ALLOWED = EnumSet.of(ImageType.PNG, ImageType.JPEG, ImageType.WEBP);

    private final byte[] bytes;
    private final ImageType type;

    private ProjectImage(byte[] bytes, ImageType type) {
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
        ImageType type = ImageType.sniff(bytes)
                .filter(ALLOWED::contains)
                .orElseThrow(UnsupportedProjectImageTypeException::new);
        return new ProjectImage(bytes, type);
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

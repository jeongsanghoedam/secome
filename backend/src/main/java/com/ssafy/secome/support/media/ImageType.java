package com.ssafy.secome.support.media;

import java.util.Arrays;
import java.util.Optional;

/**
 * 파일 앞부분의 바이트로 이미지 형식을 알아낸다.
 *
 * <p>확장자나 요청의 {@code Content-Type} 을 믿지 않는다. 둘 다 올리는 쪽이 마음대로 적을 수
 * 있는 값이라, {@code image/png} 라고 말하는 HTML 파일을 막지 못한다.
 *
 * <p><b>여기 있는 것은 판별뿐이고 허용 여부는 정하지 않는다.</b> 무엇을 받을지는 도메인마다
 * 다르다 — 프로젝트 대표 이미지는 png·jpeg·webp 만 받고, 채팅 첨부는 더 넓다. 그래서 이 enum 은
 * "이게 무엇인가"에만 답하고, "받아도 되는가"는 부르는 쪽이 판단한다.
 *
 * <p>SVG 는 여기 없고 앞으로도 넣지 않는다. 스크립트를 담을 수 있는 XML 이라 이미지로 취급하면
 * 안 된다 — 우리 파일은 앱과 같은 도메인에서 저장된 {@code Content-Type} 으로 내려오므로, SVG 를
 * 이미지로 인정하는 순간 업로드가 우리 오리진에서 실행되는 스크립트가 된다.
 */
public enum ImageType {

    PNG("image/png", "png") {
        @Override
        boolean matches(byte[] bytes) {
            return startsWith(bytes, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);
        }
    },
    JPEG("image/jpeg", "jpg") {
        @Override
        boolean matches(byte[] bytes) {
            return startsWith(bytes, 0xFF, 0xD8, 0xFF);
        }
    },
    WEBP("image/webp", "webp") {
        @Override
        boolean matches(byte[] bytes) {
            // RIFF 컨테이너라 앞 4바이트만으로는 다른 RIFF 파일(wav 등)과 구분되지 않는다.
            // 8~11 번째의 "WEBP" 까지 봐야 한다.
            return startsWith(bytes, 'R', 'I', 'F', 'F')
                    && startsWithAt(bytes, 8, 'W', 'E', 'B', 'P');
        }
    };

    private final String contentType;
    private final String extension;

    ImageType(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    abstract boolean matches(byte[] bytes);

    /** 아는 이미지 형식이 아니면 빈 값. 거부할지는 부르는 쪽이 정한다. */
    public static Optional<ImageType> sniff(byte[] bytes) {
        if (bytes == null) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(type -> type.matches(bytes))
                .findFirst();
    }

    static boolean startsWith(byte[] bytes, int... signature) {
        return startsWithAt(bytes, 0, signature);
    }

    static boolean startsWithAt(byte[] bytes, int offset, int... signature) {
        if (bytes.length < offset + signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[offset + i] != (byte) signature[i]) {
                return false;
            }
        }
        return true;
    }

    /** 저장소에 기록되고, 나중에 브라우저가 이 값으로 파일을 해석한다. */
    public String contentType() {
        return contentType;
    }

    public String extension() {
        return extension;
    }
}

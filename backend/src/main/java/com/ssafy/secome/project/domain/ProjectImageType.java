package com.ssafy.secome.project.domain;

/**
 * 대표 이미지로 허용하는 형식.
 *
 * <p>확장자나 요청의 {@code Content-Type} 을 믿지 않고 <b>파일 앞부분의 바이트로 판별한다.</b>
 * 둘 다 올리는 쪽이 마음대로 적을 수 있는 값이라, {@code image/png} 라고 말하는 HTML 파일을
 * 막지 못한다.
 *
 * <p><b>SVG 는 일부러 없다.</b> SVG 는 스크립트를 담을 수 있는 XML 이고, 우리 파일은 앱과 같은
 * 도메인의 경로에서 원래 {@code Content-Type} 으로 내려온다. 그래서 SVG 를 허용하면 업로드가 곧
 * 우리 오리진에서 실행되는 스크립트가 된다. 목록에 없으므로 판별에서 자동으로 걸린다.
 */
public enum ProjectImageType {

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
                    && bytes.length >= 12
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
    };

    private final String contentType;
    private final String extension;

    ProjectImageType(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    abstract boolean matches(byte[] bytes);

    /** 어느 형식도 아니면 {@link UnsupportedProjectImageTypeException}. */
    static ProjectImageType detect(byte[] bytes) {
        for (ProjectImageType type : values()) {
            if (type.matches(bytes)) {
                return type;
            }
        }
        throw new UnsupportedProjectImageTypeException();
    }

    static boolean startsWith(byte[] bytes, int... signature) {
        if (bytes.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (bytes[i] != (byte) signature[i]) {
                return false;
            }
        }
        return true;
    }

    public String contentType() {
        return contentType;
    }

    public String extension() {
        return extension;
    }
}

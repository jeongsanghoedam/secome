package com.ssafy.secome.support.media;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ImageTypeTest {

    @Test
    @DisplayName("png·jpeg·webp 를 바이트로 알아낸다")
    void 판별() {
        assertThat(ImageType.sniff(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}))
                .contains(ImageType.PNG);
        assertThat(ImageType.sniff(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0}))
                .contains(ImageType.JPEG);
        assertThat(ImageType.sniff(new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'}))
                .contains(ImageType.WEBP);
    }

    @Test
    @DisplayName("모르는 형식은 예외가 아니라 빈 값이다 — 거부할지는 부르는 쪽이 정한다")
    void 모르는_형식은_빈_값() {
        assertThat(ImageType.sniff("<html></html>".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(ImageType.sniff("%PDF-1.7".getBytes(StandardCharsets.UTF_8))).isEmpty();
        assertThat(ImageType.sniff(new byte[0])).isEmpty();
        assertThat(ImageType.sniff(null)).isEmpty();
    }

    @Test
    @DisplayName("RIFF 로 시작해도 WEBP 가 아니면 이미지가 아니다")
    void riff_이지만_webp_아님() {
        byte[] wav = new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E'};

        assertThat(ImageType.sniff(wav)).isEmpty();
    }

    @Test
    @DisplayName("시그니처보다 짧은 파일에도 터지지 않는다")
    void 너무_짧은_파일() {
        assertThat(ImageType.sniff(new byte[] {(byte) 0x89, 'P'})).isEmpty();
        assertThat(ImageType.sniff(new byte[] {'R', 'I', 'F', 'F'})).isEmpty();
    }
}

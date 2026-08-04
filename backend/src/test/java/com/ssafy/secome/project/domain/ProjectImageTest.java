package com.ssafy.secome.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ProjectImageTest {

    private static byte[] png() {
        return new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
    }

    private static byte[] jpeg() {
        return new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
    }

    private static byte[] webp() {
        return new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 0, 0};
    }

    @Test
    @DisplayName("png 은 확장자·Content-Type 이 바이트에서 나온다")
    void png_이_통과한다() {
        ProjectImage image = ProjectImage.of(png());

        assertThat(image.contentType()).isEqualTo("image/png");
        assertThat(image.extension()).isEqualTo("png");
        assertThat(image.size()).isEqualTo(png().length);
    }

    @Test
    @DisplayName("jpeg 이 통과한다")
    void jpeg_이_통과한다() {
        assertThat(ProjectImage.of(jpeg()).contentType()).isEqualTo("image/jpeg");
    }

    @Test
    @DisplayName("webp 이 통과한다")
    void webp_이_통과한다() {
        assertThat(ProjectImage.of(webp()).contentType()).isEqualTo("image/webp");
    }

    @Test
    @DisplayName("RIFF 로 시작하지만 WEBP 가 아니면 거부한다 — 앞 4바이트만 보면 wav 가 통과한다")
    void riff_이지만_webp_아니면_거부() {
        byte[] wav = new byte[] {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'A', 'V', 'E', 0, 0};

        assertThatThrownBy(() -> ProjectImage.of(wav))
                .isInstanceOf(UnsupportedProjectImageTypeException.class);
    }

    @Test
    @DisplayName("SVG 는 거부한다 — 우리 오리진에서 실행되는 스크립트가 될 수 있다")
    void svg_는_거부() {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script/></svg>"
                .getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> ProjectImage.of(svg))
                .isInstanceOf(UnsupportedProjectImageTypeException.class);
    }

    @Test
    @DisplayName("확장자가 아니라 바이트로 판별하므로 이름만 png 인 파일은 거부한다")
    void 내용이_이미지가_아니면_거부() {
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> ProjectImage.of(html))
                .isInstanceOf(UnsupportedProjectImageTypeException.class);
    }

    @Test
    @DisplayName("5MB 를 넘으면 형식보다 크기를 먼저 알려준다")
    void 상한을_넘으면_거부() {
        byte[] tooBig = new byte[ProjectImage.MAX_BYTES + 1];
        System.arraycopy(png(), 0, tooBig, 0, png().length);

        assertThatThrownBy(() -> ProjectImage.of(tooBig))
                .isInstanceOf(ProjectImageTooLargeException.class);
    }

    @Test
    @DisplayName("상한과 같은 크기는 통과한다")
    void 상한과_같으면_통과() {
        byte[] exactly = new byte[ProjectImage.MAX_BYTES];
        System.arraycopy(png(), 0, exactly, 0, png().length);

        assertThat(ProjectImage.of(exactly).size()).isEqualTo(ProjectImage.MAX_BYTES);
    }

    @Test
    @DisplayName("빈 파일은 거부한다")
    void 빈_파일은_거부() {
        assertThatThrownBy(() -> ProjectImage.of(new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("시그니처보다 짧은 파일이 예외 없이 거부된다")
    void 너무_짧은_파일은_거부() {
        assertThatThrownBy(() -> ProjectImage.of(new byte[] {(byte) 0x89, 'P'}))
                .isInstanceOf(UnsupportedProjectImageTypeException.class);
    }
}

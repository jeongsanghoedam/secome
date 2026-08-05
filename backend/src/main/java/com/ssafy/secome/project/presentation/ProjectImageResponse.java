package com.ssafy.secome.project.presentation;

import java.net.URI;

/** 방금 올린 대표 이미지의 주소. 만료되지 않으므로 그대로 {@code <img src>} 에 쓸 수 있다. */
public record ProjectImageResponse(String imageUrl) {

    public static ProjectImageResponse from(URI imageUrl) {
        return new ProjectImageResponse(imageUrl.toString());
    }
}

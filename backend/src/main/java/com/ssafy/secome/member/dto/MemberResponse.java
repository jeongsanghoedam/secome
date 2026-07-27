package com.ssafy.secome.member.dto;

import com.ssafy.secome.member.domain.Member;
import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonFormat;

/** 응답 필드는 프론트 계약(/api/users)에 맞춰 userId 로 내려간다. */
public record MemberResponse(
        Long userId,
        String email,
        String nickname,
        String profileImageUrl,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt
) {

    public static MemberResponse from(Member member) {
        return new MemberResponse(
                member.getId(),
                member.getEmail(),
                member.getName(),
                // 프로필 이미지는 저장하지 않는다.
                null,
                member.getCreatedAt()
        );
    }
}

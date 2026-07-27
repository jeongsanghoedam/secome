package com.ssafy.secome.member.presentation;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ssafy.secome.member.application.MemberResult;
import java.time.Instant;

public record MemberResponse(
        Long memberId,
        String email,
        String nickname,
        String profileImageUrl,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss'Z'", timezone = "UTC")
        Instant createdAt
) {

    public static MemberResponse from(MemberResult member) {
        return new MemberResponse(
                member.memberId(),
                member.email(),
                member.name(),
                member.profileImageUrl(),
                member.createdAt()
        );
    }
}

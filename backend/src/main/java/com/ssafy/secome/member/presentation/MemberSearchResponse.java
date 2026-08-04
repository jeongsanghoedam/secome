package com.ssafy.secome.member.presentation;

import com.ssafy.secome.member.application.MemberResult;

public record MemberSearchResponse(
        Long memberId,
        String email,
        String name,
        String profileImageUrl
) {

    public static MemberSearchResponse from(MemberResult member) {
        return new MemberSearchResponse(
                member.memberId(),
                member.email(),
                member.name(),
                member.profileImageUrl()
        );
    }
}

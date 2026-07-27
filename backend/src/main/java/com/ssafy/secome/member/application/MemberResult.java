package com.ssafy.secome.member.application;

import com.ssafy.secome.member.domain.Member;
import java.time.Instant;

/** 엔티티가 presentation 까지 넘어가지 않도록, application 이 내보내는 멤버 표현. */
public record MemberResult(
        Long memberId,
        String email,
        String name,
        String profileImageUrl,
        Instant createdAt
) {

    public static MemberResult from(Member member) {
        return new MemberResult(
                member.getId(),
                member.getEmail(),
                member.getName(),
                member.getProfileImageUrl(),
                member.getCreatedAt()
        );
    }
}

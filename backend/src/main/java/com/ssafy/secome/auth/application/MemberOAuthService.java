package com.ssafy.secome.auth.application;

import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberOAuthService {

    private final MemberRepository memberRepository;

    /**
     * 소셜 계정으로 회원을 찾고, 없으면 그 자리에서 가입시킨다.
     * provider + oauthId 에 유니크 제약이 걸려 있어 중복 가입은 DB 가 막는다.
     */
    @Transactional
    public Member getOrRegister(OAuthUserInfo userInfo) {
        return memberRepository.findByProviderAndOauthId(userInfo.provider(), userInfo.oauthId())
                .orElseGet(() -> memberRepository.save(
                        Member.register(userInfo.provider(), userInfo.oauthId(), userInfo.email())
                ));
    }
}

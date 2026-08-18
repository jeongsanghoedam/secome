package com.ssafy.secome.member.application;

import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberRegistrationService {

    private final MemberRepository memberRepository;

    /**
     * 소셜 계정으로 회원을 찾고, 없으면 그 자리에서 가입시킨다.
     * 이미 있는 회원이면 로그인할 때마다 프로필을 최신 값으로 갱신한다.
     */
    @Transactional
    public Long getOrRegister(SocialMemberRegisterCommand command) {
        Member member = memberRepository.findByProviderAndOauthId(command.provider(), command.oauthId())
                .orElseGet(() -> memberRepository.save(
                        Member.register(command.provider(), command.oauthId(), command.email(),
                                command.name(), command.profileImageUrl())
                ));
        member.updateProfile(command.name(), command.profileImageUrl());
        return member.getId();
    }
}

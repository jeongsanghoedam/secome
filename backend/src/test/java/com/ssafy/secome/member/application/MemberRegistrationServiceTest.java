package com.ssafy.secome.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberRegistrationServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private MemberRegistrationService memberRegistrationService;

    @Test
    @DisplayName("이미 가입한 회원이면 다시 저장하지 않고 프로필만 갱신한다")
    void 기존_회원_프로필_갱신() {
        Member member = Member.register("google", "1234", "a@ssafy.com", "예전이름", "https://old.jpg");
        given(memberRepository.findByProviderAndOauthId("google", "1234")).willReturn(Optional.of(member));

        memberRegistrationService.getOrRegister(
                new SocialMemberRegisterCommand("google", "1234", "a@ssafy.com", "새이름", "https://new.jpg"));

        assertThat(member.getName()).isEqualTo("새이름");
        assertThat(member.getProfileImageUrl()).isEqualTo("https://new.jpg");
        verify(memberRepository, never()).save(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("소셜에서 이름을 주지 않으면 기존 값을 지우지 않는다")
    void 값_없으면_기존_유지() {
        Member member = Member.register("google", "1234", "a@ssafy.com", "예전이름", "https://old.jpg");
        given(memberRepository.findByProviderAndOauthId("google", "1234")).willReturn(Optional.of(member));

        memberRegistrationService.getOrRegister(
                new SocialMemberRegisterCommand("google", "1234", "a@ssafy.com", null, null));

        assertThat(member.getName()).isEqualTo("예전이름");
        assertThat(member.getProfileImageUrl()).isEqualTo("https://old.jpg");
    }

    @Test
    @DisplayName("처음 보는 소셜 계정이면 프로필까지 담아 가입시킨다")
    void 신규_가입() {
        given(memberRepository.findByProviderAndOauthId("google", "9999")).willReturn(Optional.empty());
        given(memberRepository.save(ArgumentMatchers.any(Member.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        memberRegistrationService.getOrRegister(
                new SocialMemberRegisterCommand("google", "9999", "b@ssafy.com", "가입자", "https://new.jpg"));

        verify(memberRepository).save(ArgumentMatchers.argThat(saved ->
                "가입자".equals(saved.getName()) && "https://new.jpg".equals(saved.getProfileImageUrl())));
    }
}

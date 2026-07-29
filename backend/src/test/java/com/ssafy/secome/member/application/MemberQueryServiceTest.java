package com.ssafy.secome.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.application.MemberProfile;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MemberQueryServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private MemberQueryService memberQueryService;

    @Test
    @DisplayName("멤버 정보를 조회한다")
    void 멤버_조회() {
        Member member = Member.register("google", "1234", "a@ssafy.com", "secome", "https://lh3.google.com/a/photo.jpg");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        MemberResult found = memberQueryService.getMember(1L);

        assertThat(found.email()).isEqualTo("a@ssafy.com");
        assertThat(found.name()).isEqualTo("secome");
        assertThat(found.profileImageUrl()).isEqualTo("https://lh3.google.com/a/photo.jpg");
    }

    @Test
    @DisplayName("존재하지 않는 멤버면 NotFoundException 을 던진다")
    void 멤버_없음() {
        given(memberRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberQueryService.getMember(999L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("여러 멤버의 프로필을 memberId 기준 Map으로 조회한다")
    void 프로필_묶음_조회() {
        Member member = Member.register("google", "1234", "a@ssafy.com", "secome", "https://lh3.google.com/a/photo.jpg");
        ReflectionTestUtils.setField(member, "id", 1L);
        given(memberRepository.findAllById(List.of(1L))).willReturn(List.of(member));

        Map<Long, MemberProfile> profiles = memberQueryService.profilesOf(List.of(1L));

        assertThat(profiles).hasSize(1);
        MemberProfile profile = profiles.get(1L);
        assertThat(profile.name()).isEqualTo("secome");
        assertThat(profile.email()).isEqualTo("a@ssafy.com");
        assertThat(profile.profileImageUrl()).isEqualTo("https://lh3.google.com/a/photo.jpg");
    }

    @Test
    @DisplayName("존재하지 않는 memberId는 결과 Map에서 빠진다")
    void 프로필_묶음_조회_존재하지않는_id는_제외() {
        given(memberRepository.findAllById(List.of(999L))).willReturn(List.of());

        Map<Long, MemberProfile> profiles = memberQueryService.profilesOf(List.of(999L));

        assertThat(profiles).isEmpty();
    }
}

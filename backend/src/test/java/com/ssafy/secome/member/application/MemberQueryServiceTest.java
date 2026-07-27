package com.ssafy.secome.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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

        Member found = memberQueryService.getMember(1L);

        assertThat(found.getEmail()).isEqualTo("a@ssafy.com");
        assertThat(found.getName()).isEqualTo("secome");
        assertThat(found.getProfileImageUrl()).isEqualTo("https://lh3.google.com/a/photo.jpg");
    }

    @Test
    @DisplayName("존재하지 않는 멤버면 NotFoundException 을 던진다")
    void 멤버_없음() {
        given(memberRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberQueryService.getMember(999L))
                .isInstanceOf(NotFoundException.class);
    }
}

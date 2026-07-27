package com.ssafy.secome.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import com.ssafy.secome.member.dto.MemberResponse;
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
    @DisplayName("유저 정보를 조회한다")
    void 유저_조회() {
        Member member = Member.register("google", "1234", "a@ssafy.com", "secome", "https://lh3.google.com/a/photo.jpg");
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));

        MemberResponse response = memberQueryService.getMemberInfo(1L);

        assertThat(response.email()).isEqualTo("a@ssafy.com");
        assertThat(response.nickname()).isEqualTo("secome");
        assertThat(response.profileImageUrl()).isEqualTo("https://lh3.google.com/a/photo.jpg");
    }

    @Test
    @DisplayName("존재하지 않는 유저면 NotFoundException 을 던진다")
    void 유저_없음() {
        given(memberRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> memberQueryService.getMemberInfo(999L))
                .isInstanceOf(NotFoundException.class);
    }
}

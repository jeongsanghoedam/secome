package com.ssafy.secome.member.application;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.application.MemberReader;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import com.ssafy.secome.member.dto.MemberResponse;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MemberQueryService implements MemberReader {

    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public MemberResponse getMemberInfo(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 유저입니다: " + memberId));
        return MemberResponse.from(member);
    }

    @Override
    public Map<Long, String> namesOf(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds).stream()
                .filter(member -> member.getName() != null)
                .collect(Collectors.toMap(Member::getId, Member::getName));
    }
}

package com.ssafy.secome.member.application;

import com.ssafy.secome.meeting.application.MemberReader;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MemberQueryService implements MemberReader {

    private final MemberRepository memberRepository;

    @Override
    public Map<Long, String> namesOf(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds).stream()
                .filter(member -> member.getName() != null)
                .collect(Collectors.toMap(Member::getId, Member::getName));
    }
}

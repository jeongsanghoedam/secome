package com.ssafy.secome.member.application;

import com.ssafy.secome.chat.application.SenderProfile;
import com.ssafy.secome.chat.application.SenderReader;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.application.MemberProfile;
import com.ssafy.secome.meeting.application.MemberReader;
import com.ssafy.secome.member.domain.Member;
import com.ssafy.secome.member.domain.MemberRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MemberQueryService implements MemberReader, SenderReader {

    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public MemberResult getMember(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 멤버입니다: " + memberId));
        return MemberResult.from(member);
    }

    // 프로젝트원 초대 화면의 자동완성용. limit 은 클라이언트 입력이라 상한을 둔다
    @Transactional(readOnly = true)
    public List<MemberResult> searchByEmail(String email, int limit) {
        Limit capped = Limit.of(Math.clamp(limit, 1, 50));
        return memberRepository.findByEmailContainingIgnoreCaseOrderByEmailAsc(email, capped).stream()
                .map(MemberResult::from)
                .toList();
    }

    // 목록 화면처럼 여러 명의 프로필이 한 번에 필요할 때. 건건이 getMember 를 부르면 N 번 조회된다
    @Transactional(readOnly = true)
    public List<MemberResult> getMembers(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds).stream()
                .map(MemberResult::from)
                .toList();
    }

    @Override
    public Map<Long, String> namesOf(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds).stream()
                .filter(member -> member.getName() != null)
                .collect(Collectors.toMap(Member::getId, Member::getName));
    }

    // chat 은 메시지 한 건마다 발신자 하나만 필요하다. 탈퇴·추방돼도 member 행은 남으므로 조회된다.
    @Override
    @Transactional(readOnly = true)
    public SenderProfile profileOf(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new NotFoundException("존재하지 않는 멤버입니다: " + memberId));
        return new SenderProfile(member.getId(), member.getName(), member.getProfileImageUrl());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, SenderProfile> senderProfilesOf(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds).stream()
                .collect(Collectors.toMap(
                        Member::getId,
                        m -> new SenderProfile(m.getId(), m.getName(), m.getProfileImageUrl())));
    }

    @Override
    public Map<Long, MemberProfile> profilesOf(Collection<Long> memberIds) {
        return memberRepository.findAllById(memberIds).stream()
                .collect(Collectors.toMap(
                        Member::getId,
                        m -> new MemberProfile(m.getId(), m.getName(), m.getEmail(), m.getProfileImageUrl())));
    }
}

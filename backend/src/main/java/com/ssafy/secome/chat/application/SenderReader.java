package com.ssafy.secome.chat.application;

import java.util.Collection;
import java.util.Map;

/**
 * chat 이 member 에서 읽는 것을 담는 경계 계약. 구현체는 member 도메인에서 제공한다.
 *
 * <p>프론트가 프로젝트 멤버 목록으로 senderId 를 매핑하게 두면 탈퇴·추방된 발신자의 이름이
 * 깨진다(그 목록에 없다). member 계정 자체는 남으므로 서버가 붙여 내려준다.
 */
public interface SenderReader {

    SenderProfile profileOf(Long memberId);

    /** 과거 내역 한 페이지의 발신자를 한 번에 — 건건이 읽으면 N 번 조회된다. */
    Map<Long, SenderProfile> senderProfilesOf(Collection<Long> memberIds);
}

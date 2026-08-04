package com.ssafy.secome.member.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByProviderAndOauthId(String provider, String oauthId);

    List<Member> findByEmailContainingIgnoreCaseOrderByEmailAsc(String email, Limit limit);
}

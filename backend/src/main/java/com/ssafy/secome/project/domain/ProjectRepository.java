package com.ssafy.secome.project.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByInviteCode(String inviteCode);

    // 합류 전용 조회. SELECT ... FOR UPDATE 로 프로젝트 행을 잠가, 같은 코드로 동시에
    // 들어오는 합류 요청을 직렬화한다 (정원 검사와 저장 사이의 race 차단).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findByInviteCode(String inviteCode);
}

package com.ssafy.secome.project.domain;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ProjectRepository extends JpaRepository<Project, Long> {

    boolean existsByInviteCode(String inviteCode);

    // 주간 배치가 도는 대상. id 만 읽어 이름·설명(TEXT)까지 끌어오지 않는다 — 배치는
    // 프로젝트마다 연혁을 만들 뿐 프로젝트의 내용을 읽지 않는다.
    @Query("SELECT p.id FROM Project p ORDER BY p.id")
    List<Long> findAllIds();

    // 합류 전용 조회. SELECT ... FOR UPDATE 로 프로젝트 행을 잠가, 같은 코드로 동시에
    // 들어오는 합류 요청을 직렬화한다 (정원 검사와 저장 사이의 race 차단).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findByInviteCode(String inviteCode);

    // 인터뷰 답변 추가 전용 조회. 위와 같은 이유로 프로젝트 행을 잠근다 — 누적 상한·중복
    // 검사와 저장 사이가 read-then-write 라, 동시 요청(더블클릭·두 탭)이 상한을 뚫거나
    // 중복 검사를 비껴갈 수 있다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Project> findWithLockById(Long id);
}

# 0008. 회의 입장 마감 기준을 세션 계획 초과가 아닌 명시적 종료로 통일

- 날짜: 2026-07-27
- 상태: Accepted

## 맥락 (Context)

`MeetingJoinService.join()`(`MeetingJoinService.java:41`)은 "이미 끝난 회의"에는 입장을 막아야
한다. 그런데 회의에는 호스트가 명시적으로 누르는 종료(`Meeting.isJoinClosed()` — `endStartedAt`/
`endedAt`/`canceledAt` 중 하나라도 있으면 true, `Meeting.java:140`)와 별개로, 세션 계획(총
소요시간)이라는 또 다른 시간 정보가 있었다.

변경 전 코드는 `Meeting.isNoLongerJoinable(now, plannedDuration)`을 통해 세션 계획이 있는 회의는
`startAt + plannedDuration`을 지나면 호스트가 아직 `end()`를 호출하지 않았어도 자동으로 입장을
막았다(재접속 포함). 그런데 회의가 계획보다 길어지는 경우(흔함), 아직 실제로는 진행 중인데
네트워크가 끊겨 재접속하려는 참가자가 못 들어오는 문제가 있었다.

## 결정 (Decision)

입장 마감 판단을 `Meeting.isJoinClosed()`(명시적 종료/종료 진행 중/취소) 하나로 통일한다.
세션 계획 총 소요시간(`plannedDuration`)은 더 이상 입장 차단 기준으로 쓰지 않는다.
`Meeting.isNoLongerJoinable(Instant, Duration)`을 삭제하고, `MeetingJoinService.join()`은
`meeting.isJoinClosed()`만 검사한다(`MeetingJoinService.java:45`). 이에 따라 이 판단에만 쓰이던
`MeetingJoinService`의 `SessionRepository` 의존성도 함께 제거했다.

## 근거 (Rationale)

- 세션 계획 초과 자동 마감은 "호스트가 종료를 깜빡해도 방치된 회의방이 무한정 열려있지 않게 한다"는
  의도였지만, 실제로는 계획보다 길어지는 회의가 흔해서 트레이드오프가 반대 방향으로 작용했다 —
  진행 중인 회의에서 재접속하려는 참가자가 튕겨나가는 게 더 자주 발생하는 실패 모드였다.
- 대안으로 "계획 시각에 여유(buffer)를 더해 마감선만 뒤로 미룬다"도 검토했으나, 문제를 늦출 뿐 버퍼를
  넘기면 재발하고 버퍼 값 자체도 근거 없이 임의로 정해야 해서 채택하지 않았다.
- 세션 계획이 없는 회의는 이미 시간 기반 자동 마감이 없고 오직 명시적 종료로만 닫혔다(기존
  `MeetingJoinServiceTest`의 "세션 없는 회의는 자동 종료 안 함" 케이스). 계획이 있는 회의만 다른
  규칙을 적용할 근거가 약했고, 규칙을 하나로 통일하면 코드도 단순해진다.

## 결과 (Consequences)

- (+) 회의가 계획보다 길어져도 호스트가 `end()`를 부르기 전까지는 재접속을 포함해 계속 입장할 수
  있다 — 재접속 튕김 문제가 해소된다.
- (+) `MeetingJoinService`가 `SessionRepository`에 의존하지 않게 되어, "입장 가능 여부"와 "세션
  계획"이라는 서로 다른 관심사가 코드 레벨에서도 분리됐다.
- (−/제약) 호스트가 종료를 깜빡하고 완전히 사라지면, 이제 시간 기반 안전장치가 전혀 없어 회의방이
  무기한 열려있는 상태로 남을 수 있다. 이 문제는 [0009](0009-host-disconnect-on-demand-self-claim.md)의
  온디맨드 셀프 클레임으로 "누군가 회의를 이어가려는 시도가 있을 때"는 대응하지만, 참가자 전원이
  이탈한 경우까지는 다루지 않는다(그 케이스는 활성 피해가 없다고 판단해 의도적으로 미대응 — 0009 참고).

## 관련 (Related)

- [0005. 회의 종료(`/end`)의 DB·LiveKit 정합성 처리](0005-meeting-end-consistency.md)
- [0009. 호스트 부재 시 참가자 본인의 온디맨드 셀프 클레임 허용](0009-host-disconnect-on-demand-self-claim.md)

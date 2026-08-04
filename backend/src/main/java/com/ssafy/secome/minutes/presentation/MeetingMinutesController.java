package com.ssafy.secome.minutes.presentation;

import com.ssafy.secome.minutes.application.MeetingMinutesGenerationService;
import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings/{meetingId}/minutes")
@RequiredArgsConstructor
public class MeetingMinutesController {

    private final MeetingMinutesService meetingMinutesService;
    private final MeetingMinutesGenerationService meetingMinutesGenerationService;

    @GetMapping
    public ResponseEntity<MeetingMinutesResult> get(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(meetingMinutesService.getMinutes(meetingId, requesterId));
    }

    // 세션별로 이미 저장된 STT를 서버가 내부에서 모아 AI로 최종 회의록을 처음
    // 생성한다(승인 단계 없이 바로 저장). 요청 body 없음 — 호출자는 대화 로그를 모른다.
    @PostMapping
    public ResponseEntity<MeetingMinutesResult> generate(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        MeetingMinutesResult result = meetingMinutesGenerationService.generate(meetingId, requesterId);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PatchMapping
    public ResponseEntity<MeetingMinutesResult> update(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @Valid @RequestBody UpdateMeetingMinutesRequest request
    ) {
        return ResponseEntity.ok(meetingMinutesService.updateMinutes(request.toCommand(meetingId, requesterId)));
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        meetingMinutesService.deleteMinutes(meetingId, requesterId);
        return ResponseEntity.noContent().build();
    }

    // 상태 변경이라 PATCH + 동사 세그먼트 — 폴더 이동(/folders/{id}/move)과 같은 관례.
    // 복구된 회의록을 그대로 돌려줘 프론트가 재조회 없이 그린다.
    @PatchMapping("/restore")
    public ResponseEntity<MeetingMinutesResult> restore(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(meetingMinutesService.restoreMinutes(meetingId, requesterId));
    }
}

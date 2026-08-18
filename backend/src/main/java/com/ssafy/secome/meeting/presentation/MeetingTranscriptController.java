package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.MeetingTranscriptService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings/{meetingId}/transcript")
@RequiredArgsConstructor
public class MeetingTranscriptController {

    /** 명세 기본값. 상한은 {@link MeetingTranscriptService#MAX_PAGE_SIZE} 가 자른다. */
    private static final String DEFAULT_SIZE = "100";

    private final MeetingTranscriptService meetingTranscriptService;

    /**
     * 커서 페이지네이션. 번호 페이지를 쓰지 않는 이유는 변환 재시도가 발화를 다시 넣어 페이지가
     * 밀리기 때문이다.
     */
    @GetMapping
    public ResponseEntity<MeetingTranscriptResponse> transcript(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long meetingId,
            @RequestParam(required = false) Long agendaItemId,
            @RequestParam(required = false) Long cursor,
            @RequestParam(defaultValue = DEFAULT_SIZE) int size
    ) {
        return ResponseEntity.ok(MeetingTranscriptResponse.from(
                meetingTranscriptService.read(meetingId, requesterId, agendaItemId, cursor, size)));
    }
}

package com.ssafy.secome.meeting.presentation;

import com.ssafy.secome.meeting.application.ReferenceDocumentResult;
import com.ssafy.secome.meeting.application.ReferenceDocumentService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/meetings/{meetingId}/documents")
@RequiredArgsConstructor
public class ReferenceDocumentController {

    private final ReferenceDocumentService referenceDocumentService;

    @PutMapping
    public ResponseEntity<List<ReferenceDocumentResult>> replace(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId,
            @Valid @RequestBody SetReferenceDocumentsRequest request
    ) {
        return ResponseEntity.ok(referenceDocumentService.replace(meetingId, memberId, request.documentIds()));
    }

    @GetMapping
    public ResponseEntity<List<ReferenceDocumentResult>> get(
            @AuthenticationPrincipal Long memberId,
            @PathVariable Long meetingId
    ) {
        return ResponseEntity.ok(referenceDocumentService.getDocuments(meetingId, memberId));
    }
}

package com.ssafy.secome.meeting.presentation;

import jakarta.validation.constraints.NotNull;
import java.util.Set;
import java.util.UUID;

public record SetReferenceDocumentsRequest(
        @NotNull Set<@NotNull UUID> documentIds
) {
}

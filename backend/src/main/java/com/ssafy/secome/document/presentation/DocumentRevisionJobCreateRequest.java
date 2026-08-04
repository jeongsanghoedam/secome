package com.ssafy.secome.document.presentation;

import com.ssafy.secome.document.application.DocumentRevisionJobCreateCommand;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.UUID;

public record DocumentRevisionJobCreateRequest(
        @NotEmpty(message = "갱신할 문서를 하나 이상 선택해야 합니다.")
        List<UUID> documentIds
) {

    public DocumentRevisionJobCreateCommand toCommand() {
        return new DocumentRevisionJobCreateCommand(documentIds);
    }
}

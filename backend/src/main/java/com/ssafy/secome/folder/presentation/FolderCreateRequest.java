package com.ssafy.secome.folder.presentation;

import com.ssafy.secome.folder.application.FolderCreateCommand;
import com.ssafy.secome.folder.domain.FolderName;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record FolderCreateRequest(
        @NotBlank(message = "폴더 이름은 필수 입력값입니다.")
        @Size(max = FolderName.MAX_LENGTH, message = "폴더 이름은 255자를 넘을 수 없습니다.")
        @Pattern(regexp = FolderName.REGEX, message = FolderName.MESSAGE)
        String name,

        UUID parentId
) {

    public FolderCreateCommand toCommand() {
        return new FolderCreateCommand(name, parentId);
    }
}

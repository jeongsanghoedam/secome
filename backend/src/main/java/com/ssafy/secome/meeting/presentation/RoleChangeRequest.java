package com.ssafy.secome.meeting.presentation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record RoleChangeRequest(@NotBlank @Pattern(regexp = "HOST") String role) {
}

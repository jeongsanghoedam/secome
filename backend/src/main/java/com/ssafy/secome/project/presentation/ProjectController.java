package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.ProjectCreationService;
import com.ssafy.secome.project.domain.Project;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectCreationService projectCreationService;

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody CreateProjectRequest request
    ) {
        Project project = projectCreationService.createProject(request.toCommand(memberId));
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectResponse.from(project));
    }
}

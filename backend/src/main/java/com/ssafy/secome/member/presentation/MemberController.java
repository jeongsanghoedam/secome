package com.ssafy.secome.member.presentation;

import com.ssafy.secome.member.application.MemberQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Member", description = "멤버 정보 API")
@RestController
@RequestMapping("/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberQueryService memberQueryService;

    @Operation(
            summary = "멤버 정보 조회",
            description = "memberId 로 멤버의 공개 정보를 조회합니다. 비밀번호 등 민감 정보는 응답에 포함하지 않습니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "멤버 정보 조회 성공",
                    content = @Content(schema = @Schema(implementation = MemberResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "AUTH_001: Access Token이 유효하지 않거나 만료됨"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "COMMON_004: 해당 memberId의 멤버를 찾을 수 없음"
            )
    })
    @GetMapping("/{memberId}")
    public ResponseEntity<MemberResponse> getMemberInfo(
            @Parameter(description = "멤버 ID", required = true)
            @PathVariable("memberId") Long memberId
    ) {
        return ResponseEntity.ok(MemberResponse.from(memberQueryService.getMember(memberId)));
    }
}

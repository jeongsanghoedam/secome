package com.ssafy.secome.member.presentation;

import com.ssafy.secome.member.application.MemberQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
    @GetMapping("/{memberId:\\d+}")
    public ResponseEntity<MemberResponse> getMemberInfo(
            @Parameter(description = "멤버 ID", required = true)
            @PathVariable("memberId") Long memberId
    ) {
        return ResponseEntity.ok(MemberResponse.from(memberQueryService.getMember(memberId)));
    }

    @Operation(
            summary = "이메일로 멤버 검색",
            description = "입력한 문자열이 이메일에 포함된 멤버를 최대 10명까지 조회합니다. 프로젝트원 초대 자동완성에 사용합니다."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "멤버 검색 성공 (일치하는 멤버가 없으면 빈 배열)",
                    content = @Content(schema = @Schema(implementation = MemberSearchResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "AUTH_001: Access Token이 유효하지 않거나 만료됨"
            )
    })
    // 숫자만으로 된 경로는 위의 memberId 조회와 구분할 수 없어서, 숫자가 아닌 문자를 하나 이상 포함해야 검색으로 라우팅된다
    @GetMapping("/{email:.*\\D.*}")
    public ResponseEntity<List<MemberSearchResponse>> searchMembersByEmail(
            @Parameter(description = "검색할 이메일 (부분 일치)", required = true)
            @PathVariable("email") String email,
            @Parameter(description = "최대 조회 수 (기본 10, 최대 50)")
            @RequestParam(name = "limit", defaultValue = "10") int limit
    ) {
        List<MemberSearchResponse> members = memberQueryService.searchByEmail(email, limit).stream()
                .map(MemberSearchResponse::from)
                .toList();
        return ResponseEntity.ok(members);
    }
}

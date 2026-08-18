package com.ssafy.secome.member.presentation;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.member.application.MemberResult;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * /members/{memberId} 와 /members/{email} 은 같은 자리의 경로라서 정규식으로 라우팅을 나눈다.
 * 숫자만 → memberId 단건 조회, 숫자가 아닌 문자 포함 → 이메일 검색.
 */
@WebMvcTest(MemberController.class)
@AutoConfigureMockMvc(addFilters = false)
class MemberControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MemberQueryService memberQueryService;

    private MemberResult member(Long id, String email) {
        return new MemberResult(id, email, "이름", null, Instant.parse("2026-07-16T07:45:00Z"));
    }

    @Test
    @DisplayName("숫자만으로 된 경로는 memberId 단건 조회로 라우팅된다")
    void 숫자_경로는_단건_조회다() throws Exception {
        when(memberQueryService.getMember(15L)).thenReturn(member(15L, "user@ssafy.com"));

        mockMvc.perform(get("/members/15"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(15));
    }

    @Test
    @DisplayName("숫자가 아닌 문자가 포함된 경로는 이메일 검색으로 라우팅되고 배열을 준다 (limit 기본값 10)")
    void 문자_포함_경로는_이메일_검색이다() throws Exception {
        when(memberQueryService.searchByEmail("tns3146", 10))
                .thenReturn(List.of(member(1L, "tnscjf3146@naver.com")));

        mockMvc.perform(get("/members/tns3146"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].memberId").value(1))
                .andExpect(jsonPath("$[0].email").value("tnscjf3146@naver.com"));
    }

    @Test
    @DisplayName("limit 쿼리 파라미터가 검색 조회 수로 전달된다")
    void limit_파라미터가_전달된다() throws Exception {
        when(memberQueryService.searchByEmail("tns", 5))
                .thenReturn(List.of(member(1L, "tnscjf3146@naver.com")));

        mockMvc.perform(get("/members/tns").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].memberId").value(1));
    }

    @Test
    @DisplayName("@ 가 포함된 이메일 전체로 검색해도 동작하고, 없으면 빈 배열을 준다")
    void 이메일_전체로도_검색된다() throws Exception {
        when(memberQueryService.searchByEmail("none@ssafy.com", 10)).thenReturn(List.of());

        mockMvc.perform(get("/members/none@ssafy.com"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }
}

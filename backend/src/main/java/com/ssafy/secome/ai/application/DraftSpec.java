package com.ssafy.secome.ai.application;

import java.util.List;

/**
 * 만들 서류 한 건의 주문서. 어떤 프로젝트인지는 {@link ProjectBrief} 가 따로 설명한다.
 *
 * @param title          만들 서류 이름. 추천에서 고른 것이거나 사용자가 직접 적은 것
 * @param description    이 서류에 무엇을 담을지. 없어도 된다
 * @param siblingTitles  이번에 함께 만드는 다른 서류 제목. 내용이 겹치지 않게 하는 데 쓴다.
 *                       자기 자신이 들어 있어도 무방하다 — AI 가 걸러낸다
 */
public record DraftSpec(String title, String description, List<String> siblingTitles) {

    // 한 건만 만들 때는 함께 만드는 서류가 없다. 부르는 쪽마다 null 을 살피지 않도록 여기서 막는다.
    public DraftSpec {
        siblingTitles = siblingTitles == null ? List.of() : List.copyOf(siblingTitles);
    }
}

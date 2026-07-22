package com.ssafy.secome.meeting.application;

import java.util.Collection;
import java.util.Map;

/**
 * meeting 이 member 에서 읽는 것을 담는 경계 계약. 구현체는 member 도메인에서 @Component 로 제공한다.
 * 반환은 원시값으로 좁혀 meeting 이 Member 엔티티에 묶이지 않게 한다. 필드가 더 필요하면 좁은 메서드를 하나씩 추가한다.
 */
public interface MemberReader {

    Map<Long, String> namesOf(Collection<Long> memberIds);
}

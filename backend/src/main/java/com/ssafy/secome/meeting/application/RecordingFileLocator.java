package com.ssafy.secome.meeting.application;

import java.net.URI;

/**
 * 녹음 파일을 밖에서 내려받을 수 있는 주소를 만든다.
 *
 * <p>저장소 자격증명은 우리만 갖는다. {@code ai} 서버에는 주지 않기로 했으므로, 대신 "이 파일을,
 * 잠깐만, 읽기만" 이라는 허가를 주소 안에 서명해 넣어 건넨다.
 *
 * <p>돌려주는 주소는 <b>얼마 뒤 만료된다.</b> 저장해 두고 재사용하면 안 되고, 쓰기 직전에
 * 발급해야 한다. 만료된 주소는 403 이지 404 가 아니라서, 저장해 두면 원인을 찾기 어려운 실패가
 * 된다.
 *
 * <p>발급 자체는 계산이라 저장소에 닿지 않는다. <b>주소가 나왔다는 것이 파일이 있다는 뜻은
 * 아니다</b> — 파일이 없는지는 받는 쪽이 내려받을 때 드러난다.
 */
public interface RecordingFileLocator {

    URI temporaryUrl(String objectKey);
}

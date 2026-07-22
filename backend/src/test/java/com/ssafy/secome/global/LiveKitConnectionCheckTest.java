package com.ssafy.secome.global;

import static org.assertj.core.api.Assertions.assertThat;

import io.livekit.server.RoomServiceClient;
import java.util.List;
import livekit.LivekitModels;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import retrofit2.Call;
import retrofit2.Response;

// local 프로파일을 명시해서 application-local.yml(.env로 채운 실제 LiveKit 자격증명)을 쓴다.
// 기본 테스트 프로파일(src/test/resources/application.yml)은 더미 값이라 실제 연결 확인이 안 된다.
// classes = LiveKitConfig.class 로 좁혀서 BackendApplication 전체(JPA/Security/OAuth2 자동설정)를
// 띄우지 않는다 — DB 없이 LiveKit 연결 값 3개만 확인하면 되는 테스트라 그럴 필요가 없다.
@Tag("manual")
@ActiveProfiles("local")
@SpringBootTest(classes = LiveKitConfig.class)
class LiveKitConnectionCheckTest {

    @Autowired
    private RoomServiceClient roomServiceClient;

    @Test
    void listRoomsSucceeds() throws Exception {
        Call<List<LivekitModels.Room>> call = roomServiceClient.listRooms();
        Response<List<LivekitModels.Room>> response = call.execute();

        System.out.println("성공 여부: " + response.isSuccessful());
        System.out.println("상태 코드: " + response.code());
        System.out.println("응답: " + response.body());
        if (response.errorBody() != null) {
            System.out.println("에러 바디: " + response.errorBody().string());
        }

        assertThat(response.isSuccessful()).isTrue();
    }
}

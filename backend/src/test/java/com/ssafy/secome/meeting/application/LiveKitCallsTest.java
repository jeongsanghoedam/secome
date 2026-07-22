package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import retrofit2.Call;
import retrofit2.Response;

class LiveKitCallsTest {

    @Test
    void IOException을_LiveKitCommunicationException으로_변환한다() throws IOException {
        Call<String> call = mock(Call.class);
        IOException cause = new IOException("connection failed");
        when(call.execute()).thenThrow(cause);

        assertThatThrownBy(() -> LiveKitCalls.execute(call))
                .isInstanceOf(LiveKitCommunicationException.class)
                .hasCause(cause);
    }

    @Test
    void 응답을_그대로_반환한다() throws IOException {
        Call<String> call = mock(Call.class);
        Response<String> response = Response.success("ok");
        when(call.execute()).thenReturn(response);

        assertThat(LiveKitCalls.execute(call)).isSameAs(response);
    }
}

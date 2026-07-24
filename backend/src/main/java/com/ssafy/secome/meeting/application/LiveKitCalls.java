package com.ssafy.secome.meeting.application;

import java.io.IOException;
import retrofit2.Call;
import retrofit2.Response;

final class LiveKitCalls {

    private LiveKitCalls() {
    }

    static <T> Response<T> execute(Call<T> call) {
        try {
            return call.execute();
        } catch (IOException e) {
            throw new LiveKitCommunicationException(e);
        }
    }
}

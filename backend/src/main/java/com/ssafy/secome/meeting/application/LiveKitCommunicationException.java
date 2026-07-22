package com.ssafy.secome.meeting.application;

public class LiveKitCommunicationException extends RuntimeException {

    public LiveKitCommunicationException(String message) {
        super(message);
    }

    public LiveKitCommunicationException(Throwable cause) {
        super(cause);
    }
}

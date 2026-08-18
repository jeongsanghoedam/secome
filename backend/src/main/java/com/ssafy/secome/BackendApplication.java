package com.ssafy.secome;

import com.ssafy.secome.meeting.application.MeetingProperties;
import com.ssafy.secome.meeting.infrastructure.RecordingStorageProperties;
import com.ssafy.secome.support.storage.FileStorageProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({
        MeetingProperties.class,
        RecordingStorageProperties.class,
        FileStorageProperties.class
})
public class BackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }

}

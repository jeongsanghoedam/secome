package com.ssafy.secome.global;

import java.security.Security;
import nl.martijndwars.webpush.PushService;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(WebPushProperties.class)
public class WebPushConfig {

    @Bean
    public PushService pushService(WebPushProperties properties) throws Exception {
        // web-push 라이브러리가 EC 키 파싱에 BouncyCastle("BC") 프로바이더를 요구한다.
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
        WebPushProperties.Vapid vapid = properties.vapid();
        return new PushService(vapid.publicKey(), vapid.privateKey(), vapid.subject());
    }
}

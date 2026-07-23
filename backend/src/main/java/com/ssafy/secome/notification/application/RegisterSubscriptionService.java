package com.ssafy.secome.notification.application;

import com.ssafy.secome.notification.domain.PushSubscription;
import com.ssafy.secome.notification.domain.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RegisterSubscriptionService {

    private final PushSubscriptionRepository repository;

    /** 같은 endpoint 로 다시 구독하면(재구독) 회원 연결만 갱신하고 중복 저장하지 않는다. */
    @Transactional
    public void register(SubscriptionCommand command) {
        repository.findByEndpoint(command.endpoint())
                .ifPresentOrElse(
                        existing -> { /* 이미 등록된 endpoint. 저장할 것 없음. */ },
                        () -> repository.save(PushSubscription.register(
                                command.memberId(), command.endpoint(), command.p256dh(), command.auth()))
                );
    }

    @Transactional
    public void unregister(String endpoint) {
        repository.deleteByEndpoint(endpoint);
    }
}

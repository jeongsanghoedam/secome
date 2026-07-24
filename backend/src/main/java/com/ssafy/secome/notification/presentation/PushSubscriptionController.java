package com.ssafy.secome.notification.presentation;

import com.ssafy.secome.global.WebPushProperties;
import com.ssafy.secome.notification.application.RegisterSubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class PushSubscriptionController {

    private final RegisterSubscriptionService registerSubscriptionService;
    private final WebPushProperties webPushProperties;

    /** 프론트가 pushManager.subscribe({applicationServerKey}) 에 쓸 공개키. */
    @GetMapping("/vapid-public-key")
    public ResponseEntity<VapidPublicKeyResponse> vapidPublicKey() {
        return ResponseEntity.ok(new VapidPublicKeyResponse(webPushProperties.vapid().publicKey()));
    }

    @PostMapping("/subscriptions")
    public ResponseEntity<Void> subscribe(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody SubscribeRequest request
    ) {
        registerSubscriptionService.register(request.toCommand(memberId));
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/subscriptions")
    public ResponseEntity<Void> unsubscribe(@RequestBody UnsubscribeRequest request) {
        registerSubscriptionService.unregister(request.endpoint());
        return ResponseEntity.noContent().build();
    }
}

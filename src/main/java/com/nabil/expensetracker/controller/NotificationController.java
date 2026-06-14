package com.nabil.expensetracker.controller;

import com.nabil.expensetracker.model.User;
import com.nabil.expensetracker.service.AuthService;
import com.nabil.expensetracker.service.SseNotificationService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final SseNotificationService notificationService;
    private final AuthService authService;

    public NotificationController(SseNotificationService notificationService, AuthService authService) {
        this.notificationService = notificationService;
        this.authService = authService;
    }

    @GetMapping(value = "/subscribe", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter subscribe() {
        User currentUser = authService.getCurrentUser();
        return notificationService.createEmitter(currentUser.getId());
    }
}

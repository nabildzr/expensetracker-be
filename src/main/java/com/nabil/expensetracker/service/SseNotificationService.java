package com.nabil.expensetracker.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
public class SseNotificationService {

    private final Map<UUID, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter createEmitter(UUID userId) {
        // Emitter timeout: 1 hour (3600000ms)
        SseEmitter emitter = new SseEmitter(3600000L);
        emitters.put(userId, emitter);

        emitter.onCompletion(() -> emitters.remove(userId));
        emitter.onTimeout(() -> emitters.remove(userId));
        emitter.onError((e) -> emitters.remove(userId));

        // Send initialization message
        try {
            emitter.send(SseEmitter.event().name("INIT").data("Connected successfully"));
        } catch (IOException e) {
            emitters.remove(userId);
        }

        return emitter;
    }

    @EventListener
    public void handleBudgetExceededEvent(BudgetExceededEvent event) {
        SseEmitter emitter = emitters.get(event.getUserId());
        if (emitter != null) {
            try {
                Map<String, Object> data = Map.of(
                        "categoryName", event.getCategoryName(),
                        "budgetAmount", event.getBudgetAmount(),
                        "currentSpent", event.getCurrentSpent(),
                        "message", "Budget exceeded for category " + event.getCategoryName() + "!"
                );
                emitter.send(SseEmitter.event()
                        .name("BUDGET_EXCEEDED")
                        .data(data));
                log.info("Sent budget exceeded notification to user: {}", event.getUserId());
            } catch (IOException e) {
                emitters.remove(event.getUserId());
                log.warn("Failed to send notification, removed emitter for user: {}", event.getUserId());
            }
        }
    }
}

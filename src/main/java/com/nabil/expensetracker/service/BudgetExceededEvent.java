package com.nabil.expensetracker.service;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
public class BudgetExceededEvent extends ApplicationEvent {

    private final UUID userId;
    private final String categoryName;
    private final BigDecimal budgetAmount;
    private final BigDecimal currentSpent;

    public BudgetExceededEvent(Object source, UUID userId, String categoryName, BigDecimal budgetAmount, BigDecimal currentSpent) {
        super(source);
        this.userId = userId;
        this.categoryName = categoryName;
        this.budgetAmount = budgetAmount;
        this.currentSpent = currentSpent;
    }
}

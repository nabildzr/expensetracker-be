package com.nabil.expensetracker.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MonthlyTrendItem {
    private String monthName; // e.g., "Jan", "Feb"
    private int monthValue; // 1-12
    private int year;
    private BigDecimal income;
    private BigDecimal expense;
}

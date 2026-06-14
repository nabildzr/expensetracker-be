package com.nabil.expensetracker.service;

import com.nabil.expensetracker.dto.CategorySpending;
import com.nabil.expensetracker.dto.DashboardSummary;
import com.nabil.expensetracker.dto.MonthlyTrendItem;
import com.nabil.expensetracker.dto.TransactionResponse;
import com.nabil.expensetracker.model.CategoryType;
import com.nabil.expensetracker.model.Transaction;
import com.nabil.expensetracker.model.User;
import com.nabil.expensetracker.repository.TransactionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    private final TransactionRepository transactionRepository;
    private final AuthService authService;
    private final TransactionService transactionService;

    public DashboardService(
            TransactionRepository transactionRepository,
            AuthService authService,
            TransactionService transactionService) {
        this.transactionRepository = transactionRepository;
        this.authService = authService;
        this.transactionService = transactionService;
    }

    public DashboardSummary getSummary(Integer month, Integer year) {
        User currentUser = authService.getCurrentUser();
        LocalDate now = LocalDate.now();
        int m = (month != null) ? month : now.getMonthValue();
        int y = (year != null) ? year : now.getYear();

        LocalDate startDate = LocalDate.of(y, m, 1);
        LocalDate endDate = startDate.plusMonths(1).minusDays(1);

        BigDecimal totalIncome = transactionRepository.getTotalAmountByTypeAndDateRange(
                currentUser.getId(), CategoryType.INCOME, startDate, endDate
        );
        if (totalIncome == null) totalIncome = BigDecimal.ZERO;

        BigDecimal totalExpense = transactionRepository.getTotalAmountByTypeAndDateRange(
                currentUser.getId(), CategoryType.EXPENSE, startDate, endDate
        );
        if (totalExpense == null) totalExpense = BigDecimal.ZERO;

        BigDecimal balance = totalIncome.subtract(totalExpense);

        // Fetch recent 5 transactions
        List<Transaction> recent = transactionRepository.searchTransactionsList(
                currentUser.getId(), null, null, null, null
        ).stream()
                .sorted((t1, t2) -> t2.getTransactionDate().compareTo(t1.getTransactionDate()))
                .limit(5)
                .collect(Collectors.toList());

        List<TransactionResponse> recentResponses = recent.stream()
                .map(transactionService::mapToResponse)
                .collect(Collectors.toList());

        // Spending by category
        List<Object[]> rawSpendings = transactionRepository.getSpendingByCategoryAndDateRange(
                currentUser.getId(), CategoryType.EXPENSE, startDate, endDate
        );

        List<CategorySpending> categorySpendings = new ArrayList<>();
        BigDecimal totalSpent = totalExpense.equals(BigDecimal.ZERO) ? BigDecimal.ONE : totalExpense;

        for (Object[] raw : rawSpendings) {
            String name = (String) raw[0];
            BigDecimal amount = (BigDecimal) raw[1];
            double percentage = amount.multiply(BigDecimal.valueOf(100))
                    .divide(totalSpent, 2, RoundingMode.HALF_UP)
                    .doubleValue();

            // Find match color/icon from recent transactions or fallback defaults
            String color = "#FF5722";
            String icon = "HelpCircle";
            
            // Try to find matching transaction to get exact color and icon
            for (Transaction t : recent) {
                if (t.getCategory().getName().equals(name)) {
                    color = t.getCategory().getColor();
                    icon = t.getCategory().getIcon();
                    break;
                }
            }

            categorySpendings.add(CategorySpending.builder()
                    .categoryName(name)
                    .categoryColor(color)
                    .categoryIcon(icon)
                    .amount(amount)
                    .percentage(percentage)
                    .build());
        }

        return DashboardSummary.builder()
                .totalIncome(totalIncome)
                .totalExpense(totalExpense)
                .balance(balance)
                .recentTransactions(recentResponses)
                .categorySpendings(categorySpendings)
                .build();
    }

    public List<MonthlyTrendItem> getMonthlyTrend(int limitMonths) {
        User currentUser = authService.getCurrentUser();
        LocalDate now = LocalDate.now();
        List<MonthlyTrendItem> trend = new ArrayList<>();

        for (int i = limitMonths - 1; i >= 0; i--) {
            LocalDate targetDate = now.minusMonths(i);
            int m = targetDate.getMonthValue();
            int y = targetDate.getYear();

            LocalDate start = LocalDate.of(y, m, 1);
            LocalDate end = start.plusMonths(1).minusDays(1);

            BigDecimal income = transactionRepository.getTotalAmountByTypeAndDateRange(
                    currentUser.getId(), CategoryType.INCOME, start, end
            );
            if (income == null) income = BigDecimal.ZERO;

            BigDecimal expense = transactionRepository.getTotalAmountByTypeAndDateRange(
                    currentUser.getId(), CategoryType.EXPENSE, start, end
            );
            if (expense == null) expense = BigDecimal.ZERO;

            trend.add(MonthlyTrendItem.builder()
                    .monthName(targetDate.getMonth().name().substring(0, 3))
                    .monthValue(m)
                    .year(y)
                    .income(income)
                    .expense(expense)
                    .build());
        }

        return trend;
    }
}

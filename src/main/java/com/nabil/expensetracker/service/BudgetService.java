package com.nabil.expensetracker.service;

import com.nabil.expensetracker.dto.BudgetRequest;
import com.nabil.expensetracker.dto.BudgetResponse;
import com.nabil.expensetracker.model.Budget;
import com.nabil.expensetracker.model.Category;
import com.nabil.expensetracker.model.CategoryType;
import com.nabil.expensetracker.model.User;
import com.nabil.expensetracker.repository.BudgetRepository;
import com.nabil.expensetracker.repository.CategoryRepository;
import com.nabil.expensetracker.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final AuthService authService;

    public BudgetService(
            BudgetRepository budgetRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            AuthService authService) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.authService = authService;
    }

    public List<BudgetResponse> getBudgets(Integer month, Integer year) {
        User currentUser = authService.getCurrentUser();
        List<Budget> budgets = budgetRepository.findAllByUserIdAndMonthAndYear(currentUser.getId(), month, year);

        return budgets.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public BudgetResponse createOrUpdateBudget(BudgetRequest request) {
        User currentUser = authService.getCurrentUser();

        Category category = categoryRepository.findByIdAndUserIdOrSystem(request.getCategoryId(), currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Category not found or unauthorized"));

        if (category.getType() != CategoryType.EXPENSE) {
            throw new IllegalArgumentException("Budgets can only be set for Expense categories");
        }

        Optional<Budget> existingBudget = budgetRepository.findByUserIdAndCategoryIdAndMonthAndYear(
                currentUser.getId(), request.getCategoryId(), request.getMonth(), request.getYear()
        );

        Budget budget;
        if (existingBudget.isPresent()) {
            budget = existingBudget.get();
            budget.setAmount(request.getAmount());
        } else {
            budget = Budget.builder()
                    .user(currentUser)
                    .category(category)
                    .amount(request.getAmount())
                    .month(request.getMonth())
                    .year(request.getYear())
                    .build();
        }

        Budget savedBudget = budgetRepository.save(budget);
        return mapToResponse(savedBudget);
    }

    @Transactional
    public void deleteBudget(UUID id) {
        User currentUser = authService.getCurrentUser();
        Budget budget = budgetRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Budget not found or unauthorized"));

        budgetRepository.delete(budget);
    }

    private BudgetResponse mapToResponse(Budget budget) {
        // Calculate spent amount for this category in the budget month/year
        LocalDate startDate = LocalDate.of(budget.getYear(), budget.getMonth(), 1);
        LocalDate endDate = startDate.plusMonths(1).minusDays(1);

        BigDecimal spentAmount = transactionRepository.getTotalAmountByTypeAndDateRange(
                budget.getUser().getId(),
                CategoryType.EXPENSE,
                startDate,
                endDate
        );
        
        if (spentAmount == null) {
            spentAmount = BigDecimal.ZERO;
        }

        // Check if limit is exceeded
        boolean exceeded = spentAmount.compareTo(budget.getAmount()) > 0;

        return BudgetResponse.builder()
                .id(budget.getId())
                .categoryId(budget.getCategory().getId())
                .categoryName(budget.getCategory().getName())
                .categoryColor(budget.getCategory().getColor())
                .categoryIcon(budget.getCategory().getIcon())
                .amount(budget.getAmount())
                .spentAmount(spentAmount)
                .month(budget.getMonth())
                .year(budget.getYear())
                .exceeded(exceeded)
                .build();
    }
}

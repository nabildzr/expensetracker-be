package com.nabil.expensetracker.service;

import com.nabil.expensetracker.dto.TransactionRequest;
import com.nabil.expensetracker.dto.TransactionResponse;
import com.nabil.expensetracker.model.*;
import com.nabil.expensetracker.repository.CategoryRepository;
import com.nabil.expensetracker.repository.TransactionRepository;
import com.nabil.expensetracker.repository.BudgetRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final CategoryRepository categoryRepository;
    private final BudgetRepository budgetRepository;
    private final AuthService authService;
    private final MinioService minioService;
    private final ApplicationEventPublisher eventPublisher;

    public TransactionService(
            TransactionRepository transactionRepository,
            CategoryRepository categoryRepository,
            BudgetRepository budgetRepository,
            AuthService authService,
            MinioService minioService,
            ApplicationEventPublisher eventPublisher) {
        this.transactionRepository = transactionRepository;
        this.categoryRepository = categoryRepository;
        this.budgetRepository = budgetRepository;
        this.authService = authService;
        this.minioService = minioService;
        this.eventPublisher = eventPublisher;
    }

    public Page<TransactionResponse> getTransactions(
            LocalDate startDate,
            LocalDate endDate,
            CategoryType type,
            UUID categoryId,
            Pageable pageable) {
        
        User currentUser = authService.getCurrentUser();
        Page<Transaction> transactions = transactionRepository.searchTransactions(
                currentUser.getId(), startDate, endDate, type, categoryId, pageable
        );

        return transactions.map(this::mapToResponse);
    }

    public List<TransactionResponse> getTransactionsList(
            LocalDate startDate,
            LocalDate endDate,
            CategoryType type,
            UUID categoryId) {
        
        User currentUser = authService.getCurrentUser();
        List<Transaction> transactions = transactionRepository.searchTransactionsList(
                currentUser.getId(), startDate, endDate, type, categoryId
        );

        return transactions.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    public TransactionResponse getTransactionById(UUID id) {
        User currentUser = authService.getCurrentUser();
        Transaction transaction = transactionRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found or unauthorized"));
        return mapToResponse(transaction);
    }

    @Transactional
    public TransactionResponse createTransaction(TransactionRequest request, MultipartFile receiptFile) {
        User currentUser = authService.getCurrentUser();

        Category category = categoryRepository.findByIdAndUserIdOrSystem(request.getCategoryId(), currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Category not found or unauthorized"));

        String receiptUrl = null;
        if (receiptFile != null && !receiptFile.isEmpty()) {
            receiptUrl = minioService.uploadFile(receiptFile);
        }

        Transaction transaction = Transaction.builder()
                .amount(request.getAmount())
                .category(category)
                .type(request.getType())
                .description(request.getDescription())
                .transactionDate(request.getTransactionDate())
                .receiptUrl(receiptUrl)
                .user(currentUser)
                .build();

        Transaction savedTransaction = transactionRepository.save(transaction);

        // Check budget if it's an expense transaction
        if (request.getType() == CategoryType.EXPENSE) {
            checkAndAlertBudget(currentUser.getId(), category, request.getTransactionDate());
        }

        return mapToResponse(savedTransaction);
    }

    @Transactional
    public TransactionResponse updateTransaction(UUID id, TransactionRequest request, MultipartFile receiptFile) {
        User currentUser = authService.getCurrentUser();

        Transaction transaction = transactionRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found or unauthorized"));

        Category category = categoryRepository.findByIdAndUserIdOrSystem(request.getCategoryId(), currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Category not found or unauthorized"));

        // Manage file receipt
        if (receiptFile != null && !receiptFile.isEmpty()) {
            // Delete old file if exists
            if (transaction.getReceiptUrl() != null) {
                minioService.deleteFile(transaction.getReceiptUrl());
            }
            String receiptUrl = minioService.uploadFile(receiptFile);
            transaction.setReceiptUrl(receiptUrl);
        }

        transaction.setAmount(request.getAmount());
        transaction.setCategory(category);
        transaction.setType(request.getType());
        transaction.setDescription(request.getDescription());
        transaction.setTransactionDate(request.getTransactionDate());

        Transaction updatedTransaction = transactionRepository.save(transaction);

        if (request.getType() == CategoryType.EXPENSE) {
            checkAndAlertBudget(currentUser.getId(), category, request.getTransactionDate());
        }

        return mapToResponse(updatedTransaction);
    }

    @Transactional
    public void deleteTransaction(UUID id) {
        User currentUser = authService.getCurrentUser();
        Transaction transaction = transactionRepository.findByIdAndUserId(id, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found or unauthorized"));

        // Delete receipt file from MinIO
        if (transaction.getReceiptUrl() != null) {
            minioService.deleteFile(transaction.getReceiptUrl());
        }

        transactionRepository.delete(transaction);
    }

    private void checkAndAlertBudget(UUID userId, Category category, LocalDate date) {
        int month = date.getMonthValue();
        int year = date.getYear();

        Optional<Budget> budgetOpt = budgetRepository.findByUserIdAndCategoryIdAndMonthAndYear(userId, category.getId(), month, year);

        if (budgetOpt.isPresent()) {
            Budget budget = budgetOpt.get();
            LocalDate start = LocalDate.of(year, month, 1);
            LocalDate end = start.plusMonths(1).minusDays(1);

            BigDecimal totalSpent = transactionRepository.getTotalAmountByTypeAndDateRange(userId, CategoryType.EXPENSE, start, end);
            if (totalSpent == null) totalSpent = BigDecimal.ZERO;

            if (totalSpent.compareTo(budget.getAmount()) > 0) {
                // Publish budget exceeded event
                BudgetExceededEvent event = new BudgetExceededEvent(
                        this,
                        userId,
                        category.getName(),
                        budget.getAmount(),
                        totalSpent
                );
                eventPublisher.publishEvent(event);
            }
        }
    }

    public TransactionResponse mapToResponse(Transaction transaction) {
        return TransactionResponse.builder()
                .id(transaction.getId())
                .amount(transaction.getAmount())
                .categoryId(transaction.getCategory().getId())
                .categoryName(transaction.getCategory().getName())
                .categoryColor(transaction.getCategory().getColor())
                .categoryIcon(transaction.getCategory().getIcon())
                .type(transaction.getType())
                .description(transaction.getDescription())
                .transactionDate(transaction.getTransactionDate())
                .receiptUrl(transaction.getReceiptUrl())
                .build();
    }
}

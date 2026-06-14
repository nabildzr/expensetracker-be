package com.nabil.expensetracker.service;

import com.nabil.expensetracker.dto.CategoryRequest;
import com.nabil.expensetracker.dto.CategoryResponse;
import com.nabil.expensetracker.model.Category;
import com.nabil.expensetracker.model.CategoryType;
import com.nabil.expensetracker.model.User;
import com.nabil.expensetracker.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final AuthService authService;

    public CategoryService(CategoryRepository categoryRepository, AuthService authService) {
        this.categoryRepository = categoryRepository;
        this.authService = authService;
    }

    public List<CategoryResponse> getMyCategories(CategoryType type) {
        User currentUser = authService.getCurrentUser();
        List<Category> categories;
        if (type != null) {
            categories = categoryRepository.findAllByUserIdOrSystemAndType(currentUser.getId(), type);
        } else {
            categories = categoryRepository.findAllByUserIdOrSystem(currentUser.getId());
        }

        return categories.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public CategoryResponse getCategoryById(UUID id) {
        User currentUser = authService.getCurrentUser();
        Category category = categoryRepository.findByIdAndUserIdOrSystem(id, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Category not found or unauthorized"));
        return mapToResponse(category);
    }

    @Transactional
    public CategoryResponse createCategory(CategoryRequest request) {
        User currentUser = authService.getCurrentUser();

        // Check if category name already exists for this user (or is system default)
        boolean exists = categoryRepository.existsByNameIgnoreCaseAndUserId(request.getName(), currentUser.getId()) ||
                         categoryRepository.existsByNameIgnoreCaseAndUserNull(request.getName());
        
        if (exists) {
            throw new IllegalArgumentException("Category name is already taken");
        }

        Category category = Category.builder()
                .name(request.getName())
                .type(request.getType())
                .color(request.getColor())
                .icon(request.getIcon())
                .user(currentUser)
                .build();

        Category savedCategory = categoryRepository.save(category);
        return mapToResponse(savedCategory);
    }

    @Transactional
    public CategoryResponse updateCategory(UUID id, CategoryRequest request) {
        User currentUser = authService.getCurrentUser();
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found"));

        if (category.getUser() == null || !category.getUser().getId().equals(currentUser.getId())) {
            throw new IllegalArgumentException("Cannot modify system categories or unauthorized");
        }

        category.setName(request.getName());
        category.setType(request.getType());
        category.setColor(request.getColor());
        category.setIcon(request.getIcon());

        Category updatedCategory = categoryRepository.save(category);
        return mapToResponse(updatedCategory);
    }

    @Transactional
    public void deleteCategory(UUID id) {
        User currentUser = authService.getCurrentUser();
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found"));

        if (category.getUser() == null || !category.getUser().getId().equals(currentUser.getId())) {
            throw new IllegalArgumentException("Cannot delete system categories or unauthorized");
        }

        categoryRepository.delete(category);
    }

    public CategoryResponse mapToResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .type(category.getType())
                .color(category.getColor())
                .icon(category.getIcon())
                .isSystem(category.getUser() == null)
                .build();
    }
}

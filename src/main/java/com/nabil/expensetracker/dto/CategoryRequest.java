package com.nabil.expensetracker.dto;

import com.nabil.expensetracker.model.CategoryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryRequest {

    @NotBlank(message = "Category name is required")
    @Size(max = 100, message = "Category name must be at most 100 characters")
    private String name;

    @NotNull(message = "Category type (INCOME/EXPENSE) is required")
    private CategoryType type;

    @NotBlank(message = "Color is required")
    @Size(max = 20, message = "Color must be at most 20 characters")
    private String color;

    @NotBlank(message = "Icon name is required")
    @Size(max = 50, message = "Icon name must be at most 50 characters")
    private String icon;
}

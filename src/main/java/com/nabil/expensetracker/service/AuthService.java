package com.nabil.expensetracker.service;

import com.nabil.expensetracker.dto.AuthResponse;
import com.nabil.expensetracker.dto.LoginRequest;
import com.nabil.expensetracker.dto.RegisterRequest;
import com.nabil.expensetracker.model.Category;
import com.nabil.expensetracker.model.CategoryType;
import com.nabil.expensetracker.model.User;
import com.nabil.expensetracker.repository.CategoryRepository;
import com.nabil.expensetracker.repository.UserRepository;
import com.nabil.expensetracker.security.CustomUserDetails;
import com.nabil.expensetracker.security.JwtUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuthenticationManager authenticationManager;

    public AuthService(
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            PasswordEncoder passwordEncoder,
            JwtUtils jwtUtils,
            AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.authenticationManager = authenticationManager;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username is already taken");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email is already registered");
        }

        User user = User.builder()
                .username(request.getUsername())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .build();

        User savedUser = userRepository.save(user);

        // Seed default categories for new user
        seedDefaultCategories(savedUser);

        String token = jwtUtils.generateToken(savedUser.getUsername());

        return AuthResponse.builder()
                .token(token)
                .id(savedUser.getId())
                .username(savedUser.getUsername())
                .email(savedUser.getEmail())
                .build();
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getUsernameOrEmail(),
                        request.getPassword()
                )
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        
        String token = jwtUtils.generateToken(userDetails.getUsername());

        return AuthResponse.builder()
                .token(token)
                .id(userDetails.getId())
                .username(userDetails.getUsername())
                .email(userDetails.getUsername()) // or retrieve full details
                .build();
    }

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || 
            authentication.getPrincipal().equals("anonymousUser")) {
            throw new IllegalStateException("User is not authenticated");
        }

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();
        return userRepository.findById(userDetails.getId())
                .orElseThrow(() -> new UsernameNotFoundException("User not found with ID: " + userDetails.getId()));
    }

    private void seedDefaultCategories(User user) {
        List<Category> defaultCategories = Arrays.asList(
                // Incomes
                Category.builder().name("Salary").type(CategoryType.INCOME).color("#4CAF50").icon("Wallet").user(user).build(),
                Category.builder().name("Freelance").type(CategoryType.INCOME).color("#8BC34A").icon("Laptop").user(user).build(),
                Category.builder().name("Investments").type(CategoryType.INCOME).color("#009688").icon("TrendingUp").user(user).build(),
                Category.builder().name("Gifts").type(CategoryType.INCOME).color("#00BCD4").icon("Gift").user(user).build(),
                
                // Expenses
                Category.builder().name("Food & Dining").type(CategoryType.EXPENSE).color("#F44336").icon("Utensils").user(user).build(),
                Category.builder().name("Transportation").type(CategoryType.EXPENSE).color("#FF9800").icon("Car").user(user).build(),
                Category.builder().name("Rent & Housing").type(CategoryType.EXPENSE).color("#795548").icon("Home").user(user).build(),
                Category.builder().name("Utilities").type(CategoryType.EXPENSE).color("#3F51B5").icon("Lightbulb").user(user).build(),
                Category.builder().name("Entertainment").type(CategoryType.EXPENSE).color("#E91E63").icon("Film").user(user).build(),
                Category.builder().name("Shopping").type(CategoryType.EXPENSE).color("#9C27B0").icon("ShoppingBag").user(user).build(),
                Category.builder().name("Healthcare").type(CategoryType.EXPENSE).color("#009688").icon("HeartPulse").user(user).build(),
                Category.builder().name("Education").type(CategoryType.EXPENSE).color("#607D8B").icon("GraduationCap").user(user).build()
        );

        categoryRepository.saveAll(defaultCategories);
    }
}

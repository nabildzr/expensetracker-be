package com.nabil.expensetracker.repository;

import com.nabil.expensetracker.model.Category;
import com.nabil.expensetracker.model.CategoryType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    @Query("SELECT c FROM Category c WHERE c.user IS NULL OR c.user.id = :userId")
    List<Category> findAllByUserIdOrSystem(@Param("userId") UUID userId);

    @Query("SELECT c FROM Category c WHERE (c.user IS NULL OR c.user.id = :userId) AND c.type = :type")
    List<Category> findAllByUserIdOrSystemAndType(@Param("userId") UUID userId, @Param("type") CategoryType type);

    @Query("SELECT c FROM Category c WHERE c.id = :id AND (c.user IS NULL OR c.user.id = :userId)")
    Optional<Category> findByIdAndUserIdOrSystem(@Param("id") UUID id, @Param("userId") UUID userId);

    boolean existsByNameIgnoreCaseAndUserNull(String name);
    boolean existsByNameIgnoreCaseAndUserId(String name, UUID userId);
}

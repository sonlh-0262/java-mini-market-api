package com.minimarket.repository;

import com.minimarket.entity.Food;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FoodRepository extends JpaRepository<Food, Long> {

    List<Food> findByExpDateBefore(LocalDate date);
}

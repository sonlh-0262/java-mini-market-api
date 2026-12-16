package com.minimarket.repository;

import com.minimarket.entity.Product;
import java.util.List;
import java.util.Optional;

public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findByCode(String code);

    Product save(Product product);
}

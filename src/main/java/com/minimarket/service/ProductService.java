package com.minimarket.service;

import com.minimarket.entity.Product;
import com.minimarket.repository.ProductRepository;
import java.util.List;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;

@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Product getByCode(String code) {
        return productRepository.findByCode(code)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy sản phẩm " + code));
    }
}

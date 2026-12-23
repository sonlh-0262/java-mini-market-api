package com.minimarket.web;

import com.minimarket.dto.ProductResponse;
import com.minimarket.service.ProductService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final ProductService productService;

    public CategoryController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/{id}/products")
    public List<ProductResponse> products(@PathVariable Long id) {
        return productService.findByCategory(id);
    }
}

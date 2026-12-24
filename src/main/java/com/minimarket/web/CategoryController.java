package com.minimarket.web;

import com.minimarket.dto.ProductResponse;
import com.minimarket.service.ProductService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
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
    public PagedModel<ProductResponse> products(@PathVariable Long id,
                                                @PageableDefault(size = 20, sort = "code") Pageable pageable) {
        return new PagedModel<>(productService.findByCategory(id, pageable));
    }
}

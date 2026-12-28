package com.minimarket.web;

import com.minimarket.dto.ProductResponse;
import com.minimarket.service.ProductService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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
                                                @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                @RequestParam(defaultValue = "20")
                                                @Positive @Max(ProductService.MAX_PAGE_SIZE) int size,
                                                @SortDefault("code") Sort sort) {
        return new PagedModel<>(productService.findByCategory(id, PageRequest.of(page, size, sort)));
    }
}

package com.minimarket.web.admin;

import com.minimarket.dto.ProductFilter;
import com.minimarket.exception.InvalidFieldException;
import com.minimarket.service.ProductService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.IOException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/products")
public class AdminProductController {

    private static final int PAGE_SIZE = 10;

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String keyword,
                       @RequestParam(defaultValue = "0") @PositiveOrZero int page, Model model) {
        model.addAttribute("page", productService.search(new ProductFilter(null, keyword),
                PageRequest.of(page, PAGE_SIZE, Sort.by("code"))));
        model.addAttribute("keyword", keyword);
        return "admin/products/list";
    }

    @ExceptionHandler(InvalidFieldException.class)
    void badRequest(HttpServletResponse response) throws IOException {
        response.sendError(HttpStatus.BAD_REQUEST.value());
    }
}

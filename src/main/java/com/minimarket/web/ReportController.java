package com.minimarket.web;

import com.minimarket.dto.ProductResponse;
import com.minimarket.dto.VatReport;
import com.minimarket.service.ProductService;
import com.minimarket.service.ReportService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.SortDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/vat")
    public VatReport vat() {
        return reportService.vatReport();
    }

    @GetMapping("/low-stock")
    public PagedModel<ProductResponse> lowStock(@RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                @RequestParam(defaultValue = "20")
                                                @Positive @Max(ProductService.MAX_PAGE_SIZE) int size,
                                                @SortDefault("quantity") Sort sort) {
        return new PagedModel<>(reportService.lowStock(PageRequest.of(page, size, sort)));
    }
}

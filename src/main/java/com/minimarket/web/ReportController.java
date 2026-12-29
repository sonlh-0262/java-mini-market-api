package com.minimarket.web;

import com.minimarket.dto.ProductResponse;
import com.minimarket.dto.VatReport;
import com.minimarket.service.InventoryReportService;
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
    private final InventoryReportService inventoryReportService;

    public ReportController(ReportService reportService, InventoryReportService inventoryReportService) {
        this.reportService = reportService;
        this.inventoryReportService = inventoryReportService;
    }

    @GetMapping("/vat")
    public VatReport vat() {
        return reportService.vatReport();
    }

    @GetMapping("/low-stock")
    public PagedModel<ProductResponse> lowStock(@RequestParam(required = false) @PositiveOrZero Integer threshold,
                                                @RequestParam(defaultValue = "0") @PositiveOrZero int page,
                                                @RequestParam(defaultValue = "20")
                                                @Positive @Max(ProductService.MAX_PAGE_SIZE) int size,
                                                @SortDefault("quantity") Sort sort) {
        return new PagedModel<>(inventoryReportService.lowStock(threshold, PageRequest.of(page, size, sort)));
    }
}

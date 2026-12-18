package com.minimarket;

import com.minimarket.config.AppConfig;
import com.minimarket.config.DataLabConfig;
import com.minimarket.config.SupplierDirectory;
import com.minimarket.exception.BusinessException;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.fixtures.SampleDataSeeder;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryReport;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import com.minimarket.service.ReportService;
import com.minimarket.service.StockAlertBroadcaster;
import java.util.Arrays;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class MiniMarketApp {

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            SampleDataSeeder seeder = new SampleDataSeeder(ctx.getBean(ProductRepository.class),
                    ctx.getBean(CategoryRepository.class), ctx.getBean(SupplierRepository.class));
            seeder.seed();
            seeder.resetQuantities();
            ProductService productService = ctx.getBean(ProductService.class);
            productService.findAll().forEach(p -> System.out.printf("%-6s | %-20s | %3d%n",
                    p.getCode(), p.getName(), p.getQuantity()));

            Arrays.stream(ctx.getBeanDefinitionNames())
                    .filter(name -> !name.startsWith("org.springframework"))
                    .forEach(System.out::println);
            System.out.println(ctx.getBean(ProductService.class) == ctx.getBean(ProductService.class));

            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            inventoryService.exportStock("TP001", 10);
            inventoryService.exportStock("SS001", 15);
            try {
                inventoryService.exportStock("SS001", 100);
            } catch (BusinessException e) {
                System.out.println(ctx.getBean(ErrorMessageResolver.class).resolve(e));
            }

            InventoryReport r1 = ctx.getBean(InventoryReport.class);
            r1.addLine(productService.getByCode("TP001"));
            InventoryReport r2 = ctx.getBean(InventoryReport.class);
            System.out.println(r1 == r2);
            System.out.println(r2.getLines().size());

            ctx.getBean(StockAlertBroadcaster.class).broadcast(productService.getByCode("TP001"));

            ReportService reportService = ctx.getBean(ReportService.class);
            InventoryReport first = reportService.buildStockReport();
            InventoryReport second = reportService.buildStockReport();
            System.out.printf("Báo cáo 1: %d dòng, báo cáo 2: %d dòng, cùng object: %b%n",
                    first.getLines().size(), second.getLines().size(), first == second);

            SupplierDirectory directory = ctx.getBean("supplierDirectory", SupplierDirectory.class);
            System.out.println("Số nhà cung cấp: " + directory.getSuppliers().size());
            System.out.println("Email admin: " + directory.getContactEmails().getProperty("admin"));
        }
    }
}

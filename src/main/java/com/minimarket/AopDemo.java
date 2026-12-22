package com.minimarket;

import com.minimarket.aspect.AuditLog;
import com.minimarket.config.AppConfig;
import com.minimarket.config.DataLabConfig;
import com.minimarket.exception.BusinessException;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.fixtures.SampleDataSeeder;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.Map;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class AopDemo {

    public static void main(String[] args) {
        System.out.println("=== Bài 1 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            seed(ctx);
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            ProductService productService = ctx.getBean(ProductService.class);
            System.out.println(inventoryService.getClass().getName());
            inventoryService.importStock("TP001", 5);
            inventoryService.exportStock("DM001", 1);
            productService.findAll();
        }

        System.out.println("=== Bài 2 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            seed(ctx);
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            ProductService productService = ctx.getBean(ProductService.class);
            productService.findAll().forEach(p -> System.out.println(p.getCode()));
            inventoryService.exportStock("TP001", 10);
            try {
                inventoryService.exportStock("SS001", 100);
            } catch (BusinessException e) {
                System.out.println(ctx.getBean(ErrorMessageResolver.class).resolve(e));
            }
        }

        System.out.println("=== Bài 3 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            seed(ctx);
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            inventoryService.exportStock("TP001", 10);
            try {
                inventoryService.exportStock("SS001", 100);
            } catch (BusinessException e) {
                System.out.println(ctx.getBean(ErrorMessageResolver.class).resolve(e));
            }
            inventoryService.exportBatch(Map.of("TP001", 1, "SS001", 2));
        }

        System.out.println("=== Bài 4 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            seed(ctx);
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            ProductService productService = ctx.getBean(ProductService.class);
            inventoryService.importStock("TP001", 5);
            try {
                inventoryService.exportStock("SS001", 100);
            } catch (BusinessException e) {
                System.out.println(ctx.getBean(ErrorMessageResolver.class).resolve(e));
            }
            inventoryService.exportStock("DM001", 1);
            productService.findAll();
            ctx.getBean(AuditLog.class).findAll().forEach(System.out::println);
        }

        System.out.println("=== Bài 5 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            seed(ctx);
            ctx.getBean(InventoryService.class).exportStock("TP001", 10);
        }
    }

    private static void seed(ApplicationContext ctx) {
        SampleDataSeeder seeder = new SampleDataSeeder(ctx.getBean(ProductRepository.class),
                ctx.getBean(CategoryRepository.class), ctx.getBean(SupplierRepository.class));
        seeder.seed();
        seeder.resetQuantities();
    }
}

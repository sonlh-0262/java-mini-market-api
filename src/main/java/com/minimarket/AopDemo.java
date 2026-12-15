package com.minimarket;

import com.minimarket.config.AppConfig;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.Map;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class AopDemo {

    public static void main(String[] args) {
        System.out.println("=== Bài 1 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            ProductService productService = ctx.getBean(ProductService.class);
            System.out.println(inventoryService.getClass().getName());
            inventoryService.importStock("TP001", 5);
            inventoryService.exportStock("DM001", 1);
            productService.findAll();
        }

        System.out.println("=== Bài 2 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            ProductService productService = ctx.getBean(ProductService.class);
            productService.findAll().forEach(p -> System.out.println(p.getCode()));
            inventoryService.exportStock("TP001", 10);
            try {
                inventoryService.exportStock("SS001", 100);
            } catch (IllegalStateException e) {
                System.out.println(e.getMessage());
            }
        }

        System.out.println("=== Bài 3 ===");
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
            InventoryService inventoryService = ctx.getBean(InventoryService.class);
            inventoryService.exportStock("TP001", 10);
            try {
                inventoryService.exportStock("SS001", 100);
            } catch (IllegalStateException e) {
                System.out.println(e.getMessage());
            }
            inventoryService.exportBatch(Map.of("TP001", 1, "SS001", 2));
        }
    }
}

package com.minimarket;

import com.minimarket.config.AppConfig;
import com.minimarket.service.InventoryReport;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.Arrays;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class MiniMarketApp {

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class)) {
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
            } catch (IllegalStateException e) {
                System.out.println(e);
            }

            InventoryReport r1 = ctx.getBean(InventoryReport.class);
            r1.addLine(productService.getByCode("TP001"));
            InventoryReport r2 = ctx.getBean(InventoryReport.class);
            System.out.println(r1 == r2);
            System.out.println(r2.getLines().size());
        }
    }
}

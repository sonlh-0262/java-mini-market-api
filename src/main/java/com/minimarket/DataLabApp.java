package com.minimarket;

import com.minimarket.config.AppConfig;
import com.minimarket.config.DataLabConfig;
import com.minimarket.fixtures.SampleDataSeeder;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryService;
import javax.sql.DataSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

public class DataLabApp {

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            ProductRepository productRepository = ctx.getBean(ProductRepository.class);
            SampleDataSeeder seeder = new SampleDataSeeder(productRepository, ctx.getBean(CategoryRepository.class),
                    ctx.getBean(SupplierRepository.class));
            seeder.seed();
            seeder.resetQuantities();
            System.out.println("Đã nạp " + productRepository.count() + " sản phẩm");
            ctx.getBean(InventoryService.class).stockReport().forEach(System.out::println);

            new JdbcTemplate(ctx.getBean(DataSource.class))
                    .query("select type, count(*) from products group by type order by type",
                            (rs, rowNum) -> rs.getString(1) + "=" + rs.getLong(2))
                    .forEach(System.out::println);
        }
    }
}

package com.minimarket;

import com.minimarket.config.DataLabConfig;
import com.minimarket.fixtures.SampleDataSeeder;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import javax.sql.DataSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

public class DataLabApp {

    public static void main(String[] args) {
        try (var ctx = new AnnotationConfigApplicationContext(DataLabConfig.class)) {
            ProductRepository productRepository = ctx.getBean(ProductRepository.class);
            new SampleDataSeeder(productRepository, ctx.getBean(CategoryRepository.class),
                    ctx.getBean(SupplierRepository.class)).seed();
            System.out.println("Đã nạp " + productRepository.count() + " sản phẩm");

            new JdbcTemplate(ctx.getBean(DataSource.class))
                    .query("select type, count(*) from products group by type order by type",
                            (rs, rowNum) -> rs.getString(1) + "=" + rs.getLong(2))
                    .forEach(System.out::println);
        }
    }
}

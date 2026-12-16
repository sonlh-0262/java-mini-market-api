package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {TestDataLabConfig.class, ProductExportService.class})
@Transactional
class ProductExportServiceTest {

    @Autowired
    private ProductExportService exportService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @BeforeEach
    void setUp() {
        M2Fixture.load(productRepository, categoryRepository, supplierRepository);
    }

    @Test
    void exportsAllProductsInIdOrderWithoutDuplicates() throws IOException {
        StringWriter out = new StringWriter();

        exportService.exportCsv(out);

        List<String> lines = out.toString().lines().toList();
        assertEquals(12, lines.size());
        List<Long> ids = lines.stream().map(line -> Long.parseLong(line.substring(0, line.indexOf(',')))).toList();
        assertEquals(12, ids.stream().distinct().count());
        assertEquals(ids.stream().sorted().toList(), ids);
        assertTrue(lines.get(0).startsWith(ids.get(0) + ",TP001,"));
    }

    @Test
    void quotesNameContainingCommaAndQuote() throws IOException {
        Category category = categoryRepository.findAll().get(0);
        productRepository.save(new Crockery("SS099", "Bát \"lớn\", men trắng", 1, new BigDecimal("1000"),
                category, null, null));
        StringWriter out = new StringWriter();

        exportService.exportCsv(out);

        assertTrue(out.toString().contains(",SS099,\"Bát \"\"lớn\"\", men trắng\",CROCKERY,1,1000"));
    }
}

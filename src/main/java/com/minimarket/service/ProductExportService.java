package com.minimarket.service;

import com.minimarket.entity.Product;
import com.minimarket.repository.ProductRepository;
import java.io.IOException;
import java.io.Writer;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.support.WindowIterator;
import org.springframework.stereotype.Service;

@Service
public class ProductExportService {

    private final ProductRepository productRepository;

    public ProductExportService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public void exportCsv(Writer out) throws IOException {
        WindowIterator<Product> products = WindowIterator
                .of(productRepository::findFirst5ByOrderByIdAsc)
                .startingAt(ScrollPosition.keyset());
        while (products.hasNext()) {
            Product p = products.next();
            out.write("%d,%s,\"%s\",%s,%d,%s%n".formatted(p.getId(), p.getCode(),
                    p.getName().replace("\"", "\"\""), p.getType(), p.getQuantity(), p.getPrice().toPlainString()));
        }
    }
}

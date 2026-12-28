package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = "minimarket.stock.low-threshold=1")
@ActiveProfiles("test")
class StockPropertiesTest {

    @Autowired
    private StockProperties stock;

    @Autowired
    private VatProperties vat;

    @Test
    void bindsFromYamlAndOverride() {
        assertThat(stock.lowThreshold()).isEqualTo(1);
        assertThat(stock.expiryWarningDays()).isEqualTo(3);
        assertThat(vat.food()).isEqualByComparingTo("0.05");
        assertThat(stock.scanInterval()).isEqualTo(Duration.ofMinutes(10));
    }
}

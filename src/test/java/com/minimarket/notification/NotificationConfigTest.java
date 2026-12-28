package com.minimarket.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.minimarket.entity.Product;
import com.minimarket.service.StockAlertNotifier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class NotificationConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TaskExecutionAutoConfiguration.class))
            .withUserConfiguration(NotificationConfig.class);

    @Test
    void logNotifierIsUsedWhenPropertyIsMissing() {
        runner.run(context -> assertThat(context.getBeanNamesForType(StockAlertNotifier.class))
                .containsExactly("logStockAlertNotifier"));
    }

    @ParameterizedTest
    @CsvSource({"false, logStockAlertNotifier, main", "true, emailStockAlertNotifier, task-1"})
    void propertySelectsNotifierAndThread(String enabled, String beanName, String threadName) {
        runner.withPropertyValues("minimarket.notification.email-enabled=" + enabled).run(context -> {
            assertThat(context.getBeanNamesForType(StockAlertNotifier.class)).containsExactly(beanName);

            CompletableFuture<String> thread = new CompletableFuture<>();
            Product product = mock(Product.class);
            given(product.getCode()).will(call -> {
                thread.complete(Thread.currentThread().getName());
                return "TP001";
            });
            context.getBean(StockAlertNotifier.class).notifyLowStock(product);

            assertThat(thread.get(5, TimeUnit.SECONDS)).isEqualTo(threadName);
        });
    }
}

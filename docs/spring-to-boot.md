# Chuyển Spring thuần sang Spring Boot 4.1.1 (M2 → M3)

Checkpoint M2: commit `03ff7eb` trên `main`, `mvn clean verify` pass 84/84.

## pom.xml

| Trước (Bài 4) | Sau (Bài 5) |
|---|---|
| Import BOM `spring-boot-dependencies` | Parent `spring-boot-starter-parent` 4.1.1 |
| `spring-context`, `jakarta.annotation-api` | `spring-boot-starter-webmvc` |
| `spring-data-jpa`, `hibernate-core` | `spring-boot-starter-data-jpa` |
| — | `spring-boot-starter-validation` |
| `mysql-connector-j` (compile) | `mysql-connector-j` (runtime) |
| `h2` ghim 2.3.232 | `h2` theo phiên bản của Boot |
| `slf4j-simple` | Logback có sẵn trong starter |
| `junit-jupiter`, `spring-test` | `spring-boot-starter-webmvc-test` |
| — | `spring-boot-maven-plugin` |

`aspectjweaver` giữ nguyên.

## Cấu hình

| `DataLabConfig` (Bài 4) | Boot (Bài 5) |
|---|---|
| Bean `dataSource` đọc `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `spring.datasource.*` trong `application-dev.yml`, cùng biến môi trường |
| Bean `entityManagerFactory`, `transactionManager` | Auto-configuration |
| `hibernate.hbm2ddl.auto=update`, `show_sql` | `spring.jpa.hibernate.ddl-auto`, `spring.jpa.show-sql` |
| `@EnableJpaRepositories`, `@EnableTransactionManagement` | Auto-configuration |
| `TestDataLabConfig` (H2 hoặc `TEST_DB_URL`) | `application-test.yml`, cùng biến môi trường |

`application.yml` tắt `open-in-view` và bật `ProblemDetail` cho lỗi của Spring MVC.

## Tệp giữ, đổi, bỏ

| | Tệp |
|---|---|
| Giữ nguyên | `aspect/`, `CategoryService`, `InventoryService`, `ReportService`, `ProductExportService`, các notifier, `legacy-suppliers.xml`, `aop-monitor.xml` |
| Đổi | `AppConfig` bỏ `@ComponentScan`; `Product` và lớp con thêm method cập nhật; `ProductRepository`, `ProductService` thêm method cho API; test đổi sang `@SpringBootTest` hoặc `SpringApplicationBuilder` |
| Thêm | `MiniMarketApiApplication`, `web/`, `ProductRequest`, `ProductResponse`, `ProductCodes`, `NotFoundException`, `ConflictException`, `DevDataRunner` |
| Bỏ | `DataLabConfig`, `TestDataLabConfig`, `DataLabApp`, `MiniMarketApp`, `AopDemo`, `SampleDataSeeder.resetQuantities` (chỉ demo dùng) |

Nghiệp vụ M2 không đổi: toàn bộ test M2 vẫn pass sau khi chuyển, trừ test của `resetQuantities` đã bỏ cùng method.

## Dữ liệu mẫu

`DevDataRunner` chỉ chạy ở profile `dev` và chỉ nạp khi bảng `products` trống. Profile `test` không nạp dữ liệu; mỗi test tự nạp fixture và tự xóa.

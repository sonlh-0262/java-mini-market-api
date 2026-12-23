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

# Bài 6: Boot trên project đang chạy

## Đối chiếu với start.spring.io

Project mẫu chọn Maven, Java 21 và các mục Web, Data JPA, Validation, Actuator, H2, MySQL, DevTools. Chỉ đối chiếu, không tạo lại project.

| | start.spring.io | Repo |
|---|---|---|
| Parent | `spring-boot-starter-parent`, bản mặc định 4.2.1 (23/12/2026) | Giữ 4.1.1 theo học phần |
| Starter webmvc, data-jpa, validation, actuator | Có | Có; Bài 6 thêm actuator |
| `mysql-connector-j` | runtime | runtime |
| `h2` | runtime, kèm `spring-boot-h2console` | test: dev dùng MySQL, H2 chỉ phục vụ test |
| `spring-boot-devtools` | Có | Không dùng |
| Starter test | webmvc, data-jpa, validation, actuator | Chỉ webmvc-test: test JPA và Actuator dùng `@SpringBootTest` |
| `aspectjweaver` | Không | Giữ cho AOP của Bài 2 |
| `spring-boot-maven-plugin` | Có | Có |

## Phần Boot tự cấu hình

Xem bằng `/actuator/beans` và `/actuator/conditions`.

| Thành phần | Spring thuần | Lớp tạo bean trong Boot |
|---|---|---|
| `dataSource` | `DataLabConfig`, `MysqlDataSource` không pool | `DataSourceAutoConfiguration`, HikariCP |
| `entityManagerFactory`, `transactionManager` | `DataLabConfig` | `HibernateJpaAutoConfiguration` |
| Repository | `@EnableJpaRepositories` | `DataJpaRepositoriesAutoConfiguration` |
| `@Transactional` | `@EnableTransactionManagement` | `TransactionAutoConfiguration` |
| `dispatcherServlet` | Chưa có | `DispatcherServletAutoConfiguration` |
| Tomcat nhúng | Chưa có | `TomcatServletWebServerAutoConfiguration` |

## Ba cách chạy

Đặt `DB_PASSWORD` trước khi chạy.

| Cách | Lệnh |
|---|---|
| IDE | Chạy `MiniMarketApiApplication` với profile `dev` |
| Maven | `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` |
| Jar | `./mvnw clean package`, rồi `java -jar target/mini-market-api-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev` |

Mỗi cách kiểm bằng `curl -i http://localhost:8080/actuator/health`, mong đợi 200 và `"status":"UP"`.

## Starter và component scan

`./mvnw dependency:tree`:

- `spring-boot-starter-webmvc` kéo theo `spring-boot-starter-tomcat`, `tools.jackson.core:jackson-databind` 3.1.5.
- `spring-boot-starter-data-jpa` kéo theo `hibernate-core` 7.4.5.Final, `HikariCP` 7.0.2.

Thử trên bản sao của project, sau đó bỏ bản sao:

| Thay đổi | Khởi động | `/actuator/health` | `GET /api/products/{id}` |
|---|---|---|---|
| Không đổi | Được | UP | 200 |
| `ProductController` sang `com.example.web` | Được | UP | 404 |
| Lớp main sang `com.minimarket.app` | Được | UP | 404 |

Health UP không chứng minh controller đã được quét; phải gọi API.

## Actuator

| Profile | Mở qua HTTP |
|---|---|
| `dev` | `health` kèm chi tiết, `info` có tên và phiên bản |
| Khác | Chỉ `health`, không chi tiết |

Bật tạm để quan sát, chỉ nghe trên máy local. Tắt ứng dụng là hết, không sửa file cấu hình:

```bash
java -jar target/mini-market-api-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev --server.address=127.0.0.1 --management.endpoints.web.exposure.include=health,info,beans,conditions,mappings
```

Đổi cổng tạm bằng `--server.port=8081`; bỏ tham số thì về 8080.

Khi thêm Security ở Bài 10: `/actuator/health` có thể cần `permitAll`; `beans`, `env`, `conditions` không được mở public.

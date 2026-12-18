# Bằng chứng M2 — Spring Data JPA (Bài 3–4)

Chạy ngày 2026-12-18 trên nhánh `M2-data`. Môi trường: JDK 21.0.13, Maven 3.9.9 (wrapper), Spring Framework 7 thuần (chưa Boot), Spring Data JPA 4.1.1, Hibernate 7.4.5, MySQL 8.4.13 (Docker), H2 2.3.232 cho test mặc định. Dữ liệu: fixture `m2-12` (12 sản phẩm, 3 danh mục, 2 nhà cung cấp).

| Thư mục | Nội dung |
|---|---|
| [images/](images/) | Ảnh kết quả. Ảnh được render từ đúng các file trong `logs/`, không chỉnh số liệu; câu SQL dài được rút gọn danh sách cột thành `[N cột]` |
| [logs/](logs/) | Output gốc: truy vấn MySQL, chương trình kiểm chứng (kèm toàn bộ SQL Hibernate in ra), tóm tắt `mvn verify` |
| [tools/](tools/) | `mysql-queries.sql` (chạy trực tiếp trong MySQL) và `QueryEvidence.java` (gọi repository/service trên MySQL, đếm SQL bằng Hibernate Statistics) |

## 1. Cách chạy lại

```bash
docker run -d --name minimarket-mysql -p 3306:3306 -e MYSQL_ROOT_PASSWORD=<root> mysql:8.4
docker exec -i minimarket-mysql mysql -uroot -p <<'SQL'
create database minimarket character set utf8mb4 collate utf8mb4_0900_ai_ci;
create database minimarket_test character set utf8mb4 collate utf8mb4_0900_ai_ci;
create user 'minimarket_app'@'%' identified by '<app_pw>';
grant select, insert, update, delete, create, alter, index, references on minimarket.* to 'minimarket_app'@'%';
create user 'minimarket_test'@'%' identified by '<test_pw>';
grant select, insert, update, delete, create, drop, alter, index, references on minimarket_test.* to 'minimarket_test'@'%';
SQL

./mvnw -B clean verify
TEST_DB_URL=jdbc:mysql://localhost:3306/minimarket_test TEST_DB_USERNAME=minimarket_test TEST_DB_PASSWORD=<pw> ./mvnw -B clean verify

./mvnw -q dependency:build-classpath -Dmdep.outputFile=cp.txt
DB_PASSWORD=<pw> java -cp "target/classes:$(cat cp.txt)" com.minimarket.DataLabApp
DB_PASSWORD=<pw> java -cp "target/classes:$(cat cp.txt)" docs/m2-evidence/tools/QueryEvidence.java > docs/m2-evidence/logs/query-evidence.txt
docker exec -i minimarket-mysql mysql -uminimarket_app -p -t -v minimarket < docs/m2-evidence/tools/mysql-queries.sql
```

Trên Windows thay `:` trong classpath bằng `;`. `QueryEvidence` chỉ đọc dữ liệu; phần `increasePrice` chạy trong transaction rồi rollback nên DB giữ nguyên.

## 2. Kết quả build và test

| Lệnh | Kết quả | Bằng chứng |
|---|---|---|
| `./mvnw -B clean verify` (H2) | 68 test, 0 fail, BUILD SUCCESS | [logs/mvn-verify-h2.txt](logs/mvn-verify-h2.txt) |
| `./mvnw -B clean verify` với `TEST_DB_URL` (MySQL 8.4.13) | 68 test, 0 fail, BUILD SUCCESS | [logs/mvn-verify-mysql.txt](logs/mvn-verify-mysql.txt) |

![mvn verify](images/08-mvn-verify.png)

## 3. Sơ đồ entity và quan hệ

```mermaid
erDiagram
    CATEGORIES ||--o{ PRODUCTS : "category_id (NOT NULL)"
    SUPPLIERS |o--o{ PRODUCTS : "supplier_id (chỉ FOOD)"
    SUPPLIERS ||--o{ SUPPLIER_PHONES : "@ElementCollection"
    SUPPLIERS ||--o{ SUPPLIER_CATEGORIES : "@ManyToMany"
    CATEGORIES ||--o{ SUPPLIER_CATEGORIES : ""

    CATEGORIES {
        bigint id PK
        varchar name UK
        varchar description
    }
    PRODUCTS {
        bigint id PK
        varchar type "FOOD | CROCKERY | ELECTRONICS"
        varchar code UK
        varchar name
        int quantity
        decimal price "12,2"
        bigint category_id FK
        date mfg_date "FOOD"
        date exp_date "FOOD"
        bigint supplier_id FK "FOOD"
        varchar producer "CROCKERY"
        date import_date "CROCKERY"
        int warranty_months "ELECTRONICS"
        double power_kw "ELECTRONICS"
    }
    SUPPLIERS {
        bigint id PK
        varchar name
        varchar phone
        varchar email
    }
    SUPPLIER_PHONES {
        bigint supplier_id FK
        varchar phone
    }
    SUPPLIER_CATEGORIES {
        bigint supplier_id FK
        bigint category_id FK
    }
```

```mermaid
classDiagram
    class Product {
        <<abstract>>
        Long id
        String code
        String name
        int quantity
        BigDecimal price
        Category category
        vatRate() BigDecimal*
        vatAmount() BigDecimal
    }
    Product <|-- Food : FOOD, VAT 5%
    Product <|-- Crockery : CROCKERY, VAT 10%
    Product <|-- Electronics : ELECTRONICS, VAT 10%
    Category "1" <-- "*" Product : ManyToOne LAZY (bên sở hữu)
    Category "1" --> "*" Product : OneToMany mappedBy
    Supplier "1" <-- "*" Food : ManyToOne LAZY
    Supplier "*" --> "*" Category : ManyToMany
```

- `@Inheritance(SINGLE_TABLE)`, cột phân biệt `type`; `code` UNIQUE, không cập nhật được (`updatable = false`).
- Khóa ngoại và index đọc từ `information_schema` của MySQL: [images/01-mysql-schema.png](images/01-mysql-schema.png).
- **`Order`, `OrderItem` chưa có ở M2.** Theo `02-study-plan.md`, Bài 4 chỉ gồm Product (3 loại), Category và Supplier. Đặt hàng (trừ tồn, thiếu hàng ⇒ 409 và hủy cả đơn) thuộc milestone sau, và các trường của `Order` còn chờ chốt (câu hỏi Q2: trạng thái, mã đơn, tổng tiền có gồm VAT không).

![schema](images/01-mysql-schema.png)

## 4. Query method và truy vấn JPQL đã viết

Tất cả nằm trong [ProductRepository](../../src/main/java/com/minimarket/repository/ProductRepository.java), [CategoryRepository](../../src/main/java/com/minimarket/repository/CategoryRepository.java), [FoodRepository](../../src/main/java/com/minimarket/repository/FoodRepository.java). Cột "Kết quả" là output thật trên MySQL ([logs/query-evidence.txt](logs/query-evidence.txt)).

| Phương thức | Loại | Truy vấn | Kết quả trên `m2-12` |
|---|---|---|---|
| `findByCodeIgnoreCase(code)` | derived | `where upper(code)=upper(?)` | `tp001` → TP001 |
| `existsByCode(code)` | derived | `select id … where code=? limit ?` | SS001 → true |
| `countByCategoryName(name)` | derived, join | `count … join categories` | Thực phẩm → 5 |
| `findByNameContainingIgnoreCase(kw)` | derived | `upper(name) like upper(?)` | "sữa" → TP001, TP005 |
| `findByQuantityLessThanOrderByQuantityAsc(n)` | derived + sort | `where quantity<? order by quantity` | 10 → DM001, TP005, DM003, SS003 |
| `findTop3ByOrderByPriceDesc()` | derived + limit | `order by price desc limit ?` (3) | DM001, DM003, DM002 |
| `FoodRepository.findByExpDateBefore(d)` | derived trên lớp con | `where exp_date<? and type='FOOD'` | 2027-01-01 → TP002, TP005 |
| `findByEntityType(type, Pageable)` | `@Query` JPQL | `select p from Product p where type(p) = :type` | FOOD: 5 phần tử, 3 trang (size 2) |
| `findByNameContainingIgnoreCase(kw, Pageable)` | derived, `Slice` | không chạy `count` | "sứ" → 2 phần tử, `hasNext=true` |
| `findFirst5ByOrderByIdAsc(ScrollPosition)` | keyset `Window` | `where id>? order by id limit ?` | 3 câu SELECT (5+5+2), không offset, không count |
| `findByCategoryId(id, Pageable)` | derived + `Page` | `where category_id=?` + count | Điện máy: 3 phần tử, 2 trang |
| `search(keyword, Pageable)` | `@Query` JPQL | `… join p.category c where p.name like %:keyword% or c.name like %:keyword%` | "điện" → DM001–DM003 |
| `findLowStockNative(threshold, Pageable)` | native + `countQuery` | `select * from products where quantity < :threshold order by quantity` | 10 → 4 phần tử, 2 trang (size 3) |
| `increasePrice(categoryId, factor)` | `@Modifying(clearAutomatically = true)` JPQL | `update Product p set p.price = p.price * :factor where p.category.id = :categoryId` | Điện máy +10%: 3 dòng, một câu `update`, đọc lại trong cùng transaction thấy giá mới; rollback xong giá trở lại như cũ |
| `findByQuantityLessThan(n)` | interface projection `ProductSummary` | chỉ 4 cột `code,name,price,quantity` | 10 → 4 dòng |
| `stockReportByCategory()` | DTO record, constructor expression | `select new …CategoryStockReport(c.name, count(p), sum(p.quantity), sum(p.price * p.quantity)) … group by c.name` | khớp `group by` chạy trực tiếp trong MySQL (ảnh 02) |
| `findAllJoinFetchCategory()` | `@Query` JOIN FETCH | `select p from Product p join fetch p.category` | 12 dòng, 1 SQL |
| `findAllWithCategoryGraph()` | `@EntityGraph("category")` | `select p from Product p` | 12 dòng, 1 SQL |
| `findAllListItems()` | DTO record | `select new …ProductListItem(p.code, p.name, c.name) …` | 12 dòng, 1 SQL |
| `findByQuantityGreaterThan(n, Pageable)` | `@EntityGraph` + `Page` | join `categories` + `limit` | 3 trang (size 5), mỗi trang không phát sinh N+1 |
| `CategoryRepository.findAllWithProducts()` | `@Query` LEFT JOIN FETCH collection | `select c from Category c left join fetch c.products` | 3 danh mục, 1 SQL |

![derived query](images/04-java-derived-query.png)
![jpql native modifying projection](images/06-java-jpql-native-modifying-projection.png)

## 5. Kết quả phân trang và sắp xếp

`ProductService.listByType(FOOD, page, size = 2, sort = price DESC)` thêm `id` làm khóa sắp xếp phụ để thứ tự ổn định:

| page | Phần tử | totalElements | totalPages | Số SQL |
|---|---|---|---|---|
| 0 | TP005 (55 000), TP004 (38 000) | 5 | 3 | 2 (select + count) |
| 1 | TP001 (32 000), TP002 (25 000) | 5 | 3 | 2 |
| 2 | TP003 (4 500) | 5 | 3 | 1 |

- Ở trang cuối chưa đầy, Spring Data tự suy ra tổng số phần tử nên không chạy `count`; vì vậy trang 2 chỉ có 1 SQL.
- Kết quả trùng với `order by price desc, id limit 2 offset 0/2/4` chạy trực tiếp trong MySQL ([images/03-mysql-paging.png](images/03-mysql-paging.png)).
- `Slice` không chạy `count`. Keyset export đọc theo `id > ?` thay vì offset.
- `findLowStockNative(10, size 3)`: trang 0 gồm DM001, TP005, DM003; trang 1 gồm SS003; tổng 4. Khớp `limit 3 offset 0/3` trong MySQL.
- Test kiểm tra: `ProductServiceTest` (5 phần tử, 3 trang, giá giảm dần, không trùng), `ProductRepositoryTest`, `ProductExportServiceTest`.

![paging java](images/05-java-paging-sorting.png)
![paging mysql](images/03-mysql-paging.png)

## 6. N+1: số câu SQL trước và sau (Nhóm B, A3)

Đo bằng `Statistics.getPrepareStatementCount()` của Hibernate, trên cùng fixture 12 sản phẩm / 3 danh mục. Mỗi con số đối chiếu được với các dòng `Hibernate: …` in ngay phía trên nó trong [logs/query-evidence.txt](logs/query-evidence.txt).

| Trường hợp | Cách làm | Số SQL | Câu SQL |
|---|---|---|---|
| Danh sách sản phẩm kèm tên danh mục, **trước** | `findAll()` + `getCategory().getName()` (LAZY) | **4** = 1 + 3 | 1 `select products` + 3 `select categories where id=?` |
| Sau | `join fetch p.category` | **1** | `products join categories` |
| Sau | `@EntityGraph(attributePaths = "category")` | **1** | `products join categories` |
| Sau | DTO projection `ProductListItem` | **1** | chỉ 3 cột |
| Danh mục kèm số sản phẩm, **trước** | `findAll()` + `getProducts().size()` | **4** = 1 + 3 | 1 `select categories` + 3 `select products where category_id=?` |
| Sau | `left join fetch c.products` | **1** | `categories left join products` |
| Sau | batch fetching (`setFetchBatchSize(16)`) | **2** | `select categories` + `select products where category_id in (?,…)` |

- Với danh sách sản phẩm, 3 cách sửa trả về đúng dữ liệu như cách lazy (`cùng dữ liệu: true` trong log). Với danh mục, `NPlusOneTest` so sánh kết quả của join fetch và batch fetching với cách lazy. `NPlusOneTest` (7 test) kiểm tra lại các con số này và pass trên cả H2 lẫn MySQL.
- Với N danh mục, cách lazy tốn 1 + N câu, còn các cách sửa giữ cố định 1 hoặc 2 câu.
- Phân trang kèm `@EntityGraph` trên quan hệ `ManyToOne` (`findByQuantityGreaterThan`) vẫn đúng: 12 phần tử, 3 trang, không trùng, mỗi trang chỉ select + count.
- Fetch join **collection** kèm `Pageable`: tài liệu cảnh báo Hibernate sẽ phân trang trong bộ nhớ (`HHH90003004`). Với Hibernate 7.4.5 đo được là phân trang vẫn nằm trong SQL (subquery) và không có cảnh báo; test `collectionFetchWithPageableIsPagedInDatabase` kiểm tra số entity tải và việc không trùng/thiếu giữa các trang. Dự án vẫn **không dùng** kiểu này ở code chính; cần đối chiếu lại khi nâng phiên bản Hibernate.

| Cách | Ưu | Nhược | Dùng khi |
|---|---|---|---|
| JOIN FETCH | 1 câu, viết rõ trong JPQL | Kéo cả entity; fetch collection kèm phân trang có rủi ro | Cần entity đầy đủ, không phân trang collection |
| `@EntityGraph` | Tái dùng cho derived query, phân trang tốt với `ManyToOne` | Ít linh hoạt hơn JPQL | Danh sách có phân trang |
| DTO projection | Ít cột nhất, không quản lý entity | Không sửa được entity, phải viết constructor expression | Màn hình chỉ đọc, báo cáo |
| Batch fetching | Không phải sửa query | Vẫn 2 câu, phụ thuộc cấu hình session | Nhiều chỗ truy cập lazy collection |

Phân tích chi tiết hơn ở [docs/data-queries.md](../data-queries.md), mục "N+1: đo và so sánh phương án".

![n+1](images/07-java-n-plus-1.png)

## 7. Dữ liệu trong MySQL

![data](images/02-mysql-data.png)

## 8. Ghi chú khi đọc kết quả

- Collation mặc định của MySQL 8 (`utf8mb4_0900_ai_ci`) không phân biệt dấu và hoa thường. Vì vậy `search("sứ")` khớp cả "Sữa tươi", "Sữa chua", và `existsByCode("tp001")` trả `true`. Trên H2 kết quả sẽ khác.
- Số liệu thời gian trong log test chỉ để tham khảo; tiêu chí đạt là dữ liệu, số câu SQL và test pass.

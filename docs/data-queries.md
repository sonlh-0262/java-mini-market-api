# Truy vấn dữ liệu sản phẩm

## Tìm kiếm Food bằng Query by Example

`ProductService.searchFoods(name, page, size, sortField, direction)` trả `Page<Food>`.

| Tham số | Ý nghĩa |
|---|---|
| `name` | Chứa chuỗi, không phân biệt hoa thường. `null` thì không lọc theo tên |
| `page` | Số trang, bắt đầu từ 0 |
| `size` | Kích thước trang, tối đa `ProductService.MAX_PAGE_SIZE` (100), giá trị lớn hơn bị hạ về 100 |
| `sortField`, `direction` | Trường và chiều sắp xếp, chỉ nhận `code`, `name`, `price`, `quantity` (dùng chung với `listByType`); trường khác hoặc `null` ném `BusinessException("product.sort.invalid")`. `id` luôn được thêm làm tiêu chí phụ để các trang không lặp hoặc sót |

- Probe là `Food.probe(name)` nên truy vấn chỉ trả hàng FOOD (`where type = 'FOOD'`).
- `quantity` kiểu `int` luôn khác `null`, nên được loại khỏi điều kiện bằng `withIgnorePaths("quantity")`.
- QBE chỉ so khớp bằng hoặc theo chuỗi. Khoảng giá, so sánh `<`/`>` và điều kiện lồng nhau cần `@Query` hoặc Specification.

## Sử dụng sau Bài 5

`ProductController` sẽ nhận query parameter `q` (tên), `page`, `size`, `sort` từ HTTP rồi gọi `searchFoods`. Controller không tự cap `size`; việc giới hạn nằm ở service.

## Xuất toàn bộ sản phẩm bằng cuộn keyset

`ProductExportService.exportCsv(Writer)` duyệt `ProductRepository.findFirst5ByOrderByIdAsc(ScrollPosition)` bằng `WindowIterator` bắt đầu từ `ScrollPosition.keyset()`, mỗi sản phẩm một dòng CSV: `id,code,"name",type,quantity,price`.

- Mỗi lần lấy 5 dòng, từ lần thứ hai có điều kiện `where id > ?`; không có `offset` và không có câu `count`.
- Phù hợp xuất file hoặc đồng bộ dữ liệu lớn, không dùng để nhảy tới một trang bất kỳ.

## Báo cáo tồn kho bằng projection

- `ProductRepository.findByQuantityLessThan(int)` trả `ProductSummary` (interface projection đóng). SQL chỉ chọn 4 cột: `select p1_0.code,p1_0.name,p1_0.price,p1_0.quantity from products p1_0 where p1_0.quantity<?`, không có `exp_date`, `producer`.
- `ProductRepository.stockReportByCategory()` dùng constructor expression `new com.minimarket.dto.CategoryStockReport(c.name, count(p), sum(p.quantity), sum(p.price * p.quantity))`. `count` và `sum` của số nguyên trả `Long`, `sum` của `BigDecimal` trả `BigDecimal`.
- `InventoryService.stockReport()` trả mỗi danh mục một dòng `tên | số SP | tổng SL | giá trị`.

Đối chiếu với fixture `m2-12` trên MySQL 8.4.13 (`DataLabApp` và câu `group by` chạy trực tiếp trong MySQL cho cùng kết quả):

| Danh mục | Số SP | Tổng SL | Giá trị tồn |
|---|---|---|---|
| Điện máy | 3 | 24 | 13880000.00 |
| Đồ sứ | 4 | 208 | 9360000.00 |
| Thực phẩm | 5 | 285 | 3719000.00 |

Thứ tự dòng phụ thuộc collation: MySQL `utf8mb4_0900_ai_ci` xếp "Đ" như "D", H2 xếp theo mã ký tự. Test so khớp theo tên, không theo vị trí.

## N+1: đo và so sánh phương án

Điều kiện đo: Hibernate 7.4.5, MySQL 8.4.13 và H2 2.3.232, fixture `m2-12` (12 sản phẩm, 3 danh mục). Số câu đo bằng `Statistics.getPrepareStatementCount()` với `hibernate.generate_statistics=true`; số kỳ vọng tính từ số danh mục của fixture, không ghi cứng. Dòng `Session Metrics` của Hibernate 7 ở mức DEBUG, logger `org.hibernate.session.metrics`.

### Danh sách sản phẩm kèm tên danh mục

| Phương án | Câu SQL | Cột/entity nạp | Tái sử dụng | Với `Pageable` |
|---|---|---|---|---|
| `findAll()` + truy cập `category` lazy (`ProductService.listWithCategory`) | 1 + số danh mục (4) | Toàn bộ cột sản phẩm và danh mục, entity được quản lý | Không cần query riêng | N+1 lặp lại trên từng trang |
| JOIN FETCH (`findAllJoinFetchCategory`) | 1 | Toàn bộ cột hai bảng | Một query cho một nhu cầu | An toàn với `@ManyToOne` |
| `@EntityGraph(attributePaths = "category")` (`listWithCategoryGraph`, `findByQuantityGreaterThan`) | 1 (trang: 1 + câu `count`) | Toàn bộ cột hai bảng | Gắn lên derived query hoặc `findAll` có sẵn | `limit` trong SQL, trang 0/1/2 không lặp và không thiếu mã |
| DTO projection (`findAllListItems`) | 1 | Chỉ 3 cột cần, không phải entity | Một record cho một màn hình | Cần `countQuery` nếu phân trang |

### Danh sách danh mục kèm số sản phẩm

| Phương án | Câu SQL |
|---|---|
| `findAll()` + `getProducts().size()` (`CategoryService.listWithProductCount`) | 1 + số danh mục (4) |
| `left join fetch c.products` (`listWithProductCountJoinFetch`) | 1 |
| Batch fetching, cỡ lô 16 | 2 (câu thứ hai `where category_id in (...)`) |

### Join fetch collection kèm `Pageable`

Bài học cảnh báo Hibernate sẽ phân trang trong bộ nhớ (`HHH90003004`). Với Hibernate 7.4.5 và câu `select c from Category c left join fetch c.products` kèm `Pageable`, Hibernate đưa phân trang vào subquery `from (select ... from categories order by name offset ? rows fetch first ? rows only) left join products` và không ghi cảnh báo. Test `collectionFetchWithPageableIsPagedInDatabase` xác nhận trang 0 chỉ nạp đúng số danh mục của trang cộng số sản phẩm của chúng, trang 0 và 1 đủ 3 danh mục, không lặp. Hành vi này phụ thuộc phiên bản Hibernate và dạng câu truy vấn; truy vấn phức tạp hơn vẫn có thể rơi vào phân trang trong bộ nhớ, nên kiểm tra lại SQL khi nâng phiên bản.

### Lựa chọn

- Danh sách có phân trang theo sản phẩm: `@EntityGraph(attributePaths = "category")` trên query method, vì giữ được derived query, `limit` nằm trong SQL và không N+1.
- Màn hình chỉ đọc vài cột hoặc báo cáo: DTO projection, vì không nạp cột thừa và không tạo entity được quản lý.
- Collection (`Category.products`): `left join fetch` khi không phân trang; batch fetching khi cần giữ `findAll` và số lượng danh mục lớn.
- Không đổi quan hệ sang `EAGER`: với JPQL/derived query, Hibernate vẫn nạp bằng câu riêng.

Bằng chứng: `NPlusOneTest` (7 test) và `ProjectionTest` (4 test) chạy pass trên cả H2 và MySQL.

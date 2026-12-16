# Truy vấn dữ liệu sản phẩm

## Tìm kiếm Food bằng Query by Example

`ProductService.searchFoods(name, page, size, sortField, direction)` trả `Page<Food>`.

| Tham số | Ý nghĩa |
|---|---|
| `name` | Chứa chuỗi, không phân biệt hoa thường. `null` thì không lọc theo tên |
| `page` | Số trang, bắt đầu từ 0 |
| `size` | Kích thước trang, tối đa `ProductService.MAX_PAGE_SIZE` (100), giá trị lớn hơn bị hạ về 100 |
| `sortField`, `direction` | Trường và chiều sắp xếp; `id` luôn được thêm làm tiêu chí phụ để các trang không lặp hoặc sót |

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

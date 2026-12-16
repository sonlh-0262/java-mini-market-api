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

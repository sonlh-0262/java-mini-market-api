# API hàng hóa

## Endpoint

| Phương thức và URI | Body | Thành công | Lỗi |
|---|---|---|---|
| `GET /api/products?type=&q=` | — | 200, mảng JSON (có thể rỗng) | 400 `type` sai |
| `GET /api/products/{id}` | — | 200 | 404 |
| `POST /api/products` | `ProductRequest` | 201 + `Location` | 400, 409 trùng mã, 415 |
| `PUT /api/products/{id}` | `ProductRequest` | 200 | 400, 404, 409 đổi mã hoặc đổi loại, 415 |
| `DELETE /api/products/{id}` | — | 204 | 404 |
| `GET /api/categories/{id}/products` | — | 200, mảng JSON (có thể rỗng) | 404 danh mục không tồn tại |

- `type`: `FOOD`, `CROCKERY`, `ELECTRONICS`. `q` tìm theo tên hoặc mã, không phân biệt hoa thường.
- `code` được chuẩn hóa (bỏ khoảng trắng hai đầu, viết hoa) rồi mới kiểm `TP|SS|DM` + 3 chữ số.
- `PUT` thay thế toàn bộ: trường không gửi sẽ thành `null`.
- Lỗi trả `application/problem+json`.

## Kết quả request sai

Chạy bằng curl với profile `dev`. Số sản phẩm trong DB không đổi sau các request này.

| Request | Mã nhận được |
|---|---|
| `POST` với `"quantity": -1` | 400 |
| `POST` với `"price": 0` | 400 |
| `POST` với `"type": "TOY"` | 400 |
| `POST` với JSON thiếu dấu `}` | 400 |
| `POST` với `Content-Type: text/plain` | 415 |
| `POST` lại mã `TP090`, `" tp090 "` | 409 |
| `PUT` đổi mã `TP090` thành `TP091` | 409 |
| `PUT` đổi loại `FOOD` thành `CROCKERY` | 409 |
| `GET /api/products/{id}` không tồn tại | 404 |
| `GET /api/categories/{id}/products` không tồn tại | 404 |
| `GET /api/products?type=TOY` | 400 |
| `GET /api/products?type=FOOD&q=xyz` | 200, `[]` |
| `DELETE /api/products` | 405 |

Chuỗi tạo, sửa giá, xóa `TP090` sinh đúng 1 `insert`, 1 `update`, 1 `delete` trên bảng `products`.

## Chạy lại

- Postman: import `docs/postman/mini-market-api.postman_collection.json`, chạy lần lượt từ trên xuống.
- Test tự động: `ProductApiTest`, `CategoryApiTest`.

# API hàng hóa

## Endpoint

| Phương thức và URI | Body | Thành công | Lỗi |
|---|---|---|---|
| `GET /api/products?type=&q=&page=&size=&sort=` | — | 200, `content` (có thể rỗng) + `page` | 400 `type` sai, `sort` ngoài danh sách, `page` quá lớn |
| `GET /api/products/{id}` | — | 200 + `ETag`; 304 khi `If-None-Match` còn khớp | 404 |
| `POST /api/products` | `ProductRequest` | 201 + `Location` | 400, 409 trùng mã, 415 |
| `PUT /api/products/{id}` | `ProductRequest` | 200 | 400, 404, 409 đổi mã hoặc đổi loại, 415 |
| `DELETE /api/products/{id}` | — | 204 | 404 |
| `GET /api/categories/{id}/products` | — | 200, mảng JSON (có thể rỗng) | 404 danh mục không tồn tại |

- `type`: `FOOD`, `CROCKERY`, `ELECTRONICS`. `q` tìm theo tên hoặc mã, không phân biệt hoa thường.
- `page` từ 0; `size` mặc định 20, tối đa 100; `sort` mặc định `name`, chỉ nhận `code`, `name`, `price`, `quantity`. Giá trị bằng nhau được xếp tiếp theo `id`.
- `code` được chuẩn hóa (bỏ khoảng trắng hai đầu, viết hoa) rồi mới kiểm `TP|SS|DM` + 3 chữ số.
- `PUT` thay thế toàn bộ: trường không gửi sẽ thành `null`.
- Giới hạn hiện tại: `PUT` ghi đè cả `quantity`. Nếu tồn kho vừa thay đổi sau khi client đọc, giá trị cũ client gửi lên sẽ đè số mới.
- Lỗi trả `application/problem+json`.

## Kết quả request sai

Chạy bằng curl với profile `dev`. Số sản phẩm trong DB không đổi sau các request này.

| Request | Mã nhận được |
|---|---|
| `POST` với `"quantity": -1` | 400 |
| `POST` với `"quantity": 5.7` | 400 |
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
| `GET /api/products?type=FOOD&q=xyz` | 200, `"content": []` |
| `GET /api/products?sort=abc,asc` | 400 |
| `DELETE /api/products` | 405 |

Chuỗi tạo, sửa giá, xóa `TP090` sinh đúng 1 `insert`, 1 `update`, 1 `delete` trên bảng `products`.

## Phân trang và ETag

Nạp thêm 25 hàng mẫu `TP101`–`TP125` khi app đang chạy (PowerShell):

```powershell
$api = "http://localhost:8080/api/products"
$categoryId = (Invoke-RestMethod "${api}?q=TP001").content[0].categoryId
101..125 | ForEach-Object {
    $body = @{ code = "TP$_"; name = "Hang mau $_"; type = "FOOD"; quantity = 10; price = $_ * 100; categoryId = $categoryId }
    Invoke-RestMethod $api -Method Post -ContentType "application/json" -Body ($body | ConvertTo-Json) | Out-Null
}
```

| Request | Kết quả |
|---|---|
| `?page=1&size=10&sort=price,desc` | `"page":{"size":10,"number":1,...}`, giá giảm dần; 1 câu `select` có giới hạn dòng và 1 câu `select count(` |
| `?size=100000` | `"size":100` |
| `GET /api/products/{id}` kèm `If-None-Match` cũ | 304, không body |
| Như trên, sau khi `PUT` sửa giá | 200, `ETag` mới |

`ShallowEtagHeaderFilter` tính ETag từ body nên vẫn chạy truy vấn, chỉ tiết kiệm băng thông.

## Chạy lại

- Postman: import `docs/postman/mini-market-api.postman_collection.json`, chạy lần lượt từ trên xuống.
- Test tự động: `ProductApiTest`, `CategoryApiTest`, `ProductControllerTest`.

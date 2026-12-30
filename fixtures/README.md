# Dữ liệu mẫu

| Fixture | Nội dung | Nơi định nghĩa | Cách nạp |
|---|---|---|---|
| `m2-12` | TP001–TP005, SS001–SS004, DM001–DM003; 3 danh mục, 2 nhà cung cấp | `M2Fixture` (test) | Mỗi test tự nạp và tự xóa |
| `m3-rest` | TP001, SS001, DM001; `TP090`, `DM090` dùng cho `POST`, `PUT` | `M3RestFixture` | Mỗi test tự nạp và tự xóa |
| `m4-user` | `admin`/`Admin@123` (`ADMIN`), `staff`/`Staff@123` (`STAFF`) | `DevDataSeeder` (dev), `M4UserFixture` (test) | `dev` tự tạo tài khoản còn thiếu; mỗi test tự nạp và tự xóa |
| `m4-stock` | TP001 tồn 50, DM001 tồn 10; đơn hàng, phiếu nhập, phiếu xuất và nhật ký do từng test tạo | `M4StockFixture` (test) | Mỗi test tự nạp và tự xóa |
| `m5-ui-25` | 25 sản phẩm, TP001 tồn 50, DM001 tồn 10. `dev`: TP001–TP009, SS001–SS008, DM001–DM008; test: TP001, SS001, DM001, TP101–TP122 | `DevDataSeeder` (dev), `M5UiFixture` (test) | `dev` tự nạp mã còn thiếu mỗi lần khởi động; mỗi test tự nạp và tự xóa |

Dữ liệu `dev` nhận diện theo `code`, không theo `id`: `id` do DB sinh và đổi sau khi nạp lại.

## Nạp lại dữ liệu dev

Bổ sung mã đã xóa: khởi động lại ứng dụng. Mã đang có được giữ nguyên, kể cả khi đã sửa.

Đưa về đúng 25 sản phẩm ban đầu: dừng ứng dụng, xóa DB rồi chạy lại. **Lệnh này xóa mọi dữ liệu trong DB `minimarket`.**

```bash
docker exec -e MYSQL_PWD=<password> minimarket-mysql mysql -uminimarket_app -e "drop database if exists minimarket; create database minimarket character set utf8mb4 collate utf8mb4_0900_ai_ci"
DB_PASSWORD=<password> JWT_SECRET=<jwt-secret> ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Khi sẵn sàng, log có dòng `Mini Market API sẵn sàng, có 25 sản phẩm`. Lệnh dựng MySQL và cách chạy trên PowerShell: [README](../README.md).

## Tạo và xóa TP090, DM090

Import [bộ Postman](../docs/postman/mini-market-api.postman_collection.json) và chạy lần lượt từ trên xuống khi ứng dụng đang chạy ở `dev`. Bộ này tự xóa hai mã sau khi dùng.

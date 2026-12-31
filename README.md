# java-mini-market-api

REST API quản lý tồn kho siêu thị mini bằng **Spring Boot** — case study của khóa *Spring Framework – Xây dựng REST API với Spring Boot* (7 ngày / 49 giờ, 12 bài, milestone M1–M5).

Tiếp nối repo Java Core [`java-mini-market`](https://github.com/sonlh-0262/java-mini-market).

## Chức năng đã hoàn thành theo milestone

| Milestone | Bài | Chức năng | PR |
|---|---|---|---|
| M1 Spring Core | 1–2 | IoC/DI, vòng đời bean; AOP ghi log, đo thời gian, audit nhập và xuất kho | [#1](https://github.com/sonlh-0262/java-mini-market-api/pull/1) |
| M2 Dữ liệu | 3–4 | Spring Data JPA trên H2 rồi MySQL 8; mapping kế thừa và quan hệ, truy vấn, projection, xử lý N+1 | [#2](https://github.com/sonlh-0262/java-mini-market-api/pull/2) |
| M3 REST API | 5–8 | Chuyển sang Spring Boot 4.1.1; API sản phẩm và danh mục, phân trang, `ETag`/`If-Match`; Actuator, cảnh báo và quét tồn thấp; cấu hình theo môi trường, Docker Compose | [#3](https://github.com/sonlh-0262/java-mini-market-api/pull/3), [#4](https://github.com/sonlh-0262/java-mini-market-api/pull/4) |
| M4 Production-ready | 9–11 | Lỗi `ProblemDetail`; HTTP Basic và JWT, phân quyền `ADMIN`/`STAFF`; đặt hàng, nhập và xuất kho trong một transaction, nhật ký đơn thất bại | [#5](https://github.com/sonlh-0262/java-mini-market-api/pull/5), [#6](https://github.com/sonlh-0262/java-mini-market-api/pull/6), [#7](https://github.com/sonlh-0262/java-mini-market-api/pull/7), [#8](https://github.com/sonlh-0262/java-mini-market-api/pull/8) |
| M5 Bàn giao | 12 | Trang quản trị Thymeleaf: danh sách, form có validation, phân quyền, chống ghi đè, tiếng Việt và tiếng Anh; báo cáo độ phủ test | [#9](https://github.com/sonlh-0262/java-mini-market-api/pull/9) |

M1–M2 dùng Spring thuần, từ M3 dùng Spring Boot. Phần nâng cao (Nhóm B): [Docker Compose](#chạy-cả-mysql-và-api-bằng-docker-compose) và [độ phủ test](#độ-phủ-test).

## Cách chạy

```bash
./mvnw verify        # Windows: mvnw.cmd verify
```

### MySQL 8 (từ Bài 4)

Cần Docker và JDK 21. Thay `<password>`, `<root-password>` bằng mật khẩu tự đặt, không commit mật khẩu.

1. Dựng MySQL, tạo sẵn DB `minimarket` và user `minimarket_app` (app không dùng root):

   ```bash
   docker run -d --name minimarket-mysql -p 3306:3306 -e MYSQL_ROOT_PASSWORD=<root-password> -e MYSQL_DATABASE=minimarket -e MYSQL_USER=minimarket_app -e MYSQL_PASSWORD=<password> mysql:8.4
   ```

2. Chờ MySQL sẵn sàng, tới khi lệnh sau in `mysqld is alive`:

   ```bash
   docker exec -e MYSQL_PWD=<password> minimarket-mysql mysqladmin ping -h 127.0.0.1 -uminimarket_app
   ```

3. Tạo khóa ký JWT `<jwt-secret>` (tối thiểu 32 byte, thiếu thì ứng dụng dừng khi khởi động):

   ```bash
   openssl rand -base64 48
   ```

   Trên PowerShell:

   ```powershell
   $b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
   ```

4. Chạy ứng dụng tại `http://localhost:8080`:

   ```bash
   DB_PASSWORD=<password> JWT_SECRET=<jwt-secret> ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
   ```

   Trên PowerShell:

   ```powershell
   $env:DB_PASSWORD="<password>"; $env:JWT_SECRET="<jwt-secret>"; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
   ```

Có thể ghi `DB_PASSWORD=<password>` và `JWT_SECRET=<jwt-secret>`, mỗi giá trị một dòng, vào file `.env` ở gốc repo (đã có trong `.gitignore`) thay cho biến môi trường.

Lần sau chỉ cần `docker start minimarket-mysql`. Dùng MySQL khác thì đặt thêm `DB_URL` (mặc định `jdbc:mysql://localhost:3306/minimarket`) và `DB_USERNAME` (mặc định `minimarket_app`).

### Profile

| Profile | Cơ sở dữ liệu | Schema | Dữ liệu mẫu |
|---|---|---|---|
| `dev` | MySQL trong Docker | `update` | 25 sản phẩm, 2 tài khoản |
| `test` | H2 trong bộ nhớ | `create-drop` | Không |
| `prod` | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` (cần thêm `JWT_SECRET`) | `validate`, bảng phải có sẵn | Không |

`prod` bật kèm `prod-db` và `prod-log`, ghi log ra `logs/mini-market-api.log`, đổi đường dẫn bằng `LOG_FILE`.

`./mvnw spring-boot:run` chạy `dev` khi không đặt `SPRING_PROFILES_ACTIVE`. Chỉ đổi profile bằng biến này hoặc `-Dspring-boot.run.profiles`: đặt qua `spring-boot.run.arguments` hay `spring-boot.run.jvmArguments` thì `dev` vẫn được bật. Chạy từ IDE thì đặt profile `dev` trong cấu hình chạy.

Chạy file jar phải đặt `SPRING_PROFILES_ACTIVE`; không đặt thì ứng dụng dừng vì thiếu `spring.datasource.url`.

```bash
./mvnw package
SPRING_PROFILES_ACTIVE=prod DB_URL=jdbc:mysql://localhost:3306/minimarket DB_USERNAME=minimarket_app DB_PASSWORD=<password> JWT_SECRET=<jwt-secret> java -jar target/mini-market-api-0.0.1-SNAPSHOT.jar
```

Trên PowerShell:

```powershell
$env:SPRING_PROFILES_ACTIVE="prod"; $env:DB_URL="jdbc:mysql://localhost:3306/minimarket"; $env:DB_USERNAME="minimarket_app"; $env:DB_PASSWORD="<password>"; $env:JWT_SECRET="<jwt-secret>"
java -jar target/mini-market-api-0.0.1-SNAPSHOT.jar
```

### Chạy cả MySQL và API bằng Docker Compose

Mật khẩu và khóa JWT nằm trong `secrets/`, thư mục này không được commit.

```bash
mkdir -p secrets
printf '<password>' > secrets/db_password.txt
printf '<root-password>' > secrets/db_root_password.txt
printf '<jwt-secret>' > secrets/jwt_secret.txt
./mvnw package
docker compose up -d --build
```

Trên PowerShell, tạo file bằng:

```powershell
New-Item -ItemType Directory -Force secrets
Set-Content -NoNewline -Encoding ascii secrets/db_password.txt '<password>'
Set-Content -NoNewline -Encoding ascii secrets/db_root_password.txt '<root-password>'
Set-Content -NoNewline -Encoding ascii secrets/jwt_secret.txt '<jwt-secret>'
```

API chạy profile `prod`, bảng được tạo từ [db/schema.sql](db/schema.sql) khi volume còn trống. Đổi entity thì sửa cả file này; với volume đã có, tự chạy `alter table` tương ứng, hoặc `docker compose down -v` nếu **bỏ được toàn bộ dữ liệu**.

DB `prod` tạo trước khi có bảng khóa `shedlock` thì ứng dụng dừng khi khởi động. Chạy [shedlock.sql](src/main/resources/shedlock.sql) một lần để thêm bảng; với Docker Compose:

```bash
docker compose cp src/main/resources/shedlock.sql db:/tmp/shedlock.sql
docker compose exec -e MYSQL_PWD=<password> db mysql -uminimarket_app minimarket -e "source /tmp/shedlock.sql"
```

Đổi mật khẩu: chạy lệnh sau, ghi mật khẩu mới vào `secrets/db_password.txt` rồi tạo lại container API.

```bash
docker compose exec -e MYSQL_PWD=<password> db mysql -uminimarket_app -e "alter user user() identified by '<new-password>'"
docker compose up -d --force-recreate --no-deps api
```

`prod` không có sẵn tài khoản. Tạo hash BCrypt cho mật khẩu của `ADMIN` đầu tiên, rồi mở `mysql` trong container:

```bash
docker run --rm httpd:2.4-alpine htpasswd -nbBC 10 admin '<admin-password>'
docker compose exec -e MYSQL_PWD=<password> db mysql -uminimarket_app minimarket
```

Chạy câu sau tại dấu nhắc `mysql>`, `<hash>` là phần sau `admin:` của lệnh đầu:

```sql
insert into app_user (username, password, role, enabled) values ('admin', '<hash>', 'ADMIN', 1);
```

`prod` cũng chưa có danh mục, mà sản phẩm nào cũng phải thuộc một danh mục. Tạo danh mục tại cùng dấu nhắc; thiếu câu `set names` thì tên tiếng Việt bị lưu sai mã:

```sql
set names utf8mb4;
insert into categories (name) values ('Thực phẩm'), ('Đồ sứ'), ('Điện máy');
```

DB `prod` tạo trước Bài 11 thì ứng dụng dừng vì thiếu cột và bảng: chạy câu sau rồi chạy ba câu `create table order_items`, `create table stock_movements`, `create table audit_logs` trong [db/schema.sql](db/schema.sql).

```sql
alter table orders add column created_at datetime(6) not null;
```

DB `prod` tạo trước Bài 10 thì ứng dụng dừng vì thiếu bảng `app_user`, `orders`: chạy hai câu `create table` tương ứng trong [db/schema.sql](db/schema.sql) một lần.

Kiểm tra ứng dụng: `curl http://localhost:8080/actuator/health` (không cần đăng nhập); `/actuator/info` cần tài khoản `ADMIN`.

Cảnh báo tồn thấp có hai công tắc riêng, dùng chung ngưỡng `minimarket.stock.low-threshold`:

| Tồn giảm do | Công tắc | Mặc định |
|---|---|---|
| Xuất kho, đặt hàng, lượt quét hằng ngày | `minimarket.notification.email-enabled` | `false`: ghi log; `true`: kênh email (hiện chỉ ghi log `[EMAIL]`) |
| `PUT /api/products/{id}` | `minimarket.low-stock.enabled` | `false`: không cảnh báo; `true`: ghi log |

Tồn kho được quét lúc 7h00 mỗi ngày, đổi lịch bằng `minimarket.stock.scan-cron`. Chạy nhiều instance chung CSDL thì mỗi lượt chỉ một instance quét, nhờ khóa trong bảng `shedlock`. Khóa được giữ ít nhất 5 phút, nên lịch dày hơn 5 phút sẽ bị bỏ lượt.

Đổi VAT, ngưỡng tồn kho và thời hạn token không cần build lại:

| Key | Mặc định | Biến môi trường |
|---|---|---|
| `minimarket.vat.food` | 0.05 | `MINIMARKET_VAT_FOOD` |
| `minimarket.vat.crockery` | 0.10 | `MINIMARKET_VAT_CROCKERY` |
| `minimarket.vat.electronics` | 0.10 | `MINIMARKET_VAT_ELECTRONICS` |
| `minimarket.stock.low-threshold` | 5 | `MINIMARKET_STOCK_LOWTHRESHOLD` |
| `minimarket.stock.highlight-threshold` | 20 | `MINIMARKET_STOCK_HIGHLIGHTTHRESHOLD` |
| `minimarket.jwt.ttl` | 30m | `MINIMARKET_JWT_TTL` |

VAT phải từ 0 đến 1, ngưỡng phải từ 0, thời hạn token từ 1 giây và phải ghi đơn vị (`1m`, `30m`); giá trị sai làm ứng dụng dừng khi khởi động.

Mỗi lần khởi động, profile `dev` nạp các mã còn thiếu của 25 sản phẩm mẫu (`TP001`–`TP009`, `SS001`–`SS008`, `DM001`–`DM008`), mã đang có được giữ nguyên. DB `dev` tạo trước Bài 12 vì vậy vẫn giữ tên và tồn cũ của `TP001`, `DM001`. Hai tài khoản `admin`/`Admin@123` (`ADMIN`) và `staff`/`Staff@123` (`STAFF`) cũng được tạo nếu chưa có, chỉ dùng cho `dev`. Để đưa về đúng dữ liệu ban đầu, dừng ứng dụng, chạy lệnh sau rồi làm lại bước 4. **Lệnh này xóa mọi dữ liệu trong DB `minimarket`.**

```bash
docker exec -e MYSQL_PWD=<password> minimarket-mysql mysql -uminimarket_app -e "drop database if exists minimarket; create database minimarket character set utf8mb4 collate utf8mb4_0900_ai_ci"
```

Câu SQL dùng để kiểm tra dữ liệu M2 nằm ở [docs/m2-evidence/mysql-queries.sql](docs/m2-evidence/mysql-queries.sql), ảnh kết quả ở [docs/m2-evidence/images/](docs/m2-evidence/images/).

Test mặc định chạy trên H2 in-memory. Để chạy cùng bộ test trên MySQL, trỏ tới một DB test riêng (`TEST_DB_DDL_AUTO=create` nên bảng của DB đó bị xóa và tạo lại):

```bash
docker exec -e MYSQL_PWD=<root-password> minimarket-mysql mysql -uroot -e "create database minimarket_test; grant all privileges on minimarket_test.* to 'minimarket_app'@'%'"
TEST_DB_URL=jdbc:mysql://localhost:3306/minimarket_test TEST_DB_USERNAME=minimarket_app TEST_DB_PASSWORD=<password> TEST_DB_DDL_AUTO=create ./mvnw verify
```

## API

| Phương thức và URI | Thành công | Lỗi |
|---|---|---|
| `GET /api/products?type=&q=&page=&size=&sort=` | 200, `content` + `page` | 400 |
| `GET /api/products/{id}` | 200 + `ETag`; 304 khi `If-None-Match` còn khớp | 404 |
| `POST /api/products` | 201 + `Location` + `ETag` | 400, 409 trùng mã, 415 |
| `PUT /api/products/{id}` | 200 + `ETag` mới | 400, 404, 409 đổi mã hoặc đổi loại, 412 `If-Match` đã cũ, 415, 428 thiếu `If-Match` |
| `DELETE /api/products/{id}` | 204 | 404, 409 đang được tham chiếu, 412 `If-Match` đã cũ |
| `GET /api/categories/{id}/products?page=&size=&sort=` | 200, `content` + `page` | 400, 404 |
| `GET /api/reports/low-stock?threshold=&page=&size=&sort=` | 200, `content` + `page` | 400 |
| `POST /api/stock-movements` | 200, tồn trước và sau | 400 (cả số hóa đơn không hợp lệ), 404 không có sản phẩm, 409 thiếu tồn, 415 |
| `GET /api/reports/vat` | 200, tiền VAT của hàng tồn: `byType` theo loại, `total` | |
| `POST /api/orders` | 201 + `Location`, đơn vừa tạo | 400, 404 không có sản phẩm, 409 thiếu tồn, 415 |
| `GET /api/orders/{id}` | 200, `id`, `createdBy`, `createdAt`, `items`, `vat`, `total` | 403 đơn của người khác, 404 |
| `POST /api/auth/login` | 200, `accessToken`, `tokenType`, `expiresIn` (giây) | 400, 401 sai tài khoản, 415 |
| `GET /api/me` | 200, `username` và `authorities` (chỉ gồm `ROLE_*`) của người đang đăng nhập | |

Mỗi request đăng nhập bằng một trong hai cách, sai quyền trả 403:

- **HTTP Basic:** `curl -u admin:Admin@123 http://localhost:8080/api/me`. Thiếu hoặc sai trả 401 kèm hai header `WWW-Authenticate`: `Basic` và `Bearer`.
- **JWT:** gửi `{"username":"staff","password":"Staff@123"}` tới `POST /api/auth/login`, rồi gửi `Authorization: Bearer <accessToken>`. Token sai hoặc hết hạn trả 401 kèm `WWW-Authenticate: Bearer error="invalid_token"`. Các đường dẫn công khai (`/api/auth/login`, `/actuator/health`) bỏ qua token gửi kèm, nên token cũ không chặn việc đăng nhập lại.

Token giữ quyền lúc đăng nhập: đổi quyền hoặc khóa tài khoản chỉ có tác dụng khi token hết hạn. Đổi `JWT_SECRET` làm mọi token đang dùng mất hiệu lực. Chưa giới hạn số lần đăng nhập sai, nên cần chặn ở proxy trước khi mở `prod` ra ngoài.

| Request | Không đăng nhập | STAFF | ADMIN |
|---|---|---|---|
| `GET /api/products/**`, `GET /api/categories/**` | 401 | Có | Có |
| `POST`, `PUT`, `DELETE /api/products/**` | 401 | 403 | Có |
| `/api/stock-movements` | 401 | Có | Có |
| `POST /api/orders` | 401 | Có | Có |
| `GET /api/orders/{id}` | 401 | Chỉ đơn mình tạo | Có |
| `/api/reports/**`, `/actuator/info` | 401 | 403 | Có |
| `GET /admin/products` | 302 tới `/login` | Có | Có |
| `/admin/**` còn lại; phương thức ghi phải kèm CSRF token, thiếu trả 403 | 302 tới `/login`; phương thức ghi: `/login?expired` | 403 | Có |
| `GET /css/**`, `/login`, `/access-denied`; `GET /logout` chỉ chuyển về danh sách, đăng xuất bằng nút trên trang | Có | Có | Có |
| `/actuator/health`, `POST /api/auth/login`, `/.well-known/oauth-protected-resource` (Spring Security tự thêm) | Có | Có | Có |
| URL không có trong bảng, `/api/categories/**` và `POST /api/auth/login` gọi bằng phương thức khác (kể cả `HEAD /api/categories/**`) | 401 | 403 | 403 |

- Phương thức không có trong bảng ở đường dẫn khác theo luật của đường dẫn: `/api/products/**` cần `ADMIN` (kể cả `HEAD`); `/api/stock-movements`, `/api/orders/**`, `/api/reports/**`, `/api/me` kiểm quyền như đường dẫn đó rồi mới tới Spring MVC (`HEAD` xử lý như `GET`, phương thức lạ trả 405).
- 401 và 403 của API là `ProblemDetail`, có `instance` và `timestamp` như các lỗi khác.
- `ADMIN` có mọi quyền của `STAFF` (`RoleHierarchy`), nên quy tắc chung chỉ khai `STAFF`.
- Có ba chuỗi bảo mật, dùng chuỗi đầu tiên khớp đường dẫn: trang quản trị, `/api/**`, rồi phần còn lại (`/actuator/**`, URL lạ). Hai chuỗi sau cùng cách đăng nhập.
- `/admin/**` đăng nhập bằng form tại `/login`, có session và CSRF; chưa đăng nhập thì chuyển hướng 302, sai quyền hoặc thiếu CSRF token thì hiện trang `access-denied` với status 403. Session này không dùng được cho `/api/**`, và `/api/**` không bao giờ chuyển hướng. Phiên đã hết mà gửi form thì về `/login?expired`, dữ liệu vừa nhập không được lưu.
- Frontend khác nguồn phải có trong `minimarket.cors.allowed-origins` (`dev`: `http://localhost:5173`; `prod`: mặc định không cho nguồn nào, đặt bằng `MINIMARKET_CORS_ALLOWEDORIGINS`). CORS chỉ chặn JavaScript trong trình duyệt, không thay cho đăng nhập.
- API không tạo session và tắt CSRF. Trình duyệt vẫn có thể tự gửi lại tài khoản Basic đã nhập, nhưng trang khác nguồn không ghi được dữ liệu: `PUT`, `DELETE` và `POST` với `Content-Type: application/json` phải qua preflight CORS, còn `POST` từ form HTML bị trả 415. Endpoint `POST` mới phải nhận body JSON để giữ được điều này.

- `page` từ 0; `size` mặc định 20, từ 1 đến 100; giá trị sai trả 400; `sort` chỉ nhận `code`, `name`, `price`, `quantity`.
- `FOOD` bắt buộc có `expDate`; `POST`, `PUT` thiếu trả 400. Thực phẩm lưu từ trước mà chưa có hạn dùng vẫn đọc, nhập, xuất kho được, nhưng phải bổ sung ngày khi sửa. Tìm bằng `select code from products where type = 'FOOD' and exp_date is null`.
- `PUT` bắt buộc gửi `If-Match` bằng `ETag` đã đọc; `DELETE` không bắt buộc, có gửi thì được kiểm.
- `ETag` của sản phẩm đổi khi sản phẩm hoặc mức VAT của loại hàng đổi.
- `/api/reports/low-stock` trả hàng có tồn nhỏ hơn `threshold` (từ 0), không gửi thì dùng `minimarket.stock.low-threshold`; tồn ít nhất xếp trước.
- Lỗi trả `application/problem+json`; lỗi 400 nêu tên tham số hoặc trường sai trong `detail`, nhiều lỗi nối bằng `; `. Lỗi validation có thêm `errors`: tên trường hoặc tham số → câu lỗi; JSON sai cú pháp hoặc sai kiểu dữ liệu thì không có.
- Mọi lỗi này có `timestamp`. Ba loại lỗi có `type` riêng để client phân nhánh: `https://api.minimarket.example/problems/` + `product-not-found`, `insufficient-stock` hoặc `validation`.
- Mọi câu lỗi của `/api/**` theo header `Accept-Language`: `en` trả tiếng Anh, còn lại hoặc không gửi trả tiếng Việt (`spring.web.locale`).
- `POST /api/stock-movements` nhận `{"type":"IN"|"OUT","productId":<id>,"quantity":<số dương>}`. Thiếu tồn trả 409 kèm `productCode`, `requested`, `available`, tồn không đổi. Phiếu được lưu vào bảng `stock_movements` cùng transaction với tồn kho, kèm người gọi và giờ tạo. Mỗi dòng của đơn hàng cũng tạo một phiếu `OUT` trong cùng transaction.
- Phiếu nhập có thể gửi thêm `supplierInvoiceNo` (tối đa 50 ký tự, không có ký tự xuống dòng). Số để trống hoặc bắt đầu bằng `ERR` trả 400, không lưu phiếu và không đổi tồn. Phiếu xuất bỏ qua trường này.
- Sản phẩm đã có phiếu nhập, xuất hoặc đơn hàng thì `DELETE` trả 409.

- `POST /api/orders` nhận `{"items":[{"productCode":"TP001","quantity":5}]}`, từ 1 đến 100 dòng. Các dòng cùng mã được gộp thành một dòng trước khi kiểm tồn, nên lỗi thiếu hàng nêu tổng số lượng yêu cầu và tồn thật. Thiếu hàng ở bất kỳ dòng nào thì hủy cả đơn (409), tồn kho không đổi. Dòng hàng được xử lý và trả về theo thứ tự mã; `price` là giá lúc đặt; `vat` của từng dòng tính theo mức thuế lúc đặt, làm tròn `HALF_UP` tới đồng; `total` đã gồm VAT.
- Đơn bị hủy vì thiếu hàng được ghi vào bảng `audit_logs` (`ORDER_FAILED`) bằng transaction riêng, nên bản ghi vẫn còn khi đơn rollback.
- Lúc ghi bản đó, một request giữ hai kết nối CSDL. Vì vậy `spring.datasource.hikari.maximum-pool-size` (25) phải lớn hơn `server.tomcat.threads.max` (20); tăng số luồng thì tăng cả pool.
- Hai người đặt cùng một sản phẩm thì người sau chờ người trước xong rồi mới kiểm tồn. Request thua khi CSDL phát hiện deadlock nhận 409 và có thể gửi lại.

## Trang quản trị

Mở `http://localhost:8080/admin/products`, đăng nhập bằng `admin` hoặc `staff`.

- Danh sách xếp theo mã, 10 dòng mỗi trang, tìm theo tên hoặc mã bằng `keyword`. `page` từ 0, giá trị sai trả 400.
- `ADMIN` thêm và sửa sản phẩm tại `/admin/products/new`, `/admin/products/{id}/edit`. Dữ liệu sai thì hiện lại form kèm lỗi ở từng ô và giữ nguyên dữ liệu đã nhập; lưu xong thì chuyển về danh sách.
- Thực phẩm phải có hạn dùng, cùng luật với REST API. Không đổi được mã và loại của sản phẩm đã có.
- Form sửa mang `version` lúc mở. Sản phẩm đã đổi sau đó (kể cả tồn kho) thì không lưu, form báo lỗi kèm liên kết mở lại với dữ liệu mới nhất.
- Nhà cung cấp chọn trên form, chỉ áp dụng cho thực phẩm và có thể để trống.
- `ADMIN` xóa sản phẩm ngay trên danh sách. Sản phẩm đã có phiếu kho hoặc đơn hàng thì được giữ lại kèm câu báo.
- Ô tồn được tô đỏ khi tồn dưới `minimarket.stock.highlight-threshold` (20). Mốc này báo sớm trên trang; báo cáo và cảnh báo tồn thấp dùng `minimarket.stock.low-threshold` (5). Muốn hai nơi giống nhau thì đặt cùng một số.
- Trang quản trị dùng tiếng Việt, đổi bằng `?lang=en` hoặc `?lang=vi`; lựa chọn lưu trong cookie `lang` một năm nên còn sau khi đăng xuất. Thêm câu mới thì thêm vào cả `messages.properties` và `messages_en.properties`.
- Lỗi 400, 404, 405, 500 của trang hiện bằng HTML (`templates/error.html`), lỗi 403 hiện `templates/access-denied.html`, lỗi của `/api/**` vẫn là `ProblemDetail`.

### Ảnh chụp

Chụp ngày 31/12/2026 trên ứng dụng chạy thật: profile `dev`, MySQL 8.4, dữ liệu mẫu.

**Danh sách, đăng nhập bằng `admin`**

![Danh sách sản phẩm của ADMIN](docs/m5-evidence/images/02-list-admin.png)

**Danh sách, đăng nhập bằng `staff`: không có nút Thêm, Sửa, Xóa**

![Danh sách sản phẩm của STAFF](docs/m5-evidence/images/04-list-staff.png)

**Form thiếu dữ liệu: lỗi ở từng ô, giữ nguyên giá trị đã nhập**

![Form thêm sản phẩm có lỗi](docs/m5-evidence/images/03-form-errors.png)

**Lưu form cũ sau khi người khác đã sửa cùng sản phẩm**

![Form báo sản phẩm vừa được người khác cập nhật](docs/m5-evidence/images/06-stale-form.png)

Ảnh khác: [trang đăng nhập](docs/m5-evidence/images/01-login.png), [từ chối truy cập](docs/m5-evidence/images/05-access-denied.png), [danh sách tiếng Anh](docs/m5-evidence/images/07-list-english.png).

## Kết quả test

`./mvnw clean verify` ngày 31/12/2026, JDK 21, H2: **551 test, 0 lỗi, BUILD SUCCESS**. Cùng bộ test trên MySQL 8.4: 551 test, 0 lỗi.

| Loại test | Số lớp | Số test | Kiểm tra |
|---|---|---|---|
| MockMvc trên toàn ứng dụng (`@SpringBootTest`) | 19 | 355 | HTTP, phân quyền, CSRF, trang quản trị, dữ liệu sau request |
| Service và cấu hình (`@SpringBootTest`) | 20 | 89 | Transaction, rollback, truy cập đồng thời, cảnh báo, profile |
| Slice controller (`@WebMvcTest`) | 4 | 32 | Validation và lỗi `ProblemDetail`, không cần CSDL |
| Slice repository (`@DataJpaTest`) | 1 | 10 | Truy vấn và phân trang |
| JUnit không khởi động cả ứng dụng | 13 | 65 | Entity, aspect, cấu hình, câu thông báo |
| **Tổng** | **57** | **551** | |

Bộ Postman trong [docs/postman/](docs/postman/) chạy trên ứng dụng thật: 52 request, 86 kiểm tra, 0 lỗi.

### Độ phủ test

`./mvnw clean verify` tạo báo cáo JaCoCo tại `target/site/jacoco/index.html`. Số liệu đo cùng lần chạy H2 ở trên:

| Phần | Dòng | Nhánh |
|---|---|---|
| `service` | 96,5% (327/339) | 93,8% (60/64) |
| `web` (REST API) | 100% (52/52) | 100% (6/6) |
| `web.admin` (trang quản trị) | 97,1% (133/137) | 66,7% (8/12) |
| `entity` | 97,1% (233/240) | 92,0% (46/50) |
| `config` | 97,9% (139/142) | 93,3% (14/15) |
| `exception` | 96,7% (146/151) | 91,3% (21/23) |
| `aspect` | 95,2% (59/62) | 100% (6/6) |
| **Toàn dự án** | **96,9% (1199/1237)** | **92,2% (190/206)** |

Độ phủ chỉ cho biết dòng nào đã chạy qua, không chứng minh kết quả đúng, nên build không đặt ngưỡng tối thiểu. Báo cáo cũng không tính template Thymeleaf.

## Điểm còn tồn đọng

**Chức năng**

- Chưa có API hay trang để quản lý danh mục, nhà cung cấp và tài khoản. Ở `prod` phải thêm bằng SQL.
- Kênh cảnh báo email mới chỉ ghi log, chưa gửi thật.
- `stockOutBatch` (xuất kho theo lô) chưa mở endpoint: có thể deadlock với đơn hàng và chưa gộp các dòng cùng sản phẩm.

**Bảo mật**

- Chưa giới hạn số lần đăng nhập sai.
- Token JWT giữ quyền cũ tới khi hết hạn (30 phút), kể cả khi tài khoản đã bị khóa.

**Vận hành và test**

- Đổi bảng ở `prod` phải tự chạy SQL, chưa dùng công cụ migration.
- Chưa có CI. Test trên MySQL phải chạy tay.
- Giao diện mới được test qua HTML trả về, chưa có test tự động trên trình duyệt.

## Bài học rút ra

- **Code mẫu chỉ là điểm bắt đầu.** Nhiều lỗi ở PR đầu do chép nguyên mẫu của slide. Ở Bài 12, mẫu có hai chuỗi bảo mật để `/actuator/info` nằm ngoài mọi bộ lọc.
- **Dữ liệu nằm ở CSDL thì phải bảo vệ ở CSDL.** `synchronized` chỉ đúng trong một tiến trình. Dự án đổi sang `UPDATE` có điều kiện, khóa dòng và `@Version`.
- **Gửi thông báo sau khi commit.** Gửi trong transaction thì đơn bị hủy vẫn phát cảnh báo.
- **Test phải đỏ trên code cũ.** Một test luôn xanh không chứng minh được bản sửa. Với lỗi đồng thời, test cần đi qua proxy của Spring như khi chạy thật.
- **Ẩn nút không phải là phân quyền.** Quyền phải kiểm ở server, vì request có thể gửi bằng công cụ khác.
- **Thiếu cấu hình thì dừng ngay.** Mặc định rơi về `dev` từng có thể làm server chạy dữ liệu mẫu trên CSDL thật.
- **Chạy thử từ môi trường trống.** Dựng Docker Compose với volume mới mới lộ ra `prod` thiếu danh mục và tên tiếng Việt bị lưu sai mã, dù toàn bộ test đều đạt.

## Hợp tác với AI

Ghi lại các gợi ý AI đã chấp nhận/từ chối (kèm lý do và cách kiểm chứng) tại đây hoặc trong mô tả PR của từng milestone.

### Milestone M1 — Bài 2 (AOP)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Dựng `StockLoggingAspect`, `ExecutionTimeAspect` | `@Around` ghi thời gian trong `finally`, không bắt ngoại lệ; `serviceLayer()` = `within(...service..*)` | Chấp nhận | Ghi được cả khi lỗi, ngoại lệ vẫn tới bên gọi | `AspectBehaviorTest`; chạy `AopDemo`, thử `Thread.sleep(150)` thấy WARN "CHẬM", advice `void` gây NPE |
| Thể hiện self-invocation | `exportBatch` gọi `this.exportStock`; test đếm lời gọi bằng aspect đếm | Chấp nhận | Quan sát được bằng dữ liệu, không so khớp chuỗi log | `selfInvocationInExportBatchSkipsStockAdvice`, `selfInvocationInExportBatchIsNotAudited` |
| `AuditAspect` ghi tồn trước/sau | `@Around` + `@annotation(audited) && args(code, qty)`, chỉ bắt `RuntimeException` rồi ném lại | Chấp nhận | Không nuốt ngoại lệ; service hiện chưa có checked exception | `AuditAspectTest` (3 bản ghi đúng thứ tự); đổi `@Retention` thành `CLASS` thì `AuditLog` rỗng |
| Tách demo cho từng bài tập | `AopDemo` mỗi bài một context riêng | Chấp nhận | Fixture độc lập nên số liệu khớp đề (TP001 còn 2, SS001 còn 60) | Chạy `AopDemo` |
| Sai tên `returning` | Slide nêu: khởi động lỗi `IllegalArgumentException` | Từ chối mô tả của slide | Thực tế ở Spring 7 / aspectjweaver 1.9.25.1: ứng dụng vẫn khởi động, advice lặng lẽ không chạy (kể cả khi thêm `argNames`) | Thử trên bản sao; cần đối chiếu docs.spring.io |
| Thứ tự aspect, cấu hình XML | `@Order(1)` Audit, `@Order(2)` ExecutionTime; `aop-monitor.xml` dùng `and` | Chấp nhận | Thời gian đo không gồm phần audit | Đảo `@Order` thấy AUDIT in trước; `&&` không escape gây `XmlBeanDefinitionStoreException` |

### Milestone M2 — Bài 3 (Spring Data Commons)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Khai báo `countByType(ProductType)` để thấy enum không phải field của entity | Đề nêu: khai báo xong ứng dụng không khởi động, `PropertyReferenceException: No property 'type' found for type 'Product'` | Từ chối mô tả của đề, giữ ý chính (enum `type` không dùng được để lọc trong derived query) | Thực tế ở Spring Data JPA 4.1.1 / Hibernate 7: ứng dụng vẫn khởi động (`getType()` được coi là thuộc tính); lỗi chỉ xảy ra khi gọi: `BadJpqlGrammarException: Could not resolve attribute 'type'`. Lỗi sai tên thuộc tính thật (`findByNam`) vẫn dừng context lúc khởi động như đề nêu | `DerivedQueryStartupTest.enumTypeIsNotEntityAttribute` và `misspelledPropertyStopsContext`; cần đối chiếu docs.spring.io |
| Lọc sản phẩm theo loại hàng | `@Query("select p from Product p where type(p) = :type")` nhận lớp con; `ProductService.listByType` đổi `ProductType` sang `Food`/`Crockery`/`Electronics` | Chấp nhận | Không thêm field `type` vào entity (trùng cột phân biệt Hibernate quản lý); dùng đúng cơ chế kế thừa | `ProductServiceTest` (FOOD size 2: 5 phần tử, 3 trang, trang cuối 1 phần tử, giá giảm dần, không trùng); log SQL có `where type=?` |
| Dựng H2 cho lab Spring thuần | `DataLabConfig` theo mẫu của đề, H2 theo BOM | Chấp nhận có chỉnh: ghim H2 2.3.232, thêm `generateUniqueName(true)` | H2 2.4.240 báo `Check constraint invalid` khi insert nếu kết nối tạo bảng đã đóng (Boot không gặp vì pool giữ kết nối); tên DB chung làm context đóng trước drop bảng của context khác | Tái hiện riêng trên H2 2.4.240 (lỗi) và 2.3.232 (chạy được); `mvn clean verify` 27/27 pass |

### Milestone M2 — Bài 4 (Spring Data JPA)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Chuyển `DataLabConfig` sang MySQL 8 | `MysqlDataSource` đọc `DB_*` từ biến môi trường, `hbm2ddl.auto=update` | Chấp nhận | Không để mật khẩu trong repo, app dùng `minimarket_app` thay vì root | `DataLabApp` chạy trên MySQL 8.4.13 Docker, có khóa ngoại |
| Test không phụ thuộc MySQL | `TestDataLabConfig`: H2 mặc định, có `TEST_DB_URL` thì dùng MySQL test | Chấp nhận có chỉnh | `create-drop` làm context này xóa bảng của context khác dùng chung DB, nên MySQL dùng `create` | 84/84 pass trên H2 và trên MySQL |
| Loại `DataLabConfig` khỏi scan của `AppConfig` | `excludeFilters`, truyền config dữ liệu tường minh | Chấp nhận | Ghi đè bean theo thứ tự quét không ổn định, test AOP nối nhầm MySQL | `AspectBehaviorTest`, `AuditAspectTest` pass |
| So sánh chiến lược kế thừa | Giữ `SINGLE_TABLE`, thử `JOINED` trên DB phụ | Chấp nhận | Không ảnh hưởng DB chính | `JOINED` sinh bảng con và `left join`; quay lại thì DB chính vẫn 12 sản phẩm |
| `vatRate()`/`vatAmount()` | Hằng số trong lớp con theo slide | Chấp nhận tạm, Bài 8 thay bằng `VatProperties` | Rule yêu cầu đọc từ cấu hình (Bài 8), làm tròn từng dòng theo Java Core: `HALF_UP` đến đồng | `ReportServiceTest` |
| Quan hệ Category/Supplier/Product | `@ManyToOne(LAZY)`, `mappedBy`, `@ManyToMany`, `addProduct` | Chấp nhận | Phía sở hữu là `Product.category` | `JpaMappingTest`; xóa danh mục còn hàng ném `DataIntegrityViolationException`, vẫn 12 sản phẩm |
| `@Query`, native, `@Modifying` | `search`, `findLowStockNative` (có `countQuery`), `increasePrice` (`clearAutomatically`) | Chấp nhận | Đọc lại giá không dính cache cũ | `increasePrice` trả 3 dòng, giá +10%, log một câu `update` |
| Chặn giá ≤ 0 khi tăng hàng loạt | AI tự phát hiện khi review: `percent <= -100` | Chấp nhận | Bulk update bỏ qua kiểm tra trong entity | `increasePriceRejectsNonPositiveResultingPrice` |
| Báo cáo tồn kho bằng projection | `ProductSummary`, `CategoryStockReport` (constructor expression) | Chấp nhận | Giảm cột tải, `count`/`sum` trả `Long` | SQL chỉ 4 cột; 3 dòng khớp `group by` chạy trong MySQL |
| Phát hiện và sửa N+1 | JOIN FETCH, `@EntityGraph`, DTO, batch fetching | Chấp nhận | Batch đặt theo session, không đặt chung để giữ mốc "trước khi sửa" | `NPlusOneTest`: sản phẩm 4 → 1; danh mục 4 → 1 (join fetch) hoặc 2 (batch) |
| Thông báo lỗi và cảnh báo theo slide | `Executing an update/delete query`; `HHH90003004` khi fetch collection kèm `Pageable` | Từ chối chi tiết, giữ ý chính | Hibernate 7.4.5: thông báo là `No active transaction for update or delete query`, phân trang nằm trong SQL, không có cảnh báo | Hai test tương ứng; cần đối chiếu docs khi nâng phiên bản |

### Milestone M3 — Bài 5 (REST)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Chuyển project sang Boot | Bỏ `DataLabConfig` và các lớp demo, cấu hình chuyển sang `application-dev.yml`, `application-test.yml` | Chấp nhận | Tránh trùng `DataSource`/`EntityManagerFactory` | `MiniMarketApiApplicationTest`; test M2 vẫn pass |
| Mã trạng thái cho lỗi nghiệp vụ | Service ném `NotFoundException`/`ConflictException`, `GlobalExceptionHandler` chọn 404/409 | Chấp nhận | Service không phụ thuộc HTTP; khác slide (`ResponseStatusException`) | `ProductApiTest`, `CategoryApiTest` |
| Tạo trùng mã đồng thời | UNIQUE constraint; `GlobalExceptionHandler` trả 409 khi vi phạm UNIQUE hoặc khóa ngoại, lỗi ghi DB khác trả 500 | Chấp nhận có chỉnh | `existsByCode` không chặn được hai request cùng lúc | `concurrentCreatesWithSameCodeKeepOneProduct`; fail khi bỏ handler |
| Tìm theo `q` | Dùng `locate` thay `like`, tìm cả tên và mã | Chấp nhận có chỉnh | Spec yêu cầu tên/mã; `%` và `_` không bị hiểu là ký tự đại diện. Chỉnh: khi không lọc `type` thì dùng derived query | `listWithoutMatchReturnsEmptyArray` |
| Phân trang an toàn | `PagedModel`, `max-page-size` 100, whitelist `sort` ở service, xếp thêm theo `id` | Chấp nhận | Spec cần tìm cả theo mã nên mở rộng method của slide thành `findByNameContainingIgnoreCaseOrCodeContainingIgnoreCase` | `ProductApiTest`: 2 câu SQL mỗi trang, `sort` lạ trả 400 |
| Test controller và ETag | `@WebMvcTest` + `@MockitoBean`; `ShallowEtagHeaderFilter` | Chấp nhận có chỉnh | Kiểm hợp đồng HTTP không cần DB; tiết kiệm băng thông. Chỉnh: chi tiết sản phẩm dùng `ETag` theo phiên bản | `ProductControllerTest`; `etagIsReusedUntilProductChanges` |
| Chống `PUT` đè tồn kho | `@Version`, `ETag` theo phiên bản, `If-Match` cũ trả 412, thiếu trả 428 | Chấp nhận | Client giữ số cũ không ghi đè được số tồn vừa thay đổi | `staleIfMatchDoesNotOverwriteStock` fail trên code cũ; `mvn clean verify` 162/162 trên H2, cùng bộ test pass trên MySQL 8.4 |

### Milestone M3 — Bài 6 (Spring Boot)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bật Actuator | Mở `health`, `info` chỉ ở profile `dev`; `beans`, `conditions`, `mappings` bật tạm bằng tham số dòng lệnh | Chấp nhận | Không để lộ thông tin nội bộ, không phải nhớ tắt trong file cấu hình | `ActuatorDevTest`, `ActuatorDefaultTest` |
| Kiểm chứng component scan | Chuyển controller và lớp main sang package khác trên bản sao của project | Chấp nhận | Không làm hỏng code đang chạy | `GET /api/products/{id}` đổi từ 200 sang 404, health vẫn UP |
| Cảnh báo tồn thấp khi sửa sản phẩm | `ProductService.update` phát event, gọi `LowStockNotifier.check` sau commit thay vì gọi trực tiếp | Chấp nhận | Không cảnh báo khi update bị rollback | `QuantityChangeAlertTest`; fail khi đổi sang `@EventListener` |
| Nạp dữ liệu mẫu | Đổi `DevDataRunner` thành `SampleDataLoader`, không thêm loader thứ hai | Chấp nhận, Bài 8 đổi thành `DevDataSeeder` | Chỉ một cơ chế seed | `DevDataSeederTest` |
| Kiểm chứng tắt êm | `SlowController` chỉ có trên bản sao | Chấp nhận | Không thêm endpoint ngoài đặc tả | Ctrl+C khi request đang chạy, timeout 20s và 3s |

### Milestone M3 — Bài 7 (Annotations)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bài 1: tiêm hai `StockAlertNotifier` vào `InventoryService` | Gọi notifier trong `@TransactionalEventListener`, không gọi trong `exportStock` | Chấp nhận | Rollback thì không gửi cảnh báo | `LowStockAlertTest`; bỏ `@Primary` thì ứng dụng dừng với `required a single bean, but 2 were found` |
| Bài 2: thống nhất `GET /api/products` | `@ModelAttribute ProductFilter` cho `type`, `q`; `page`, `size` là `@RequestParam` có ràng buộc; giới hạn 100 chỉ còn ở service | Chấp nhận | `Pageable` tự đổi `page=-1` thành trang 0 nên client không biết mình gửi sai | `ProductApiTest`: `page=-1`, `size=0`, `page=abc` trả 200 trên code cũ, 400 sau khi sửa |
| Bài 3: bổ sung ca biên validation | Áp cùng ràng buộc `page`, `size` cho `GET /api/categories/{id}/products`; thêm ca `name` dài 101 ký tự và kiểm service không bị gọi khi request sai | Chấp nhận | Hai endpoint danh sách phải cùng một quy tắc | `CategoryApiTest`, `ProductControllerErrorTest.invalidRequestDoesNotReachService`, `ProductApiTest.nameLongerThan100Returns400` |
| Bài 4: slice test cho repository | Chuyển `ProductRepositoryTest` sang `@DataJpaTest`, giữ DB của profile `test` bằng `Replace.NONE` | Chấp nhận | Mặc định `@DataJpaTest` tự thay DB nên sẽ bỏ qua `TEST_DB_URL` | Log `ProductControllerTest` không có `HikariPool`; xóa `@Valid` thì ca giá âm thất bại |
| Bài 5: chọn notifier theo cấu hình, quét tồn kho | `NotificationConfig` với `@ConditionalOnProperty` thay `@Primary`/`@Qualifier` của Bài 1; `@Async` cho kênh email; tắt lịch quét trong profile `test` | Chấp nhận | Mỗi lần chạy chỉ có một notifier; lịch 7h00 không chen vào lúc chạy test | `NotificationConfigTest`, `LowStockAlertTest`; chạy với cron 10 giây thấy quét ở `scheduling-1`, email ở `task-1` |

### Milestone M3 — Bài 8 (Application Properties)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bài 1: chuẩn hóa `application.yml` | Mở `health`, `info` ở cấu hình chung; chi tiết `health` và nội dung `info` chỉ có ở `dev` | Chấp nhận | Đề yêu cầu mở ở mọi profile, vẫn không lộ thông tin DB | `ActuatorDefaultTest`; chạy với `--server.port=9090` thấy `Tomcat started on port 9090` |
| Bài 2: gom VAT và ngưỡng tồn kho | `VatProperties`, `StockProperties` trong `config`; xóa `vatRate()`, `vatAmount()` khỏi entity | Chấp nhận có chỉnh | Ngưỡng chỉ chỉnh ở `minimarket.stock.low-threshold`; `LowStockProperties` của auto-configuration lấy lại giá trị này. Chuyển `NotificationConfig` sang package `notification` để `config` và `service` không phụ thuộc vòng | `ReportServiceTest`, `QuantityChangeAlertTest` đổi giá trị rồi kiểm mọi nơi dùng; `MINIMARKET_VAT_FOOD=1.5` thì ứng dụng dừng |
| Bài 2: `GET /api/reports/low-stock` | Phân trang, tối đa 100, xếp theo tồn tăng dần | Chấp nhận | Cùng quy tắc với các endpoint danh sách khác | `ReportApiTest` |
| Bài 3: tách profile `dev`, `test`, `prod` | `prod` lấy thông tin kết nối từ biến môi trường, `ddl-auto: validate` | Chấp nhận có chỉnh | Test trên MySQL dùng `TEST_DB_DDL_AUTO=create`: `create-drop` làm context đóng trước xóa bảng của context khác | `ProfileConfigTest`; chạy với `SPRING_PROFILES_ACTIVE=prod` |
| Bài 3: `DevDataSeeder` | Đề nêu nạp khi bảng rỗng | Chấp nhận có chỉnh | Nạp theo mã còn thiếu của `m2-12`: bảng rỗng ra đủ 12 mặt hàng, xóa `TP001` rồi khởi động lại thì có lại. Thay cho `SampleDataLoader` để chỉ có một cơ chế seed | `DevDataSeederTest` |
| Bài 3: profile mặc định | Đề nêu `spring.profiles.default: dev` | Từ chối sau review PR #4 | Quên đặt profile trên server thì ứng dụng chạy `dev` trên DB thật. `dev` chỉ còn là mặc định của `spring-boot:run`, khai trong `pom.xml` và nhường `SPRING_PROFILES_ACTIVE` | `ProfileConfigTest`; `java -jar` thiếu profile dừng ngay, `spring-boot:run` in `The following 1 profile is active: "dev"` |
| Bài 4: chạy MySQL và API bằng Docker | `compose.yml` cấp mật khẩu qua Docker secret, `prod` đọc bằng `configtree` | Chấp nhận có chỉnh | `prod` chỉ `validate` nên cần `db/schema.sql` tạo bảng cho volume mới | Chạy từ volume trống: health `UP`; đổi mật khẩu MySQL, sửa file secret, khởi động lại thấy `HikariPool-1 - Start completed` |
| Bài 4: mở endpoint `env` | Chỉ mở ở `dev`, giữ mặc định che giá trị | Chấp nhận | Kiểm được nguồn của cấu hình mà không lộ mật khẩu | `ActuatorDevTest.envMasksPassword`; ở `prod` trả 404 |
| Bài 5: profile group | Tách `prod` thành `prod-db`, `prod-log` | Chấp nhận | Đổi cấu hình log không đụng tới cấu hình CSDL | `ProfileConfigTest`; log in `The following 3 profiles are active: "prod", "prod-db", "prod-log"` |
| Bài 5: metadata cấu hình | `spring-boot-configuration-processor` trong `annotationProcessorPaths` | Chấp nhận | IDE gợi ý khóa `minimarket.*`, không thêm thư viện vào jar | `target/classes/META-INF/spring-configuration-metadata.json` có `minimarket.vat.food`; `StockPropertiesTest` |
| Review PR #4: lượt quét chạy ở mọi instance | ShedLock 7.13.0 với `JdbcTemplateLockProvider`, giờ của CSDL | Chấp nhận | Khóa nằm trong CSDL nên đúng khi chạy nhiều instance; thiếu bảng khóa thì ứng dụng dừng | `LowStockAlertTest.scanIsSkippedWhileLockIsHeld`, `SchedulingConfigTest`; chạy 2 instance `prod` chung CSDL, cron 15 giây: tổng cộng 1 lượt quét |
| Review PR #4: câu lỗi 400 | Khai `problemDetail.<exception>` và mã ràng buộc trong `messages.properties` | Chấp nhận | Không cần thêm handler; client biết trường nào sai | `ProductApiTest`, `CategoryApiTest`, `ReportApiTest` kiểm `$.detail` |

### Milestone M4 — Bài 9 (Handle Exception)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bài 1: `ProductNotFoundException` | Kế thừa `NotFoundException` (gốc `RuntimeException`), nội dung nằm trong `messages.properties`; `delete` giữ câu `DELETE` rồi kiểm số dòng thay cho `orElseThrow` | Chấp nhận có chỉnh | Một chỗ định nghĩa câu lỗi; xóa bằng một câu lệnh nên không có khoảng hở giữa đọc và xóa | `ProductApiTest.unknownIdReturns404`, `ProductControllerErrorTest` |
| Bài 2: trường `errors` | `ValidationExceptionHandler` riêng, xếp trước handler của Boot | Chấp nhận, Bài 4 thay thế | Khi chưa kế thừa `ResponseEntityExceptionHandler`, gộp vào `GlobalExceptionHandler` thì fallback `Exception` biến lỗi 400, 415 của Spring MVC thành 500 | `ProductApiTest`, `StockMovementControllerTest` |
| Bài 2: `size` lớn hơn 100 | Trả 400 ở mọi endpoint danh sách | Chấp nhận | Đề yêu cầu; client biết mình gửi sai thay vì nhận thiếu dòng | `ProductApiTest`, `CategoryApiTest`, `ReportApiTest` |
| Bài 3: `POST /api/stock-movements` | `StockMovementService` tìm mã theo `id` rồi gọi `InventoryService` theo mã | Chấp nhận có chỉnh | Tìm mã và trừ tồn là hai transaction: sản phẩm bị xóa rồi tạo lại cùng mã ở giữa thì trừ nhầm. Đổi sang một câu `UPDATE` theo `id`, vẫn gọi qua proxy nên transaction và audit vẫn chạy | `StockMovementApiTest` |
| Bài 3: nhập vượt giới hạn `int` | Thêm điều kiện vào câu `UPDATE`, trả 409 | Chấp nhận | CSDL từ chối số quá lớn, client nhận 500 dù lỗi do số lượng gửi lên | `StockMovementApiTest.importingBeyondMaximumReturns409AndKeepsStock` |
| Review Bài 3: `AuditLog` trong bộ nhớ | Chỉ giữ 1000 bản ghi mới nhất, log vẫn ghi đủ | Chấp nhận | Từ khi có endpoint xuất kho, danh sách không giới hạn sẽ làm đầy bộ nhớ | `AuditLogTest` |
| Bài 4: kế thừa `ResponseEntityExceptionHandler` | `GlobalExceptionHandler` kế thừa và ghi đè hai handler validation; thêm `ProblemDetailAdvice` cho request chưa tới controller | Chấp nhận có chỉnh | Handler của Boot tự tắt khi có lớp kế thừa. `GlobalExceptionHandler` chỉ nhận lỗi của `@RestController` nên URL lạ 404 và sai method 405 sẽ mất `ProblemDetail` nếu thiếu `ProblemDetailAdvice` | `ProductApiTest`: `unknownUrlReturns404Problem`, `wrongMethodReturns405WithAllow` |
| Bài 4: `timestamp` cho mọi lỗi | Đặt ở một `ResponseBodyAdvice` thay vì từng handler | Chấp nhận | Handler mới không thể quên | `assertProblem` trong `ProductApiTest`, `StockMovementApiTest` |
| Bài 4: `messages_en.properties` | Thêm `spring.web.locale: vi`; audit và log luôn dùng tiếng Việt | Chấp nhận có chỉnh | Không có mặc định thì request thiếu `Accept-Language` nhận ngôn ngữ của máy chủ, và nội dung audit đổi theo client | `StockMovementApiTest`, `ErrorMessageResolverTest` |
| Bài 5: `ProductControllerErrorTest` | Chuyển các test lỗi đang có trong `ProductControllerTest` sang đây rồi bổ sung; lỗi 409 thiếu hàng test ở `StockMovementControllerTest` (đề gọi là `InventoryController`) | Chấp nhận có chỉnh | Không lặp test ở hai file; `spring-boot-starter-webmvc-test` đã có từ Bài 7 | Xóa handler của `ProductNotFoundException` thì test 404 đỏ |
| Review PR #5: `title` 404 viết cứng, `detail` nối bằng `, and `, câu lỗi đổi theo từng request | Lấy `title` từ `messages.properties`, nối bằng `; `, sắp lỗi theo trường rồi theo mã ràng buộc | Chấp nhận có chỉnh | Thêm cả `detail` 404 bản tiếng Anh, nếu không client `en` nhận `title` tiếng Anh và `detail` tiếng Việt | `ProductApiTest.fieldBreakingTwoConstraintsAlwaysHasSameError` chạy 20 lần, đỏ trên code cũ |

### Milestone M4 — Bài 10 (Security)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bài 1: tài khoản mẫu | Thêm vào `DevDataSeeder`, tạo theo từng `username` còn thiếu | Chấp nhận có chỉnh | Đề nêu một `CommandLineRunner` riêng; repo chỉ giữ một cơ chế seed. Kiểm từng tài khoản nên bảng đã có `admin` vẫn được bổ sung `staff` | `DevDataSeederTest.seedAddsMissingUsersAndKeepsChangedPassword` |
| Bài 1: `GET /api/me` | Trả DTO `CurrentUserResponse` thay cho `Map` chứa `GrantedAuthority` | Chấp nhận | Không lộ cấu trúc của Spring Security. Security 7 tự thêm `FACTOR_*` theo cách đăng nhập, phần này được lọc bỏ sau review PR #6 | `SecurityApiTest` |
| Bài 2: URL ngoài ma trận | `anyRequest().denyAll()`; riêng `/actuator/**` cho `ADMIN` | Chấp nhận có chỉnh | Cấu hình mẫu chặn luôn `/actuator/info` đang dùng. Không khai `/api/suppliers`, `/api/users` vì chưa có endpoint | `SecurityApiTest.roleMatrix` |
| Bài 2: `GET /api/reports/vat` | `ReportService.vatReport` cộng `vatOf` của từng sản phẩm theo loại | Chấp nhận có chỉnh | Đề đặt trong `InventoryService`; phép tính và làm tròn VAT đã nằm ở `ReportService` | `ReportApiTest.vatIsTotalledByType` |
| Bài 2: tắt CSRF | Tắt cho API, ghi lý do ở mục API | Chấp nhận | `STATELESS` không đủ để bỏ CSRF vì trình duyệt nhớ tài khoản Basic; phần chặn là preflight CORS và 415 | `ProductApiTest.wrongContentTypeReturns415` |
| Bài 3: `createdBy` của đơn hàng | Tạo `Order` tối thiểu và `GET /api/orders/{id}`, chưa làm đặt hàng | Chấp nhận có chỉnh | Đề giả định `Order` đã có; cấu trúc đơn chưa được chốt và đặt hàng thuộc Bài 11 | `OrderApiTest` |
| Bài 3: `@PreAuthorize` cho báo cáo VAT | Đặt ở `ReportService.vatReport`; test mở URL bằng một `SecurityFilterChain` ưu tiên cao hơn | Chấp nhận | Kiểm được lớp service từ chối mà không phải sửa tạm code | `ReportMethodSecurityTest`; đỏ khi xóa `@PreAuthorize` hoặc handler `AccessDeniedException` |
| Bài 3: CORS | Nguồn đọc từ cấu hình; thêm `If-Match`, `If-None-Match`, cho đọc `ETag`, `Location` | Chấp nhận có chỉnh | Mẫu của slide thiếu các header này nên frontend không `PUT` được sản phẩm | `SecurityApiTest`: `preflightFromAdminFrontendIsAllowedWithoutLogin`, `frontendCanReadEtag` |
| Tự review Bài 10: DB lỗi lúc đăng nhập | `AuthenticationServiceException` trả 500 và ghi log ERROR (HTTP Basic trả `ProblemDetail`); chỉ sai tài khoản mới trả 401 | Chấp nhận | Trước đó mất kết nối DB cũng trả 401, client tưởng sai mật khẩu | `LoginOutageTest` |
| Tự review Bài 10: `Accept` không hỗ trợ | Khai `produces` JSON cho `POST`, `PUT` | Chấp nhận | Trước đó dữ liệu đã ghi rồi mới trả 406, client gửi lại sẽ trừ kho hai lần | `unsupportedAcceptIsRejectedBeforeStockChanges`, `unsupportedAcceptIsRejectedBeforeWriting` |
| Bài 4: thay HTTP Basic bằng JWT | Giữ HTTP Basic, thêm Bearer trong cùng `SecurityFilterChain` | Chấp nhận có chỉnh | Đề ghi "thay", nhưng yêu cầu A2 là thêm JWT mà không phá HTTP Basic | `JwtApiTest`, `SecurityApiTest` |
| Bài 4: token hết hạn | `JwtTimestampValidator(Duration.ZERO)` | Chấp nhận có chỉnh | Mặc định cho lệch 60 giây nên token 1 phút dùng được gần 2 phút | `JwtApiTest.tokenIsRejectedRightAfterExpiry` |
| Bài 4: claim `roles` | Chỉ lấy quyền có tiền tố `ROLE_` | Chấp nhận có chỉnh | Security 7 thêm `FACTOR_PASSWORD`; mẫu của slide đưa cả giá trị này vào token | `JwtApiTest.loginReturnsTokenWithRoleAndExpiry` |
| Bài 4: `JWT_SECRET` | Thiếu hoặc ngắn hơn 32 byte thì dừng khi khởi động, câu lỗi không in khóa | Chấp nhận | Không có khóa mặc định trong repo; khóa ngắn chỉ lộ lỗi lúc đăng nhập | `JwtPropertiesTest` |
| Bài 5: `ProblemDetailSecurityHandler` | Để `BearerTokenAuthenticationEntryPoint` ghi header rồi mới ghi body | Chấp nhận có chỉnh | Mẫu của slide luôn ghi `WWW-Authenticate: Bearer` nên mất `error="invalid_token"` | `JwtApiTest.changedPayloadOrSignatureIsRejected`, `ProductSecurityTest` |
| Bài 5: `RoleHierarchy` | Không khai `MethodSecurityExpressionHandler` như slide | Chấp nhận có chỉnh | Spring Security 7 tự dùng bean `RoleHierarchy` cho method security | `ProductSecurityTest.adminFollowsMatrix`; bỏ bean `RoleHierarchy` thì đỏ |
| Bài 5: `/admin/**` | Thêm chain riêng dùng form login và CSRF, chưa có trang | Chấp nhận | Đề yêu cầu kiểm API không bị chuyển hướng và `/admin/**` giữ CSRF; trang thuộc Bài 12 | `AdminFormLoginTest`; đảo thứ tự hai chain thì đỏ |
| Tự review Bài 5: DB lỗi lúc đăng nhập bằng form | Ném tiếp `AuthenticationServiceException`, trả 500 thay vì "Invalid credentials" | Chấp nhận | Cùng lỗi đã sửa cho HTTP Basic và JWT | `LoginOutageTest`, `AdminFormLoginTest.wrongPasswordShowsErrorOnForm` |
| Review PR #5: lỗi 400 thiếu `errors` | `InvalidFieldException` mang tên trường cho `sort`, `page` quá lớn, ngày, `categoryId`, `supplierId` | Chấp nhận | Client dựa vào `errors` để báo đúng ô nhập sai | `ProductApiTest`: `invalidParameterIsNamedInDetail`, `invalidBodyValueNamesField` |
| Review PR #6: token cũ chặn đăng nhập lại | `BearerTokenResolver` bỏ qua token ở đường dẫn công khai, dùng chung matcher với `permitAll` | Chấp nhận | Frontend tự gắn token vào mọi request vẫn đăng nhập lại được | `JwtApiTest.oldTokenDoesNotBlockPublicEndpoints`, đỏ trên code cũ |
| Review PR #6: `/api/me` khác nhau theo cách đăng nhập | Chỉ trả `ROLE_*`, dùng chung `AuthService.roleAuthorities` với token | Chấp nhận | Client nhận cùng một JSON với HTTP Basic và JWT | `SecurityApiTest.meReturnsLoggedInUser`, `JwtApiTest.meReturnsSameAuthoritiesAsBasicLogin` |

### Milestone M4 — Bài 11 (Transaction Management)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bài 1: trừ tồn khi đặt hàng | `Product.decreaseStock` như đề, đọc sản phẩm bằng `findByCodeForUpdate` (`PESSIMISTIC_WRITE`) | Chấp nhận có chỉnh | Mẫu của slide đọc rồi mới kiểm tồn nên hai đơn cùng lúc va nhau. Khóa nằm ở CSDL nên đúng khi chạy nhiều instance | `OrderServiceTest.secondOrderWaitsAndSeesStockLeftByFirst`; bỏ `@Lock` thì đỏ |
| Bài 1: đơn nhiều dòng | Khóa sản phẩm theo thứ tự mã | Chấp nhận | Hai đơn có cùng sản phẩm nhưng ngược thứ tự sẽ deadlock | `ordersWithItemsInOppositeOrderDoNotDeadlock`; bỏ sắp xếp thì đỏ |
| Bài 1: cảnh báo tồn thấp | Phát `LowStockEvent` như khi xuất kho, gửi sau commit, mỗi sản phẩm một lần | Chấp nhận | Đơn bị hủy thì không được gửi cảnh báo | `lowStockAlertIsSentOncePerProduct`, `rolledBackOrderSendsNoAlert` |
| Đơn hàng và phiếu xuất | Mỗi dòng của đơn lưu một `StockMovement` loại `OUT` | Chấp nhận | Thiếu phiếu thì cộng trừ phiếu nhập, xuất không khớp tồn kho | `OrderApiTest.eachItemCreatesOutMovement` |
| Tổng tiền đơn hàng | Gồm VAT, lưu tiền VAT ở từng dòng, dùng chung phép làm tròn với báo cáo VAT | Chấp nhận | Đổi mức thuế trong cấu hình không làm đổi đơn cũ | `OrderApiTest.orderReducesStockAndCanBeReadBack` |
| Bài 2: hóa đơn không hợp lệ | `InvalidInvoiceException` là checked exception, khai `rollbackFor` | Chấp nhận | Thiếu `rollbackFor` thì API trả 400 nhưng phiếu và tồn kho vẫn được ghi | `StockMovementInvoiceTest.invalidInvoiceRollsBackMovementAndStock`; bỏ `rollbackFor` thì đỏ |
| Bài 2: audit khi hóa đơn lỗi | `AuditAspect`, `StockLoggingAspect` bắt `Exception` thay vì `RuntimeException` | Chấp nhận | Bài 2 AOP chỉ có unchecked exception; giữ nguyên thì lần nhập lỗi không có audit | `invalidInvoiceRollsBackMovementAndStock` kiểm bản ghi `FAILED` |
| Bài 2: nhập, xuất theo `id` | `stockIn`, `stockOut` thay cho `importStock(id)`, `exportStock(id)`; khóa dòng sản phẩm như khi đặt hàng | Chấp nhận | Không giữ hai cách nhập, xuất cùng làm một việc | `StockMovementConcurrencyTest`; bỏ `@Lock` thì đỏ |
| Bài 3: `stockOutBatch` gọi `this.stockOut` | Đặt `@Transactional` lên `stockOutBatch` | Chấp nhận | Lời gọi `this` không qua proxy nên `@Transactional` của `stockOut` không chạy. Theo mẫu của slide, dòng đầu đã lưu phiếu mà dòng sau lỗi; ở đây lệnh khóa dòng báo `No active transaction`. Chưa mở endpoint cho lô: audit của từng dòng không chạy, và lô khóa sản phẩm theo `id` còn đơn hàng khóa theo mã nên có thể deadlock (một bên rollback, nhận 409). Lô cũng chưa gộp các dòng cùng sản phẩm như đơn hàng | `StockOutBatchTest`; bỏ `@Transactional` thì đỏ |
| Bài 3: báo cáo tồn thấp | `InventoryReportService` có `@Transactional(readOnly = true)` ở lớp, thêm `threshold`, giữ phân trang | Chấp nhận có chỉnh | Slide trả cả danh sách; mọi endpoint danh sách của dự án đều phân trang | `ReportApiTest.lowStockUsesRequestedThreshold` |
| Bài 4: nhật ký đơn thất bại | `AuditLogService.record` với `REQUIRES_NEW`, gọi trong `placeOrder` rồi ném lại lỗi | Chấp nhận | `REQUIRED` thì bản ghi bị rollback cùng đơn | `AuditLogServiceTest`; đổi về `REQUIRED` thì đỏ |
| Bài 4: `LoyaltyService.addPoints` luôn lỗi | Để trong code test, không đưa vào `placeOrder` thật | Chấp nhận có chỉnh | Nuốt lỗi của transaction chung vẫn làm mọi đơn hợp lệ thất bại với `UnexpectedRollbackException` | `AuditLogServiceTest.swallowedLoyaltyErrorStillRollsBackOrder` |
| Bài 4: `REQUIRES_NEW` cần thêm kết nối | Giới hạn 20 luồng, pool 25 | Chấp nhận | Pool mặc định 10: gửi 40 đơn thiếu hàng cùng lúc thì 29 đơn trả 500 sau 30–50 giây. Sau khi sửa, 180 đơn đều trả 409 và có đủ bản ghi | `ProfileConfigTest.connectionPoolIsLargerThanRequestThreads`; chạy thử trên MySQL 8.4 |
| Bài 5: bằng chứng transaction | Hai transaction phối hợp bằng latch, barrier; bảng kịch bản và so sánh ở [docs/transaction-evidence.md](docs/transaction-evidence.md) | Chấp nhận | Kết quả không phụ thuộc may rủi của luồng | `TransactionIsolationTest`, `OptimisticLockingTest`; bỏ `@Version` thì đỏ |
| Bài 5: `title` của lỗi 409 | `Concurrent update` khi client gửi `Accept-Language: en`, mặc định là tiếng Việt | Chấp nhận có chỉnh | Slide viết cứng tiếng Anh; review PR #5 yêu cầu `title` và `detail` cùng ngôn ngữ | `ConcurrentUpdateApiTest` |
| Bài 5: `version` | Giữ `long` thay vì `Long` như đề | Chấp nhận có chỉnh | Cột `version` là `not null`, dòng mới bắt đầu từ 0 | `OptimisticLockingTest.savingStaleProductIsRejected` |
| Review PR #7: đơn có nhiều dòng cùng mã | Gộp số lượng theo mã trước khi khóa | Chấp nhận có chỉnh | Kiểm từng dòng thì lỗi 409 và `audit_logs` ghi sai tồn. Reviewer đề xuất `Integer::sum`; đổi sang `long` vì tổng nhiều dòng có thể tràn `int` thành số dương nhỏ | `OrderApiTest.repeatedProductIsMergedIntoOneItem`, `repeatedProductIsCheckedByTotalQuantity`, đỏ trên code cũ |

### Milestone M5 — Bài 12 (Thymeleaf)

| Mục tiêu nhờ AI | Gợi ý của AI | Quyết định | Lý do | Kiểm chứng |
|---|---|---|---|---|
| Bài 1: dữ liệu mẫu | Mở rộng `DevDataSeeder` thành 25 sản phẩm, TP001 tồn 50, DM001 tồn 10 | Chấp nhận | Đề cần ít nhất 25 sản phẩm; vẫn một cơ chế seed | `DevDataSeederTest` |
| Bài 1: phân trang | Nhận `keyword`, `page`; cố định 10 dòng và xếp theo mã thay cho `Pageable` | Chấp nhận có chỉnh | `Pageable` cho client chọn `size`, `sort` tùy ý và đổi `page=-1` thành trang 0 | `AdminProductListTest.invalidPageReturns400` |
| Bài 1: quyền xem | Chỉ mở `GET /admin/products` cho STAFF, phần còn lại của `/admin/**` cần ADMIN | Chấp nhận có chỉnh | Mẫu của slide mở `/admin/products/{id}`, khớp cả `/admin/products/new` | `AdminFormLoginTest` |
| Bài 2: `ProductForm` | Có đủ các trường riêng của từng loại hàng, chuẩn hóa mã trước khi validate | Chấp nhận có chỉnh | Mẫu của slide chỉ có hạn dùng, nên sửa sản phẩm sẽ xóa mất ngày sản xuất, nhà sản xuất, bảo hành | `AdminProductFormTest.editFormSubmittedUnchangedKeepsEveryField` |
| Bài 2: trùng mã | Dùng lỗi của `ProductService.create` và UNIQUE constraint thay cho gọi riêng `existsByCode` ở controller | Chấp nhận có chỉnh | Hai người thêm cùng mã cùng lúc vẫn thấy lỗi ở ô mã, không phải trang 500 | `codeTakenBetweenCheckAndInsertIsReportedOnField` |
| Bài 2: sửa đồng thời | Form mang `version`, dùng lại kiểm tra của `ProductService.update` | Chấp nhận | Form mở từ trước không ghi đè tồn kho vừa thay đổi | `staleFormDoesNotOverwriteNewerStock` |
| Bài 2: dữ liệu vào form | Không nhận dữ liệu từ header và tham số `id` | Chấp nhận | `@ModelAttribute` đọc cả header; `id` chỉ lấy từ đường dẫn | `requestHeaderAndIdParameterAreNotBound` |
| Bài 3: nút Xóa | Gọi `ProductService.delete`, sản phẩm đã có phiếu hoặc đơn thì về danh sách kèm câu báo | Chấp nhận có chỉnh | Không xử lý khóa ngoại thì người dùng nhận trang 500 | `AdminProductRoleTest.productWithMovementIsKeptAndReported` |
| Bài 3: phân quyền | Ẩn nút bằng `sec:authorize`, quyền thật vẫn ở `SecurityConfig` | Chấp nhận | Ẩn nút không chặn được request gửi bằng công cụ khác | `staffSeesNameButNoWriteControlsAndCannotDelete`, `adminDeletesOnlyWithCsrfToken` |
| Bài 4: chuỗi cho API | `securityMatcher("/api/**")` và thêm chuỗi thứ ba cho phần còn lại | Chấp nhận có chỉnh | Chỉ có hai chuỗi như slide thì `/actuator/info` và URL lạ không qua bộ lọc nào | `SecurityApiTest`, `ActuatorDefaultTest` |
| Bài 4: trang từ chối truy cập | `@RequestMapping` thay cho `@GetMapping` | Chấp nhận có chỉnh | Spring Security forward giữ nguyên method, `POST` bị từ chối sẽ ra 405 thay vì 403 | `AdminFormLoginTest.accessDeniedPageAnswersForwardedPost` |
| Bài 5: `LocaleResolver` | Cookie `lang` cho trang quản trị, `Accept-Language` cho `/api/**` | Chấp nhận có chỉnh | `SessionLocaleResolver` như slide làm API bỏ qua `Accept-Language` và mất lựa chọn khi hết phiên (review PR #9); interceptor cho mọi URL thì `/api/**?lang=en` tạo session | `AdminLanguageTest` |
| Bài 5: bản tiếng Anh | Dịch toàn bộ `messages.properties` | Chấp nhận có chỉnh | Dịch một phần thì một trang hoặc một lỗi trộn hai ngôn ngữ | `MessageBundleTest` |
| Bàn giao: độ phủ test | Thêm `jacoco-maven-plugin`, chỉ xuất báo cáo, không đặt ngưỡng | Chấp nhận | Cần số liệu để báo cáo; plugin chỉ chạy lúc build, không vào file jar | `mvnw clean verify`: 551 test, 96,9% dòng, 92,2% nhánh |
| Bàn giao: Docker Compose | Giữ `compose.yml`, bổ sung bước tạo danh mục kèm `set names utf8mb4` | Chấp nhận | Volume mới không có danh mục nên không thêm được sản phẩm; client `mysql` trong container không mặc định dùng UTF-8 | Chạy từ volume trống: health `UP`, tạo sản phẩm và đặt hàng trả 201, tồn 10 còn 7 sau khi khởi động lại API |
| Review PR #9: hạn dùng chỉ bắt buộc ở form | Chuyển luật vào `Food.updateFood`, bỏ `requireFoodExpiry` | Chấp nhận | Form và REST cho cùng kết quả mà Bài 2 vẫn đạt. Không bỏ hẳn luật vì đề yêu cầu báo "Thực phẩm phải có hạn dùng" | `ProductApiTest.updateCannotRemoveExpiryDate`, `ProductValidationTest.foodWithoutExpiryIsRejected`, đỏ trên code cũ |
| Review PR #9: mốc 20 viết cứng trong template | Thêm `StockProperties.highlightThreshold` | Chấp nhận có chỉnh | Không dùng chung ngưỡng 5: Bài 1 yêu cầu DM001 tồn 10 được tô đỏ | `StockHighlightTest`, đỏ trên code cũ |
| Review PR #9: form không có nhà cung cấp | Ô chọn lấy danh sách từ `SupplierService` | Chấp nhận | Nhập đủ thông tin thực phẩm trên form, lỗi hiện cạnh ô | `AdminProductFormTest.supplierIsChosenAndRemovedOnForm` |
| Review PR #9: hết phiên báo sai quyền | Chưa đăng nhập mà thiếu CSRF token thì về `/login?expired`, thay cho `invalidSessionUrl` | Chấp nhận có chỉnh | `invalidSessionUrl` làm `ADMIN` thiếu token nhận 302, trong khi Bài 3 yêu cầu 403 | `AdminFormLoginTest`: `formSentAfterSessionExpiredReturnsToLogin`, `adminWriteNeedsCsrfToken` |
| Review PR #9: ngôn ngữ mất theo phiên | `CookieLocaleResolver` kèm `setRejectInvalidCookies(false)` | Chấp nhận có chỉnh | Mặc định, cookie hỏng làm trang trả 500 tới khi cookie bị xóa | `AdminLanguageTest`: `languageOutlivesSession`, `damagedLanguageCookieIsIgnored` |

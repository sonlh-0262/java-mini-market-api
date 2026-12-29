# Bằng chứng transaction (A4)

Dữ liệu mỗi kịch bản: DM001 tồn 10, hai người cùng bán 6. Hai transaction thật được phối hợp bằng `CountDownLatch` hoặc `CyclicBarrier`, không dùng `Thread.sleep`. Các test chạy được trên H2 và MySQL 8.4 (đặt `TEST_DB_URL`, xem [README](../README.md)).

## 1. Kịch bản

| Kịch bản | Kết quả | Test |
|---|---|---|
| Ghi audit bằng `REQUIRED`, transaction ngoài rollback | Mất bản ghi audit | `AuditLogServiceTest.onlyRequiresNewSurvivesOuterRollback` |
| Ghi audit bằng `REQUIRES_NEW`, transaction ngoài rollback | Còn bản ghi audit, không có đơn hàng | `onlyRequiresNewSurvivesOuterRollback`, `failedOrderIsAuditedAlthoughItRollsBack` |
| Bắt và bỏ qua lỗi của một service dùng chung transaction (`REQUIRED`) | Transaction đã bị đánh dấu rollback-only: `UnexpectedRollbackException`, không có đơn hàng | `AuditLogServiceTest.swallowedLoyaltyErrorStillRollsBackOrder` |
| `READ_COMMITTED`: đọc hai lần, giữa hai lần có transaction khác commit tồn 4 | Đọc được 10 rồi 4 | `TransactionIsolationTest.secondReadDependsOnIsolation` |
| `REPEATABLE_READ`: cùng kịch bản | Đọc được 10 rồi 10 | `TransactionIsolationTest.secondReadDependsOnIsolation` |
| Lost update: cùng đọc 10, cùng ghi `10 - 6`, không kiểm phiên bản | Cả hai thành công, tồn còn 4 dù đã bán 12 | `TransactionIsolationTest.readThenWriteWithoutVersionLosesOneSale` |
| Hai transaction cùng bán, `Product` có `@Version` | Một bên bị từ chối, tồn còn 4, `version` tăng 1; audit của cả hai bên vẫn còn | `OptimisticLockingTest` |
| `PUT` sản phẩm trong lúc có người xuất kho | HTTP 409, tồn của lần xuất kho không bị đè | `ConcurrentUpdateApiTest` |

MySQL mặc định dùng `REPEATABLE_READ` và vẫn bị lost update ở kịch bản trên: mức cô lập này chỉ giữ kết quả đọc ổn định, không kiểm tra khi ghi.

Bỏ `@Version` khỏi `Product` thì `OptimisticLockingTest` và `ConcurrentUpdateApiTest` đều đỏ.

## 2. So sánh cách chống bán vượt tồn

| Cách | Khi xung đột | Hợp với | Mặt trái | Dùng ở đâu |
|---|---|---|---|---|
| `@Version` (optimistic) | Bên ghi sau nhận 409 | Ít xung đột, có người đọc rồi mới sửa | Client phải thử lại. Nhiều người cùng ghi thì có thể thua nhiều lần liên tiếp (starvation) | `PUT /api/products/{id}` |
| `UPDATE ... where quantity >= n` | Bên sau chờ câu `UPDATE` trước, rồi nhận 0 dòng nếu không đủ | Chỉ cần trừ một con số, tải cao | Không qua quy tắc trong entity, phải tự kiểm số dòng và tự tăng `version` | `importStock`, `exportStock` theo mã |
| `PESSIMISTIC_WRITE` | Bên sau chờ tới khi transaction trước kết thúc, rồi đọc tồn mới | Nhiều xung đột, một transaction ghi nhiều bảng | Giữ khóa và kết nối suốt transaction. Khóa nhiều dòng khác thứ tự thì deadlock | `placeOrder`, `stockIn`, `stockOut` |

Đặt hàng chọn `PESSIMISTIC_WRITE` vì:

- Đơn nhiều dòng phải lấy giá, trừ tồn, lưu đơn và phiếu xuất trong cùng transaction.
- Hàng bán chạy bị nhiều người đặt cùng lúc. Với `@Version`, đơn đến sau bị từ chối dù kho còn đủ; với khóa, đơn đó chỉ phải chờ.
- Deadlock được giảm bằng cách khóa theo thứ tự mã (`OrderServiceTest.ordersWithItemsInOppositeOrderDoNotDeadlock`). Nếu vẫn xảy ra thì một bên rollback và nhận 409.

Ứng dụng không tự thử lại: client nhận 409, đọc lại dữ liệu rồi quyết định.

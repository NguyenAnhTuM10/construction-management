# Spec: sửa nền và tách ba service

- Trạng thái: **bản nháp, chờ chủ dự án duyệt** · Ngày: 26/12/2026
- Đối chiếu với code ở commit `1fc6222` (nhánh `main`)
- Khi code và tài liệu này khác nhau thì sửa một trong hai cho khớp, không để lệch.

## 1. Mục tiêu

1. **Sửa cho đúng trước.** Tồn kho, công nợ, lương và phân quyền phải đúng trong một ứng dụng, có test chứng minh.
2. **Tách sau.** Một backend thành ba service Java theo mảng nghiệp vụ, nối bằng Kafka. Service dự báo Python giữ nguyên.
3. **Giao diện không phải viết lại.** Đường dẫn và dạng dữ liệu của API hiện tại được giữ, trừ các thay đổi ghi ở mục 9.

Về mặt kỹ thuật, một ứng dụng chia module là đủ cho quy mô hiện tại. Việc tách phục vụ mục tiêu học và CV; khi trình bày thì nói thẳng điều này.

**Không làm:** Eureka, Config Server, Kubernetes, máy chủ database riêng cho từng service, saga cho thanh toán, màn hình mới ngoài mục 9.

## 2. Hiện trạng cần sửa

"Đã chạy test" là đã xác nhận bằng test trên một bản sao. "Đọc code" là thấy trong code, chưa có test.

| # | Vấn đề | Ở đâu | Bằng chứng |
|---|---|---|---|
| H1 | Người lạ tự đăng ký được quyền ADMIN: `/auth/**` mở công khai và server nhận `roleName` do người gọi đưa lên | `AuthService.register` | Đã chạy test |
| H2 | Hai số tồn khác nhau: đơn hàng trừ `products.stock`, phiếu kho trừ `inventory_balances` rồi ghi đè `products.stock` | `OrderService.createOrder`, `InventoryBalanceService.syncProductStock` | Đã chạy test |
| H3 | Đặt hàng đọc tồn rồi mới ghi, không khóa, nên hai đơn cùng lúc bán vượt tồn | `OrderService.createOrder` | Mô phỏng trên MySQL |
| H4 | Hủy đơn qua `PATCH /orders/{id}/status` không trả hàng. Nút Hủy trong cửa sổ chi tiết đơn đi đường này; nút Hủy ở danh sách đi đường `/cancel` nên đúng | `OrderService.updateOrderStatus`, `OrderDetailModal.jsx` | Đã chạy test |
| H5 | Sửa đơn đổi `total` nhưng `remainingDebt` giữ số cũ | `OrderService.updateOrder` | Đã chạy test |
| H6 | Tạo đơn không làm tăng `customers.debt`, thanh toán lại trừ nó | `OrderService`, `PaymentService` | Đã chạy test |
| H7 | Báo cáo công nợ lấy **tổng tiền đã mua** làm "hạn mức nợ", nên cột vượt hạn mức vô nghĩa. Khách hàng chưa có trường hạn mức | `ReportService.getCustomerDebtReport`, `CustomerRepository` | Đọc code |
| H8 | Thưởng, phụ cấp, khấu trừ và thuế tính trên trình duyệt; server lưu số nhận được. Cấu hình KPI nằm trong `localStorage` | `SalaryFormModal.jsx`, `SalaryList.jsx` | Đọc code |
| H9 | Đơn hàng, sản phẩm, kho, nhà cung cấp, nhân viên, phòng ban không kiểm vai trò: ai đăng nhập cũng gọi được. Danh sách nhân viên trả cả lương và CCCD | Các controller tương ứng | Đọc code |
| H10 | Mã phiếu lấy số lớn nhất rồi cộng 1: hai phiếu cùng lúc trùng mã, và sau `PN999` thì hỏng vì so sánh theo chữ | `InventoryTransactionService.generateTransactionCode` | Đọc code |
| H11 | Hibernate tự sửa bảng (`ddl-auto: update`); `schema.sql` đã cũ và bị ghi lặp | `application.yaml` | Đọc code |
| H12 | Có khóa JWT mặc định trong repo, tài khoản mặc định luôn được tạo, CORS mở cho mọi nguồn | `application.yaml`, `DataInitializer`, `SecurityConfig` | Đọc code |
| H13 | Dự báo gọi HTTP (tối đa 60 giây) trong khi đang mở transaction | `ForecastService.runForecast` | Đọc code |
| H14 | Chuỗi dữ liệu dự báo dừng ở ngày xuất kho cuối, không kéo tới hôm nay. Mô hình đủ 3 lần chấm thì được dùng mãi | `data_preparation.py`, `forecast_service.py`, `ForecastService.getBestModelForProduct` | Đọc code |
| H15 | Chỉ có một test mặc định, chưa có CI | `backend/src/test` | Đọc code |

## 3. Quy tắc nghiệp vụ

### Kho

- **BR-K1.** Mỗi sản phẩm có `on_hand` (đang nằm trong kho) và `reserved` (đã giữ cho đơn). **Bán được = `on_hand − reserved`.** Trường `stock` trong API là số bán được.
- **BR-K2.** `on_hand` của sản phẩm luôn bằng tổng `on_hand` của các kho. Chỉ một lớp duy nhất được ghi các số này. Database chặn số âm và chặn `reserved > on_hand`.
- **BR-K3.** Giữ hàng bằng một câu lệnh có điều kiện, không đọc rồi ghi:

  ```sql
  UPDATE product_stock SET reserved = reserved + :qty
  WHERE product_id = :id AND on_hand - reserved >= :qty
  ```

  Đơn nhiều sản phẩm thì xử lý theo `product_id` tăng dần để hai đơn không khóa chéo nhau. Thiếu một món thì cả đơn không giữ được.
- **BR-K4.** Tạo đơn là giữ hàng. Sửa đơn (chỉ khi `PENDING`) là bỏ giữ cũ, giữ lại theo số mới. Hủy bằng **bất kỳ đường nào** cũng bỏ giữ.
- **BR-K5.** Hàng chỉ rời kho qua phiếu xuất. Phiếu xuất cho đơn chỉ hoàn thành được khi đơn `PROCESSING`, và giảm cả `on_hand` lẫn `reserved`. Một đơn được xuất bằng nhiều phiếu từ nhiều kho. Phiếu xuất lý do bán hàng phải gắn với đơn. Đơn đã xuất một phần thì không sửa dòng hàng hay hủy được, vì chưa có luồng trả hàng.
- **BR-K6.** Phiếu xuất không gắn đơn chỉ lấy được phần chưa bị giữ.
- **BR-K7.** Mọi thay đổi tồn ghi một dòng vào `stock_movements`, chỉ thêm, không sửa, có khóa nguồn duy nhất. Bảng này thay `inventory_audit_logs` (hiện không được dùng).
- **BR-K8.** Mã phiếu lấy từ bộ đếm có khóa theo loại, không dựa vào mã lớn nhất.

### Đơn hàng

Trạng thái đơn giữ nguyên. Thêm **trạng thái hàng** (`stockStatus`):

| `stockStatus` | Nghĩa | Đơn được làm gì |
|---|---|---|
| `WAITING` | Chờ kho trả lời (chỉ có từ giai đoạn 4) | Xem, sửa, hủy |
| `RESERVED` | Đã giữ đủ | Chuyển sang `CONFIRMED`, `PROCESSING` |
| `REJECTED` | Không đủ hàng, kèm danh sách món thiếu. Trước giai đoạn 4 chỉ có ở đơn cũ: đặt thiếu hàng thì bị từ chối, không lưu đơn | Sửa số lượng để thử lại, hoặc hủy |
| `ISSUED` | Đã xuất đủ | Chuyển sang `SHIPPING` |
| `RELEASED` | Đã bỏ giữ vì hủy đơn | Không |

- **BR-D1.** `PENDING → CONFIRMED` cần `RESERVED`. `PROCESSING → SHIPPING` cần `ISSUED`.
- **BR-D2.** Chỉ hủy được khi `PENDING` hoặc `CONFIRMED`.
- **BR-D3.** Mỗi dòng hàng lưu cả giá bán niêm yết lúc đặt và giá thực bán.

### Công nợ

- **BR-N1.** Mọi thay đổi nợ là một dòng trong `receivable_entries`: khách, đơn, loại, số tiền có dấu, khóa nguồn duy nhất. Chỉ thêm, không sửa.
- **BR-N2.** Nợ của khách = tổng các dòng. `customers.debt` là bản lưu sẵn, ghi trong cùng transaction.
- **BR-N3.** Nợ phát sinh khi đơn chuyển sang `CONFIRMED`; thanh toán làm giảm nợ. *(Câu hỏi 1)*
- **BR-N4.** Ghi thanh toán phải khóa đơn trước rồi mới kiểm số còn nợ. Hai lần thu cùng lúc không được vượt số nợ.
- **BR-N5.** Xóa thanh toán thành **hủy thanh toán**: giữ dòng cũ, thêm dòng đảo. API `DELETE /payments/{id}` giữ nguyên đường dẫn.
- **BR-N6.** Đơn đã thu tiền thì phải hủy thanh toán trước rồi mới hủy đơn. *(Câu hỏi 3)*
- **BR-N7.** Khách có thêm `creditLimit`, để trống là không giới hạn. Báo cáo công nợ dùng số này.

### Lương

- **BR-L1.** Server tính toàn bộ lương. Người dùng chỉ nhập ngày công, giờ tăng ca, điểm KPI, số lần đi muộn. Server bỏ qua mọi số tổng do trình duyệt gửi.
- **BR-L2.** Cấu hình lấy từ bảng `salary_configs` (đã có nhưng chưa dùng). Bảng lương lưu lại cấu hình đã áp dụng, để đổi cấu hình không làm đổi kỳ cũ.
- **BR-L3.** Doanh số tính hoa hồng lấy từ đơn hàng, không nhập tay. *(Câu hỏi 4)*
- **BR-L4.** Công thức giữ như giao diện đang tính. Ví dụ chuẩn dùng làm test:

| Đầu vào | Giá trị | Kết quả | Giá trị |
|---|---:|---|---:|
| Lương cơ bản | 22.000.000 | Lương theo ngày công | 20.000.000 |
| Ngày công chuẩn / thực tế | 22 / 20 | Thưởng KPI (10%) | 1.980.000 |
| Giờ tăng ca (hệ số 1,5) | 10 | Hoa hồng (1%) | 3.000.000 |
| Điểm KPI | 90 | Tăng ca | 1.875.000 |
| Doanh số | 300.000.000 | Phụ cấp (ăn trưa, đi lại) | 1.500.000 |
| Số lần đi muộn | 1 | Bảo hiểm (10,5%) / phạt | 2.310.000 / 100.000 |
| | | Thuế 10% phần vượt 11 triệu | 1.504.500 |
| | | **Thực lĩnh** | **24.440.500** |

Đây là công thức đơn giản hóa của dự án, không phải cách tính thuế và bảo hiểm theo luật.

### Phân quyền

- **BR-Q1.** Chỉ ADMIN tạo được tài khoản. `/auth/register` giữ đường dẫn nhưng cần quyền ADMIN.
- **BR-Q2.** Không có khai báo quyền thì bị từ chối. Bảng quyền:

| Nhóm API | ADMIN | SALE | ACCOUNTANT | WAREHOUSE *(câu hỏi 6)* |
|---|---|---|---|---|
| Đơn hàng | Tất cả | Xem, tạo, sửa, hủy | Xem | Xem |
| Khách hàng | Tất cả | Xem, tạo, sửa | Xem | Không |
| Sản phẩm, danh mục | Tất cả | Xem | Xem | Xem |
| Thanh toán | Tất cả | Xem theo đơn, theo khách | Xem, ghi nhận | Không |
| Kho, phiếu, nhà cung cấp | Tất cả | Xem tồn | Xem tồn | Tất cả |
| Nhân viên | Tất cả | Chỉ mã, tên, phòng ban | Xem đủ | Không |
| Lương | Tất cả | Không | Tất cả | Không |
| Báo cáo | Tất cả | Không | Xem | Báo cáo kho |
| Công việc | Tất cả | Việc của mình | Việc của mình | Việc của mình |

- **BR-Q3.** Ngoài môi trường dev, thiếu `JWT_SECRET` thì ứng dụng không khởi động. Tài khoản mặc định chỉ tạo ở dev. CORS đọc danh sách từ biến môi trường.

## 4. Kiến trúc đích

```mermaid
flowchart LR
  UI[Giao diện React] --> GW[Gateway]
  GW --> CORE[core-service<br/>bán hàng, tài chính, tài khoản]
  GW --> INV[inventory-service<br/>kho, mua hàng, dự báo]
  GW --> HR[hr-service<br/>nhân sự, lương, công việc]
  INV --> AI[ai-service<br/>Python]
  CORE <--> K{{Kafka}}
  INV <--> K
  HR <--> K
  CORE --- D1[(schema core)]
  INV --- D2[(schema inventory)]
  HR --- D3[(schema hr)]
```

| Service | Sở hữu bảng | Vì sao đứng riêng |
|---|---|---|
| **core** | users, roles, refresh_tokens, customers, categories, products, orders, order_items, payments, receivable_entries | Đơn, thanh toán và công nợ phải khớp trong **một transaction** nên không tách nhau |
| **inventory** | warehouses, suppliers, product_stock, inventory_balances, inventory_transactions, items, stock_reservations, stock_movements, forecast_predictions | Vòng đời riêng, dữ liệu dự báo lấy từ phiếu xuất |
| **hr** | departments, employees, tasks, salaries, salary_configs, employee_sales | Ít liên quan bán hàng, dữ liệu nhạy cảm |
| **gateway** | Không | Một địa chỉ cho giao diện, định tuyến và CORS |

- **Database:** một máy chủ MySQL, ba schema, ba tài khoản. Tài khoản của service này **không đọc được** schema của service kia.
- **Đăng nhập:** core ký token bằng khóa riêng (RS256), các service khác kiểm bằng khóa công khai. Token chứa `uid`, `role`, `employeeId`; hiện token chỉ có tên đăng nhập. Token sống 30 phút (hiện là 24 giờ), nên khóa tài khoản có hiệu lực ở mọi service sau tối đa 30 phút.
- **Repo:** một repo, Maven nhiều module: `services/core`, `services/inventory`, `services/hr`, `services/gateway`, `libs/events` (chỉ chứa định nghĩa sự kiện).

### Dữ liệu đang nối chéo thì xử lý thế nào

| Chỗ đang nối chéo | Sau khi tách |
|---|---|
| Đơn → nhân viên; doanh thu theo nhân viên | core giữ bản sao `employee_ref` (mã, tên, phòng ban, còn làm) |
| `GET /employees/without-account` | core trả lời, vì có `users` và `employee_ref` |
| Phiếu kho, dự báo → sản phẩm | inventory giữ bản sao `product_ref` (mã, tên, đơn vị) |
| Danh sách sản phẩm có số tồn | core giữ bản sao số bán được, **chỉ để hiển thị**; quyết định luôn ở inventory |
| Phiếu kho → đơn hàng, người tạo | Lưu mã đơn và tên đăng nhập, không khóa ngoại |
| Công việc → người giao | Lưu `uid` và tên đăng nhập |
| Lương → doanh số | hr cộng dồn từ sự kiện đơn hoàn thành vào `employee_sales` |
| `/reports/inventory/**` | Gateway chuyển sang inventory |
| `/dashboard/summary` | core gọi hai service kia, chờ tối đa 1 giây; lỗi thì dùng số gần nhất và ghi rõ phần nào đã cũ |

## 5. Sự kiện

Mọi sự kiện có: `eventId`, `type`, `schemaVersion`, `aggregateId`, `occurredAt`, `traceId`, `payload`.

| Topic (khóa) | Sự kiện | Bên gửi → bên nhận |
|---|---|---|
| `sales.orders` (mã đơn) | `OrderStockRequested` (dòng hàng, `reservationVersion`), `OrderReadyToIssue`, `OrderCancelled` | core → inventory |
| `sales.orders` (mã đơn) | `OrderCompleted` (nhân viên, tổng tiền, ngày) | core → hr |
| `inventory.orders` (mã đơn) | `StockReserved`, `StockRejected` (món thiếu), `StockIssued` | inventory → core |
| `inventory.levels` (mã sản phẩm) | `StockLevelChanged` (số bán được, số thứ tự) | inventory → core |
| `catalog.products` (mã sản phẩm) | `ProductChanged` | core → inventory |
| `hr.employees` (mã nhân viên) | `EmployeeChanged`, **không có lương và CCCD** | hr → core |

- **EV-1. Outbox.** Sự kiện ghi vào `outbox_events` trong cùng transaction với dữ liệu. Một tiến trình gửi lên Kafka, có xác nhận mới đánh dấu đã gửi. Không gọi Kafka trong transaction nghiệp vụ.
- **EV-2. Đúng thứ tự.** Mỗi service chỉ một tiến trình gửi hoạt động tại một thời điểm (khóa của MySQL). Đổi đơn phải khóa dòng đơn, để sự kiện của cùng một đơn ra đúng thứ tự.
- **EV-3. Nhận trùng.** Bên nhận ghi `eventId` vào `processed_events` trong cùng transaction với việc xử lý. Gặp lại thì bỏ qua.
- **EV-4. Trả lời cũ.** Mỗi lần đổi dòng hàng thì `reservationVersion` tăng 1. core bỏ qua trả lời có phiên bản cũ hoặc của đơn đã hủy.
- **EV-5. Lỗi.** Thử lại 5 lần, giãn dần, rồi chuyển sang topic `.dlt`. Có lệnh gửi lại từ `.dlt` và cảnh báo khi topic này có tin.

## 6. Luồng giữ hàng sau khi tách (saga duy nhất)

```mermaid
sequenceDiagram
  autonumber
  actor S as Nhân viên bán hàng
  participant C as core
  participant K as Kafka
  participant I as inventory
  S->>C: Tạo đơn
  C->>C: Lưu đơn PENDING, WAITING + outbox
  C-->>S: 201, "Đang giữ hàng"
  C->>K: OrderStockRequested (v1)
  K->>I: giữ hàng (BR-K3)
  alt Đủ hàng
    I->>K: StockReserved (v1)
    K->>C: RESERVED, cho phép xác nhận đơn
  else Thiếu hàng
    I->>K: StockRejected (v1, món thiếu)
    K->>C: REJECTED, sửa đơn hoặc hủy
  end
  Note over S,I: Hủy đơn: core gửi OrderCancelled, inventory bỏ giữ
```

Vì sao không gọi thẳng inventory bằng HTTP lúc tạo đơn: cách đó trả lời ngay nhưng kho tắt thì không bán được, và phải dọn các lần giữ hàng mà đơn không lưu thành công. Cách qua sự kiện đổi lại là người dùng chờ một chút để biết kết quả.

| Tình huống | Kết quả phải đạt |
|---|---|
| inventory tắt lúc tạo đơn | Đơn vẫn lưu, `WAITING`. Bật lại thì tự xử lý, không cần thao tác tay |
| Kafka tắt | Đơn vẫn lưu, sự kiện nằm trong outbox và được gửi khi Kafka chạy lại |
| core tắt ngay sau khi lưu đơn | Bật lại thì sự kiện vẫn được gửi |
| Cùng một sự kiện tới hai lần | Chỉ giữ hoặc trừ một lần |
| Hủy đơn khi kho chưa trả lời | Cuối cùng không còn giữ hàng, đơn vẫn `CANCELLED` |
| Sửa đơn khi kho chưa trả lời | Chỉ số lượng mới nhất được giữ |
| Tin hỏng | Vào `.dlt`, các đơn khác vẫn chạy |
| Đơn `WAITING` quá 2 phút | Giao diện báo "Kho chưa phản hồi"; hệ thống tự gửi lại yêu cầu |

## 7. Các giai đoạn và tiêu chí nghiệm thu

Xong giai đoạn trước mới sang giai đoạn sau. Mỗi dòng PR là một nhánh riêng. Nâng Spring Boot, trợ lý AI, deploy và **thứ tự chung của cả hai tài liệu** nằm ở [spec-nang-cap.md](spec-nang-cap.md), mục 6.

### Giai đoạn 1: sửa nền, vẫn một ứng dụng

| PR | Nội dung | Phụ thuộc |
|---|---|---|
| 1a | Phân quyền (BR-Q1…Q3), ẩn lương và CCCD | Không |
| 1b | Flyway thay `ddl-auto`, bỏ `schema.sql`, Testcontainers MySQL, GitHub Actions | Không |
| 1n | Nâng Spring Boot 3.5.7 lên 4.2 (spec-nang-cap, mục 2) | 1b |
| 1c | Tồn kho (BR-K1…K8), `stockStatus`, chuyển dữ liệu cũ | 1n |
| 1d | Công nợ (BR-N1…N7), sửa báo cáo công nợ | 1c |
| 1e | Lương tính ở server (BR-L1…L4) | 1n |
| 1f | Phân trang tùy chọn (`page`, `size`) cho đơn hàng, thanh toán, phiếu kho; đưa lời gọi AI ra ngoài transaction | 1n |

- **AC-1.1** Gọi `/auth/register` không có token hoặc bằng SALE thì bị từ chối; ADMIN tạo được tài khoản.
- **AC-1.2** Có test quét mọi API: từng vai trò nhận đúng kết quả theo bảng BR-Q2; API chưa khai báo quyền làm test hỏng.
- **AC-1.3** SALE gọi `GET /employees` không thấy lương, CCCD, địa chỉ.
- **AC-1.4** Chạy môi trường khác dev mà thiếu `JWT_SECRET` thì ứng dụng dừng và báo rõ lý do.
- **AC-1.5** Flyway dựng được database trống và nâng cấp được database hiện có mà không mất dữ liệu.
- **AC-1.6** Còn 100, hai đơn 60 cùng lúc: đúng một đơn thành công.
- **AC-1.7** Còn 100, 20 đơn mỗi đơn 10 cùng lúc: đúng 10 đơn thành công, bán được bằng 0. Lặp 20 lần đều đúng.
- **AC-1.8** 50 đơn cùng lúc, mỗi đơn hai món theo thứ tự ngược nhau: không đơn nào lỗi vì khóa chéo.
- **AC-1.9** Còn 100, đơn 80 đang giữ, nhập thêm 10: bán được là 30, không phải 110.
- **AC-1.10** Hủy đơn bằng cả hai API đều trả hàng, và chỉ trả một lần.
- **AC-1.11** Sau một chuỗi thao tác ngẫu nhiên, `on_hand` bằng tổng các kho và bằng tổng `stock_movements`.
- **AC-1.12** 100 phiếu tạo cùng lúc không trùng mã; phiếu sau `PN999` vẫn tạo được.
- **AC-1.13** Đơn 1.000.000 đã xác nhận, thu 300.000: đơn còn nợ 700.000, khách nợ 700.000. Hủy thanh toán thì về 1.000.000, lịch sử còn đủ ba dòng.
- **AC-1.14** Hai lần thu 700.000 cùng lúc cho đơn còn nợ 1.000.000: chỉ một lần được ghi.
- **AC-1.15** Sửa đơn `PENDING` từ 1.000.000 lên 5.000.000: số còn phải trả là 5.000.000.
- **AC-1.16** Ví dụ lương ở BR-L4 ra đúng từng số, kể cả khi request gửi kèm tổng thưởng giả.
- **AC-1.17** Gọi danh sách không có `page` thì dữ liệu trả về giống trước.
- **AC-1.18** Chạy ứng dụng, đi hết luồng: nhập hàng → tạo đơn → xác nhận → xuất kho → giao → thu tiền → báo cáo khớp.

### Giai đoạn 2: chia module trong một ứng dụng

Sắp lại package theo `identity`, `catalog`, `sales`, `finance`, `inventory`, `hr`, `report`, `shared`. Bỏ quan hệ JPA chéo giữa ba mảng sẽ tách, thay bằng mã và bản sao dữ liệu. Trong giai đoạn này sự kiện đi trong bộ nhớ.

- **AC-2.1** Test kiến trúc hỏng khi mảng này dùng entity hoặc repository của mảng kia.
- **AC-2.2** Không còn khóa ngoại nối giữa nhóm bảng core, inventory và hr.
- **AC-2.3** Toàn bộ test giai đoạn 1 vẫn qua, không sửa kết quả mong đợi.

### Giai đoạn 3: tách nhân sự

| PR | Nội dung |
|---|---|
| 3a | Maven nhiều module, gateway, token RS256 |
| 3b | Kafka, outbox, khung nhận sự kiện có chống trùng và `.dlt` |
| 3c | hr-service, chuyển dữ liệu giữ nguyên mã |
| 3d | Hoa hồng từ `OrderCompleted`, dashboard gộp |

- **AC-3.1** Tài khoản database của hr đọc bảng của core thì bị từ chối, và ngược lại.
- **AC-3.2** Tắt hr-service: vẫn tạo đơn, thu tiền, xuất kho được; dashboard ghi rõ phần nhân sự là số cũ.
- **AC-3.3** Gửi `OrderCompleted` ba lần: doanh số nhân viên chỉ cộng một lần.
- **AC-3.4** Tắt hr, hoàn thành 5 đơn, bật lại: doanh số đủ 5 đơn.
- **AC-3.5** Trước và sau khi chuyển: số dòng, tổng lương và mã không đổi.
- **AC-3.6** Tin trong Kafka không chứa lương hoặc CCCD.
- **AC-3.7** Giao diện chạy được mà chỉ đổi địa chỉ API.

### Giai đoạn 4: tách kho

| PR | Nội dung |
|---|---|
| 4a | inventory-service, `product_ref`, chuyển dữ liệu |
| 4b | Luồng giữ hàng qua sự kiện (mục 6) |
| 4c | Xuất kho, `StockIssued`, số bán được hiển thị ở core |
| 4d | Chuyển phần dự báo sang inventory |
| 4e | Test hỏng hóc và đo tải |

- **AC-4.1** Mọi dòng trong bảng tình huống ở mục 6 có một test tự động và đều đạt.
- **AC-4.2** AC-1.6 đến AC-1.12 vẫn đạt khi hai service chạy riêng. Lúc này "đơn thành công" nghĩa là đơn tới `RESERVED`, vì mọi đơn đều được lưu trước.
- **AC-4.3** Bật tắt inventory-service liên tục trong lúc tạo 200 đơn: sau khi hệ thống ổn định, không đơn nào kẹt `WAITING` và số giữ bằng tổng các đơn đang giữ.
- **AC-4.4** Có báo cáo đo tải: số đơn mỗi giây, thời gian từ tạo đơn đến khi biết kết quả (trung vị và p95), cấu hình máy, số lần chạy.

**Điểm dừng:** nếu AC-4.1 hoặc AC-4.3 không đạt, giữ kho trong core và dừng ở giai đoạn 3. Không đưa bản có thể sai tồn kho lên nhánh chính.

### Giai đoạn 5: AI đề xuất nhập hàng

Là phần T6 trong [spec-nang-cap.md](spec-nang-cap.md). Phải sửa H14 trước. Dữ liệu hiện nay là dữ liệu mẫu tự sinh, nên chưa công bố độ chính xác của dự báo.

## 8. Chuyển dữ liệu

- **Tồn kho (1c):** lấy `inventory_balances` làm gốc. Đơn `PENDING`, `CONFIRMED`, `PROCESSING` chưa có phiếu xuất hoàn thành thì tạo lượt giữ hàng. Sản phẩm nào không đủ hàng để giữ thì đưa vào danh sách cho ADMIN xử lý, **không tự sửa số**.
- **Đơn cũ đã giao mà không có phiếu xuất (1c):** hiện đơn đi tới `SHIPPING`, `COMPLETED` không cần phiếu xuất, nên `inventory_balances` có thể đang cao hơn thực tế. Liệt kê các đơn này để ADMIN quyết định tạo phiếu bù hoặc kiểm kê lại.
  - Tạo phiếu bù gắn đơn: hàng lấy từ phần chưa ai giữ, dù đơn không còn `PROCESSING`. Kiểm kê lại thì ADMIN ghi nhận "đã kiểm kê", không đổi số nào.
- **Phiếu xuất bán cũ không có mã đơn (1c):** giao diện cũ không gửi `orderId`, nên đơn đã xuất hàng vẫn bị coi là chưa xuất. Liệt kê các phiếu này để ADMIN gắn vào đúng đơn; gắn không đổi số trong kho, chỉ bỏ phần đơn đang giữ thừa.
- **Đơn cũ không đủ hàng để giữ (1c):** thành `REJECTED`; nhập thêm rồi giữ lại bằng `POST /orders/{id}/reserve`.
- **Công nợ (1d):** dựng `receivable_entries` từ đơn và thanh toán cũ, in bảng so sánh với `customers.debt` hiện tại.
- **Khi tách (3c, 4a):** tạm ngừng ghi, chép sang schema mới giữ nguyên mã, so số dòng và tổng tiền, rồi mới chuyển gateway. Bảng cũ đổi tên, xóa ở phiên bản sau.
- Trước mỗi lần chuyển phải sao lưu và thử khôi phục.

## 9. Thay đổi trên giao diện

1. Đơn hàng: hiện `stockStatus`, danh sách món thiếu, tự cập nhật khi đang chờ kho.
2. Giao diện đang cho mở form sửa cả đơn `CONFIRMED` nhưng server chỉ nhận `PENDING`: sửa giao diện theo server.
3. Kho: danh sách đơn chờ xuất, tạo phiếu từ đơn.
4. Lương: hiện số do server tính; màn cấu hình KPI lưu lên server.
5. Khách hàng: thêm hạn mức nợ.

## 10. Phần nên tự viết

Để giải thích được khi phỏng vấn, bốn phần sau nên tự tay viết, còn AI viết test và review:

1. Câu lệnh giữ hàng và test hai đơn cùng lúc (1c).
2. Sổ công nợ (1d).
3. Outbox và bên nhận chống trùng (3b).
4. Xử lý trả lời cũ và hủy đơn giữa chừng (4b).

## 11. Cần chủ dự án chốt

Chưa chốt thì làm theo cột mặc định.

| # | Câu hỏi | Mặc định |
|---|---|---|
| 1 | Khách bắt đầu nợ từ lúc nào? | Khi đơn `CONFIRMED`. Thu tiền trước lúc đó chưa được phép |
| 2 | Bán dưới giá nhập có được không? | Chỉ ADMIN được tạo đơn có dòng thấp hơn giá nhập |
| 3 | Đơn đã thu tiền có được hủy không? | Phải hủy thanh toán trước |
| 4 | Hoa hồng tính theo đơn nào? | Đơn `COMPLETED` trong tháng, theo tổng tiền đơn, cho mọi nhân viên có đơn |
| 5 | Đơn `PENDING` giữ hàng bao lâu? | Không tự hủy; báo danh sách đơn giữ quá 7 ngày |
| 6 | Thêm vai trò nhân viên kho? | Có, tên `WAREHOUSE`. Code đang nhắc `WAREHOUSE_MANAGER` nhưng chưa bao giờ tạo vai trò này |
| 7 | Phụ cấp điện thoại cho trưởng phòng? | Chưa tính. Giao diện dựa vào chức vụ, nhưng nhân viên chưa có trường này nên khoản đó chưa bao giờ được áp dụng |

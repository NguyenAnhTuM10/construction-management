# Construction Materials Management System

Hệ thống quản lý bán vật liệu xây dựng - ReactJS Frontend

## 📋 Tổng quan

Ứng dụng quản lý bán vật liệu xây dựng với các vai trò:

| Vai trò | Việc chính | Màn đầu tiên sau khi đăng nhập |
|---------|-----------|--------------------------------|
| `ADMIN` (Quản trị viên) | Toàn quyền, kể cả tài khoản và tổng quan | `/dashboard` |
| `SALE` (Bán hàng) | Đơn hàng, khách hàng; xem sản phẩm, tồn kho | `/orders` |
| `ACCOUNTANT` (Kế toán) | Thanh toán, lương, báo cáo; xem nhân viên, sản phẩm, tồn kho | `/payments` |
| `WAREHOUSE` (Kho) | Kho, phiếu kho, nhà cung cấp, dự báo, báo cáo kho | `/inventory-balance` |
| `USER` (Nhân viên) | Chỉ công việc của mình | `/my-tasks` |

Bảng quyền duy nhất của giao diện nằm ở `src/auth/permissions.js` (khớp với bảng quyền của server); đường dẫn, menu và nút đều hỏi bảng này qua `usePermission`, còn server mới là nơi chặn thật.

## 🛠️ Tech Stack

- **React 18** - Framework chính
- **React Router v6** - Routing
- **Ant Design 5** - UI Components
- **Axios** - HTTP Client
- **Recharts** - Charts & Graphs
- **Day.js** - Date manipulation

## 📁 Cấu trúc dự án

```
src/
├── api/                 # Gọi API (axiosClient tự làm mới token)
├── auth/                # permissions.js: bảng quyền
├── components/          # common (Loading, PageHeader...), layout (Sidebar, Header, MainLayout)
├── contexts/            # React Context (Auth)
├── hooks/               # useAuth, usePermission
├── pages/               # Mỗi màn một thư mục, tải riêng bằng React.lazy
├── routes/              # navigation.jsx (đường dẫn + menu), router, PrivateRoute
├── utils/               # Hàm tiện ích
└── styles/              # Global styles
```

## 🚀 Bắt đầu

### Yêu cầu
- Node.js 18+
- npm hoặc yarn

### Cài đặt

```bash
# Clone repo
git clone <repo-url>
cd construction-management

# Cài đặt dependencies
npm install

# Tạo file .env từ .env.example
cp .env.example .env

# Chạy development server
npm run dev
```

### Scripts

```bash
npm run dev      # Chạy development server
npm run build    # Build production
npm run preview  # Preview production build
```

## 🔐 Authentication

Hệ thống sử dụng JWT với Access Token và Refresh Token:

- Access Token được lưu trong localStorage
- Refresh Token tự động được gọi khi Access Token hết hạn
- Axios interceptors xử lý authentication tự động

### Tài khoản demo

Server chỉ tạo sẵn các tài khoản này khi chạy profile `dev`.

| Vai trò | Username | Password |
|---------|----------|----------|
| Admin | admin1 | admin123 |
| Sale | sale1 | sale123 |
| Kế toán | accountant1 | accountant123 |
| Kho | warehouse1 | warehouse123 |

## 📱 Các tính năng chính

### Đã hoàn thành (Phase 1)
- ✅ Authentication (Login/Logout)
- ✅ Dashboard với statistics
- ✅ Layout responsive với Sidebar
- ✅ Phân quyền theo role
- ✅ Profile management
- ✅ Change password

### Đang phát triển (Phase 2)
- 🔄 Quản lý sản phẩm
- 🔄 Quản lý danh mục
- 🔄 Quản lý khách hàng
- 🔄 Quản lý đơn hàng

### Sắp tới (Phase 3)
- ⏳ Quản lý kho hàng
- ⏳ Quản lý thanh toán
- ⏳ Quản lý lương
- ⏳ Báo cáo thống kê

## 📝 API Documentation

API Base URL: `http://localhost:8080/construction`

Xem chi tiết API trong file OpenAPI specification.

## 🎨 UI Components

Sử dụng Ant Design với custom theme:
- Primary Color: #1890ff
- Border Radius: 6px
- Locale: Vietnamese (vi_VN)

## 📄 License

MIT License

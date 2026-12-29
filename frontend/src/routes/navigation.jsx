/**
 * Danh sách điều hướng duy nhất: route và menu cùng đọc từ đây, mỗi màn khai báo một quyền.
 * Mỗi phần tử của MENU_SECTIONS là một cụm trong menu, giữa các cụm có đường kẻ.
 */
import {
  DashboardOutlined,
  ShoppingOutlined,
  AppstoreOutlined,
  ShoppingCartOutlined,
  TeamOutlined,
  DatabaseOutlined,
  ShopOutlined,
  UserOutlined,
  CheckSquareOutlined,
  DollarOutlined,
  WalletOutlined,
  BarChartOutlined,
  UsergroupAddOutlined,
  RobotOutlined,
} from '@ant-design/icons';

const MENU_SECTIONS = [
  [
    { path: 'dashboard', permission: 'dashboard.view', label: 'Tổng quan', icon: <DashboardOutlined /> },
    { path: 'products', permission: 'products.view', label: 'Sản phẩm', icon: <ShoppingOutlined /> },
    { path: 'categories', permission: 'categories.view', label: 'Danh mục', icon: <AppstoreOutlined /> },
    { path: 'orders', permission: 'orders.view', label: 'Đơn hàng', icon: <ShoppingCartOutlined /> },
    {
      path: 'customers',
      permission: 'customers.view',
      label: (can) => (can('customers.edit') ? 'Khách hàng' : 'Công nợ KH'),
      icon: <TeamOutlined />,
    },
    {
      key: 'inventory',
      label: 'Kho hàng',
      icon: <DatabaseOutlined />,
      children: [
        { path: 'warehouses', permission: 'warehouse.manage', label: 'Danh sách kho' },
        { path: 'inventory-balance', permission: 'stock.view', label: 'Tồn kho' },
        { path: 'transactions', permission: 'warehouse.manage', label: 'Giao dịch kho' },
        { path: 'orders-to-issue', permission: 'warehouse.manage', label: 'Đơn chờ xuất' },
        { path: 'stock-reconciliation', permission: 'warehouse.manage', label: 'Đối chiếu kho' },
        { path: 'forecast', permission: 'forecast.view', label: 'Dự Báo AI', icon: <RobotOutlined style={{ color: '#722ed1' }} /> },
      ],
    },
    { path: 'suppliers', permission: 'suppliers.manage', label: 'Nhà cung cấp', icon: <ShopOutlined /> },
  ],
  [
    { path: 'employees', permission: 'employees.view', label: 'Nhân viên', icon: <UserOutlined /> },
    { path: 'users', permission: 'users.manage', label: 'Tài khoản', icon: <UsergroupAddOutlined /> },
    { path: 'tasks', permission: 'tasks.manage', label: 'Công việc', icon: <CheckSquareOutlined /> },
  ],
  [
    { path: 'payments', permission: 'payments.view', label: 'Thanh toán', icon: <DollarOutlined /> },
    {
      path: 'salaries',
      permission: 'salaries.manage',
      label: (can) => (can('employees.manage') ? 'Lương' : 'Lương nhân viên'),
      icon: <WalletOutlined />,
    },
    {
      // Trang danh sách báo cáo tự lọc thẻ theo quyền, nên lấy quyền rộng nhất
      path: 'reports',
      permission: 'reports.stock',
      label: (can) => (can('reports.finance') ? 'Báo cáo' : 'Báo cáo kho'),
      icon: <BarChartOutlined />,
    },
    { path: 'my-tasks', permission: 'tasks.mine', label: 'Công việc của tôi', icon: <CheckSquareOutlined /> },
  ],
];

// Màn không có trong menu. Nhiều đường dẫn dùng chung một trang vì ReportList vẫn liệt kê từng mục.
const PAGE_ONLY_ROUTES = [
  { path: 'reports/revenue', permission: 'reports.finance' },
  { path: 'reports/orders', permission: 'reports.finance' },
  { path: 'reports/top-products', permission: 'reports.finance' },
  { path: 'reports/profit', permission: 'reports.finance' },
  { path: 'reports/debt', permission: 'reports.finance' },
  { path: 'reports/payment', permission: 'reports.finance' },
  { path: 'reports/salary', permission: 'reports.finance' },
  { path: 'reports/kpi', permission: 'reports.finance' },
  { path: 'reports/commission', permission: 'reports.finance' },
  { path: 'reports/stock', permission: 'reports.stock' },
  { path: 'reports/import-export', permission: 'reports.stock' },
  { path: 'reports/slow-moving', permission: 'reports.stock' },
];

// Ai đăng nhập cũng vào được
export const OPEN_PATHS = ['profile', 'change-password'];

export const APP_ROUTES = [
  ...MENU_SECTIONS.flat().flatMap((item) => item.children ?? [item]),
  ...PAGE_ONLY_ROUTES,
];

/** Người dùng có mở được đường dẫn này không. Đường dẫn không có thật thì không. */
export const canVisit = (can, pathname) => {
  const path = pathname.replace(/^\/+|\/+$/g, '');
  if (OPEN_PATHS.includes(path)) return true;
  const route = APP_ROUTES.find((item) => item.path === path);
  return !!route && can(route.permission);
};

const toMenuItem = (item, can) => {
  const base = {
    key: item.path ?? item.key,
    icon: item.icon,
    label: typeof item.label === 'function' ? item.label(can) : item.label,
  };
  if (!item.children) return can(item.permission) ? base : null;

  const children = item.children.map((child) => toMenuItem(child, can)).filter(Boolean);
  return children.length ? { ...base, children } : null;
};

/** Menu của Ant Design, bỏ mục và nhóm không có quyền. */
export const buildMenuItems = (can) =>
  MENU_SECTIONS
    .map((section) => section.map((item) => toMenuItem(item, can)).filter(Boolean))
    .filter((section) => section.length > 0)
    .flatMap((section, index) => (index ? [{ type: 'divider', key: `divider-${index}` }, ...section] : section));

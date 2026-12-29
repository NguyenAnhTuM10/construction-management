import { ROLES } from '../utils/constants';

/**
 * Bảng quyền duy nhất của giao diện. Đường dẫn, menu và nút đều hỏi `can()`, không tự so tên vai trò.
 * Phải khớp với bảng quyền của server (backend/src/test/resources/permissions.csv); server mới là nơi chặn thật.
 */
const { ADMIN, SALE, ACCOUNTANT, WAREHOUSE, USER } = ROLES;

const PERMISSIONS = {
  'dashboard.view': [ADMIN],
  'users.manage': [ADMIN],

  'products.view': [ADMIN, SALE, ACCOUNTANT, WAREHOUSE],
  'products.manage': [ADMIN],
  'categories.view': [ADMIN, SALE, ACCOUNTANT, WAREHOUSE],
  'categories.manage': [ADMIN],

  'orders.view': [ADMIN, SALE, ACCOUNTANT, WAREHOUSE],
  'orders.edit': [ADMIN, SALE], // tạo, sửa, hủy
  'orders.changeStatus': [ADMIN],
  'orders.assignEmployee': [ADMIN], // ghi đơn cho người khác
  'orders.delete': [ADMIN],
  'orders.viewPayment': [ADMIN, SALE, ACCOUNTANT],

  'customers.view': [ADMIN, SALE, ACCOUNTANT],
  'customers.edit': [ADMIN, SALE],
  'customers.delete': [ADMIN],

  'payments.view': [ADMIN, ACCOUNTANT],
  'payments.create': [ADMIN, ACCOUNTANT],
  'payments.cancel': [ADMIN],

  'stock.view': [ADMIN, SALE, ACCOUNTANT, WAREHOUSE],
  'warehouse.manage': [ADMIN, WAREHOUSE], // kho, phiếu kho
  'stock.reconcile': [ADMIN], // gắn phiếu cũ vào đơn, xác nhận đã kiểm kê
  'suppliers.manage': [ADMIN, WAREHOUSE],
  'forecast.view': [ADMIN, WAREHOUSE],
  'forecast.run': [ADMIN],

  // SALE gọi được API nhân viên nhưng chỉ nhận mã, tên, phòng ban, nên không có màn riêng
  'employees.view': [ADMIN, ACCOUNTANT],
  'employees.manage': [ADMIN],
  'salaries.manage': [ADMIN, ACCOUNTANT],

  'reports.finance': [ADMIN, ACCOUNTANT],
  'reports.stock': [ADMIN, ACCOUNTANT, WAREHOUSE],

  'tasks.manage': [ADMIN],
  'tasks.mine': [ADMIN, SALE, ACCOUNTANT, WAREHOUSE, USER],
};

const HOME_PATHS = {
  [ADMIN]: '/dashboard',
  [SALE]: '/orders',
  [ACCOUNTANT]: '/payments',
  [WAREHOUSE]: '/inventory-balance',
};

/** Vai trò này có quyền đó không. Quyền không có trong bảng là lỗi gõ sai, nên báo ngay. */
export const can = (role, permission) => {
  const allowed = PERMISSIONS[permission];
  if (!allowed) {
    throw new Error(`Quyền chưa khai báo: ${permission}`);
  }
  // Vai trò lạ (server thêm sau) chỉ được coi như nhân viên thường
  return allowed.includes(Object.values(ROLES).includes(role) ? role : USER);
};

/** Màn đầu tiên sau khi đăng nhập. Vai trò khác (kể cả vai trò lạ) chỉ có việc của mình. */
export const homePathFor = (role) => HOME_PATHS[role] ?? '/my-tasks';

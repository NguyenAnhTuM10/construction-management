import { lazy, Suspense } from 'react';
import { createBrowserRouter, Navigate } from 'react-router-dom';
import { MainLayout } from '../components/layout';
import { Loading } from '../components/common';
import { usePermission } from '../hooks/usePermission';
import { homePathFor } from '../auth/permissions';
import PrivateRoute from './PrivateRoute';
import { APP_ROUTES } from './navigation';

// Mỗi màn tải riêng khi cần
const Login = lazy(() => import('../pages/auth/Login'));
const ChangePassword = lazy(() => import('../pages/auth/ChangePassword'));
const Profile = lazy(() => import('../pages/profile/Profile'));
const NotFound = lazy(() => import('../pages/NotFound'));
const Unauthorized = lazy(() => import('../pages/Unauthorized'));
const Dashboard = lazy(() => import('../pages/dashboard/Dashboard'));
const UserList = lazy(() => import('../pages/users/UserList'));
const CategoryList = lazy(() => import('../pages/categories/CategoryList'));
const ProductList = lazy(() => import('../pages/products/ProductList'));
const CustomerList = lazy(() => import('../pages/customers/CustomerList'));
const OrderList = lazy(() => import('../pages/orders/OrderList'));
const PaymentList = lazy(() => import('../pages/payments/PaymentList'));
const SupplierList = lazy(() => import('../pages/suppliers/SupplierList'));
const InventoryList = lazy(() => import('../pages/inventory/InventoryList'));
const TransactionList = lazy(() => import('../pages/inventory/TransactionList'));
const OrdersToIssue = lazy(() => import('../pages/inventory/OrdersToIssue'));
const StockReconciliation = lazy(() => import('../pages/inventory/StockReconciliation'));
const ForecastDashboard = lazy(() => import('../pages/forecast/ForecastDashboard'));
const EmployeeList = lazy(() => import('../pages/employees/EmployeeList'));
const SalaryList = lazy(() => import('../pages/salaries/SalaryList'));
const TaskList = lazy(() => import('../pages/tasks/TaskList'));
const MyTaskList = lazy(() => import('../pages/tasks/MyTaskList'));
const ReportList = lazy(() => import('../pages/reports/ReportList'));
const RevenueReport = lazy(() => import('../pages/reports/RevenueReport'));
const DebtReport = lazy(() => import('../pages/reports/DebtReport'));
const StockReport = lazy(() => import('../pages/reports/StockReport'));
const KPIReport = lazy(() => import('../pages/reports/KPIReport'));

// Đường dẫn trong navigation.jsx -> trang hiển thị
const PAGES = {
  dashboard: Dashboard,
  users: UserList,
  categories: CategoryList,
  products: ProductList,
  customers: CustomerList,
  orders: OrderList,
  warehouses: InventoryList,
  'inventory-balance': InventoryList,
  transactions: TransactionList,
  'orders-to-issue': OrdersToIssue,
  'stock-reconciliation': StockReconciliation,
  forecast: ForecastDashboard,
  suppliers: SupplierList,
  employees: EmployeeList,
  tasks: TaskList,
  'my-tasks': MyTaskList,
  payments: PaymentList,
  salaries: SalaryList,
  reports: ReportList,
  'reports/revenue': RevenueReport,
  'reports/orders': RevenueReport,
  'reports/top-products': RevenueReport,
  'reports/profit': RevenueReport,
  'reports/debt': DebtReport,
  'reports/payment': DebtReport,
  'reports/stock': StockReport,
  'reports/import-export': StockReport,
  'reports/slow-moving': StockReport,
  'reports/kpi': KPIReport,
  'reports/salary': KPIReport,
  'reports/commission': KPIReport,
};

// Màn nằm ngoài MainLayout tự lo phần chờ tải
const standalone = (element) => <Suspense fallback={<Loading fullScreen />}>{element}</Suspense>;

const HomeRedirect = () => {
  const { role } = usePermission();
  return <Navigate to={homePathFor(role)} replace />;
};

const protectedRoute = ({ path, permission }) => {
  const Page = PAGES[path];
  return {
    path,
    element: (
      <PrivateRoute permission={permission}>
        <Page />
      </PrivateRoute>
    ),
  };
};

const router = createBrowserRouter([
  {
    path: '/login',
    element: standalone(<Login />),
  },
  {
    path: '/',
    element: (
      <PrivateRoute>
        <MainLayout />
      </PrivateRoute>
    ),
    children: [
      { index: true, element: <HomeRedirect /> },
      ...APP_ROUTES.map(protectedRoute),
      { path: 'profile', element: <Profile /> },
      { path: 'change-password', element: <ChangePassword /> },
      { path: 'unauthorized', element: <Unauthorized /> },
    ],
  },
  {
    path: '*',
    element: standalone(<NotFound />),
  },
]);

export default router;

import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { usePermission } from '../hooks/usePermission';
import { Loading } from '../components/common';
import Unauthorized from '../pages/Unauthorized';

/** Yêu cầu đăng nhập và, nếu có `permission`, quyền tương ứng. Không đủ quyền thì trang con không được dựng. */
const PrivateRoute = ({ children, permission }) => {
  const { isAuthenticated, loading } = useAuth();
  const { can } = usePermission();
  const location = useLocation();

  if (loading) {
    return <Loading fullScreen tip="Đang xác thực..." />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (permission && !can(permission)) {
    return <Unauthorized />;
  }

  return children;
};

export default PrivateRoute;

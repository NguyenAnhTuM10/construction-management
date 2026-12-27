import { useCallback } from 'react';
import { useAuth } from './useAuth';
import { can as roleCan } from '../auth/permissions';

/** Quyền của người đang đăng nhập: `can('orders.edit')`. */
export const usePermission = () => {
  const { user } = useAuth();
  const role = user?.role;
  const can = useCallback((permission) => roleCan(role, permission), [role]);

  return { role, can };
};

export default usePermission;

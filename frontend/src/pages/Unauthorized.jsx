import { Button, Result } from 'antd';
import { useNavigate } from 'react-router-dom';
import { usePermission } from '../hooks/usePermission';
import { homePathFor } from '../auth/permissions';

const Unauthorized = () => {
  const navigate = useNavigate();
  const { role } = usePermission();

  return (
    <Result
      status="403"
      title="Không có quyền truy cập"
      subTitle="Bạn không có quyền truy cập trang này."
      extra={
        <Button type="primary" onClick={() => navigate(homePathFor(role))}>
          Về trang chủ
        </Button>
      }
    />
  );
};

export default Unauthorized;

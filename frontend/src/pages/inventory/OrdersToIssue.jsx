import { useState } from 'react';
import { Alert, Button, Card } from 'antd';
import { ReloadOutlined } from '@ant-design/icons';
import { PageHeader } from '../../components/common';
import { inventoryOrderApi } from '../../api/inventoryApi';
import OrderIssueTable from './OrderIssueTable';
import IssueSlipModal from './IssueSlipModal';
import { useLoader } from './useLoader';

const OrdersToIssue = () => {
  const { data, error, loading, reload } = useLoader(inventoryOrderApi.getOrdersToIssue);
  const [issuing, setIssuing] = useState(null);

  return (
    <div>
      <PageHeader
        title="Đơn chờ xuất"
        subtitle="Đơn đang xử lý, đã giữ hàng và chưa xuất đủ. Đơn cũ hơn đứng trước."
        breadcrumbs={[{ title: 'Kho hàng' }, { title: 'Đơn chờ xuất' }]}
        extra={<Button icon={<ReloadOutlined />} onClick={reload}>Làm mới</Button>}
      />

      {error && <Alert type="error" showIcon message={error} style={{ marginBottom: 16 }} />}

      {(data || loading) && (
        <Card>
          <OrderIssueTable
            orders={data ?? []}
            loading={loading}
            emptyText="Không có đơn nào đang chờ xuất kho"
            actionLabel="Tạo phiếu xuất"
            onCreateSlip={setIssuing}
          />
        </Card>
      )}

      <IssueSlipModal
        order={issuing}
        title="Phiếu xuất cho đơn"
        onClose={() => setIssuing(null)}
        onCreated={reload}
      />
    </div>
  );
};

export default OrdersToIssue;

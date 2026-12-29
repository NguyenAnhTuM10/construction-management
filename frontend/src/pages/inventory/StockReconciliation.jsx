import { useState } from 'react';
import { Alert, Button, Card, Empty, Grid, Table, Typography, message } from 'antd';
import { ReloadOutlined } from '@ant-design/icons';
import { PageHeader, showStockError } from '../../components/common';
import { inventoryOrderApi } from '../../api/inventoryApi';
import orderApi from '../../api/orderApi';
import { usePermission } from '../../hooks/usePermission';
import { formatDateTime } from '../../utils/formatters';
import OrderIssueTable from './OrderIssueTable';
import IssueSlipModal from './IssueSlipModal';
import { useLoader } from './useLoader';

const { Paragraph, Text } = Typography;

const emptyState = (description) => ({
  emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={description} />
});

const Section = ({ title, description, children }) => (
  <Card title={title} style={{ marginBottom: 16 }}>
    <Paragraph type="secondary">{description}</Paragraph>
    {children}
  </Card>
);

const orderIdColumn = {
  title: 'Đơn', dataIndex: 'orderId', key: 'orderId', width: 70, render: (id) => <strong>#{id}</strong>
};
const customerColumn = { title: 'Khách hàng', dataIndex: 'customerName', key: 'customerName', width: 160 };
const createdColumn = {
  title: 'Ngày đặt', dataIndex: 'createdDate', key: 'createdDate', width: 140, render: (date) => formatDateTime(date)
};

const StockReconciliation = () => {
  const { data, error, loading, reload } = useLoader(inventoryOrderApi.getReconciliation);
  const [issuing, setIssuing] = useState(null);
  const [reserving, setReserving] = useState(null);
  const { can } = usePermission();
  // Màn rộng thì ghim cột nút cho luôn thấy; màn hẹp ghim sẽ che mất bảng
  const fixedActions = Grid.useBreakpoint().md ? 'right' : false;

  const handleReserve = async (orderId) => {
    setReserving(orderId);
    try {
      await orderApi.reserve(orderId);
      message.success(`Đã giữ hàng cho đơn #${orderId}`);
    } catch (reserveError) {
      showStockError(reserveError, 'Không thể giữ hàng');
    } finally {
      setReserving(null);
      reload();
    }
  };

  const shortColumns = [
    orderIdColumn,
    customerColumn,
    createdColumn,
    {
      title: 'Món thiếu',
      dataIndex: 'shortages',
      key: 'shortages',
      width: 240,
      render: (shortages) => (shortages?.length
        ? shortages.map((item) => (
          <div key={item.productId}>
            {item.productName}: cần {item.requested}, <Text type="danger">còn {item.available}</Text>
          </div>
        ))
        : <Text type="secondary">Kho hiện đã đủ, có thể giữ lại</Text>)
    },
    can('orders.edit') && {
      title: '',
      key: 'actions',
      width: 150,
      fixed: fixedActions,
      render: (_, order) => (
        <Button type="primary" loading={reserving === order.orderId} onClick={() => handleReserve(order.orderId)}>
          Giữ lại hàng
        </Button>
      )
    }
  ].filter(Boolean);

  const staleColumns = [
    orderIdColumn,
    customerColumn,
    createdColumn,
    { title: 'Đã giữ', dataIndex: 'heldDays', key: 'heldDays', width: 100, render: (days) => `${days} ngày` }
  ];

  return (
    <div>
      <PageHeader
        title="Đối chiếu kho"
        subtitle="Các đơn cần người xem lại để số trong kho đúng với thực tế"
        breadcrumbs={[{ title: 'Kho hàng' }, { title: 'Đối chiếu kho' }]}
        extra={<Button icon={<ReloadOutlined />} onClick={reload}>Làm mới</Button>}
      />

      {error && <Alert type="error" showIcon message={error} style={{ marginBottom: 16 }} />}

      {(data || loading) && (
        <>
          <Section
            title="Đơn thiếu hàng"
            description="Kho không đủ để giữ cho các đơn này. Nhập thêm hàng rồi giữ lại, hoặc hủy đơn."
          >
            <Table
              columns={shortColumns}
              dataSource={data?.ordersShortOfStock}
              loading={loading}
              rowKey="orderId"
              scroll={{ x: 760 }}
              pagination={{ pageSize: 10, hideOnSinglePage: true }}
              locale={emptyState('Không có đơn nào thiếu hàng')}
            />
          </Section>

          <Section
            title="Đơn đã giao nhưng thiếu phiếu xuất"
            description="Hàng đã đi nhưng sổ kho chưa trừ. Tạo phiếu bù rồi hoàn thành phiếu, hoặc kiểm kê lại kho."
          >
            <OrderIssueTable
              orders={data?.deliveredWithoutSlip ?? []}
              loading={loading}
              emptyText="Đơn đã giao nào cũng có phiếu xuất"
              actionLabel="Tạo phiếu bù"
              onCreateSlip={setIssuing}
            />
          </Section>

          <Section
            title="Đơn chờ xác nhận quá 7 ngày"
            description="Các đơn này đang giữ hàng mà chưa ai xác nhận. Hỏi lại khách, không mua thì hủy đơn để trả hàng."
          >
            <Table
              columns={staleColumns}
              dataSource={data?.staleReservations}
              loading={loading}
              rowKey="orderId"
              scroll={{ x: 470 }}
              pagination={{ pageSize: 10, hideOnSinglePage: true }}
              locale={emptyState('Không có đơn nào giữ hàng quá lâu')}
            />
          </Section>
        </>
      )}

      <IssueSlipModal
        order={issuing}
        title="Phiếu bù cho đơn"
        onClose={() => setIssuing(null)}
        onCreated={reload}
      />
    </div>
  );
};

export default StockReconciliation;

import { useState } from 'react';
import { Alert, Button, Card, Empty, Grid, Table, Tag, Typography, message } from 'antd';
import { ReloadOutlined } from '@ant-design/icons';
import { PageHeader, showConfirm, showStockError } from '../../components/common';
import { inventoryOrderApi } from '../../api/inventoryApi';
import orderApi from '../../api/orderApi';
import { usePermission } from '../../hooks/usePermission';
import { formatDateTime } from '../../utils/formatters';
import OrderIssueTable from './OrderIssueTable';
import IssueSlipModal from './IssueSlipModal';
import LinkOrderModal from './LinkOrderModal';
import { ORDER_STATUS, isCancellableStatus } from '../orders/orderRules';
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
  const [linking, setLinking] = useState(null);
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

  const handleSettle = ({ orderId }) => showConfirm({
    title: `Đơn #${orderId} đã được kiểm kê?`,
    content: 'Đơn sẽ được ghi là đã xuất kho và ra khỏi danh sách này. Số hàng trong kho KHÔNG thay đổi, '
      + 'nên chỉ xác nhận khi bạn đã kiểm kê và số trong kho đã đúng.',
    okText: 'Đã kiểm kê',
    onOk: async () => {
      try {
        await inventoryOrderApi.settleOrder(orderId);
        message.success(`Đã ghi nhận kiểm kê cho đơn #${orderId}`);
      } catch (settleError) {
        message.error(settleError.message || 'Không thể xác nhận kiểm kê');
      } finally {
        reload();
      }
    }
  });

  const unlinkedSlips = data?.unlinkedSaleSlips ?? [];
  const slipColumns = [
    { title: 'Mã phiếu', dataIndex: 'transactionCode', key: 'transactionCode', width: 110 },
    { title: 'Kho', dataIndex: 'warehouseName', key: 'warehouseName', width: 130 },
    {
      title: 'Ngày xuất',
      dataIndex: 'transactionDate',
      key: 'transactionDate',
      width: 140,
      render: (date) => formatDateTime(date)
    },
    {
      title: 'Món',
      dataIndex: 'items',
      key: 'items',
      width: 220,
      render: (items) => items.map((item) => (
        <div key={item.productId}>{item.productName}: {item.quantity} {item.unit}</div>
      ))
    },
    can('stock.reconcile') && {
      title: '',
      key: 'actions',
      width: 140,
      fixed: fixedActions,
      render: (_, slip) => <Button type="primary" onClick={() => setLinking(slip)}>Gắn vào đơn</Button>
    }
  ].filter(Boolean);

  const shortColumns = [
    orderIdColumn,
    customerColumn,
    createdColumn,
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 150,
      render: (status) => (
        <>
          <Tag color={ORDER_STATUS[status]?.color}>{ORDER_STATUS[status]?.label ?? status}</Tag>
          {isCancellableStatus(status) && (
            <div style={{ fontSize: 12, color: '#666' }}>Khách không chờ được thì hủy đơn</div>
          )}
        </>
      )
    },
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
          {unlinkedSlips.length > 0 && (
            <Section
              title="Phiếu xuất bán chưa gắn đơn"
              description={'Bản cũ không lưu phiếu xuất này là của đơn nào. Gắn lại cho đúng đơn để đơn đó '
                + 'không bị trừ kho thêm lần nữa. Việc gắn do quản trị viên làm và không đổi số trong kho.'}
            >
              <Table
                columns={slipColumns}
                dataSource={unlinkedSlips}
                rowKey="transactionId"
                scroll={{ x: 740 }}
                pagination={{ pageSize: 10, hideOnSinglePage: true }}
              />
            </Section>
          )}

          <Section
            title="Đơn thiếu hàng"
            description="Kho không đủ để giữ cho các đơn này. Nhập thêm hàng rồi giữ lại."
          >
            <Table
              columns={shortColumns}
              dataSource={data?.ordersShortOfStock}
              loading={loading}
              rowKey="orderId"
              scroll={{ x: 910 }}
              pagination={{ pageSize: 10, hideOnSinglePage: true }}
              locale={emptyState('Không có đơn nào thiếu hàng')}
            />
          </Section>

          <Section
            title="Đơn đã giao nhưng thiếu phiếu xuất"
            description={'Các đơn này đã giao mà không có phiếu xuất nào ghi cho đơn. '
              + (unlinkedSlips.length
                ? 'Kho đã trừ bằng một phiếu chưa gắn đơn thì gắn phiếu đó ở mục trên. '
                : '')
              + 'Kho chưa trừ thì tạo phiếu bù rồi hoàn thành phiếu. Đã kiểm kê lại kho thì bấm Đã kiểm kê '
              + '(quản trị viên).'}
          >
            <OrderIssueTable
              orders={data?.deliveredWithoutSlip ?? []}
              loading={loading}
              emptyText="Đơn đã giao nào cũng có phiếu xuất"
              actionLabel="Tạo phiếu bù"
              onCreateSlip={setIssuing}
              renderExtraAction={can('stock.reconcile')
                ? (order) => <Button onClick={() => handleSettle(order)}>Đã kiểm kê</Button>
                : undefined}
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

      <LinkOrderModal slip={linking} onClose={() => setLinking(null)} onChanged={reload} />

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

import { Table, Button, Tag, Empty, Grid, Space, Typography } from 'antd';
import { ExportOutlined } from '@ant-design/icons';
import { ORDER_STATUS } from '../orders/orderRules';
import { formatDateTime } from '../../utils/formatters';

const { Text } = Typography;

// Phiếu đã lập đủ số nhưng chưa hoàn thành: lập thêm phiếu nữa là trùng
const hasEnoughSlips = (order) => order.items.every((item) => item.remaining <= item.pending);

/**
 * Đơn còn phải lập phiếu xuất, kèm tiến độ từng món. `actionLabel` là chữ trên nút tạo phiếu,
 * `renderExtraAction(order)` thêm nút khác cho từng đơn.
 */
const OrderIssueTable = ({ orders, loading, emptyText, actionLabel, onCreateSlip, renderExtraAction }) => {
  // Màn rộng thì ghim cột nút cho luôn thấy; màn hẹp ghim sẽ che mất bảng
  const fixedActions = Grid.useBreakpoint().md ? 'right' : false;
  const columns = [
    { title: 'Đơn', dataIndex: 'orderId', key: 'orderId', width: 70, render: (id) => <strong>#{id}</strong> },
    { title: 'Khách hàng', dataIndex: 'customerName', key: 'customerName', width: 160 },
    { title: 'Ngày đặt', dataIndex: 'createdDate', key: 'createdDate', width: 140, render: (date) => formatDateTime(date) },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 120,
      render: (status) => <Tag color={ORDER_STATUS[status]?.color}>{ORDER_STATUS[status]?.label ?? status}</Tag>
    },
    {
      title: 'Đã xuất / cần xuất',
      dataIndex: 'items',
      key: 'progress',
      width: 240,
      render: (items) => items.map((item) => (
        <div key={item.productId}>
          {item.productName}: <strong>{item.issued}/{item.ordered}</strong> {item.unit}
          {item.pending > 0 && <div style={{ fontSize: 12, color: '#666' }}>phiếu chờ hoàn thành: {item.pending}</div>}
        </div>
      ))
    },
    {
      title: '',
      key: 'actions',
      width: 160,
      fixed: fixedActions,
      render: (_, order) => (
        <Space direction="vertical">
          {hasEnoughSlips(order) ? (
            <Text type="secondary">Đã lập đủ phiếu. Vào Giao dịch kho để hoàn thành.</Text>
          ) : (
            <Button
              type="primary"
              icon={<ExportOutlined />}
              onClick={() => onCreateSlip(order)}
            >
              {actionLabel}
            </Button>
          )}
          {renderExtraAction?.(order)}
        </Space>
      )
    }
  ];

  return (
    <Table
      columns={columns}
      dataSource={orders}
      loading={loading}
      rowKey="orderId"
      scroll={{ x: 890 }}
      pagination={{ pageSize: 10, hideOnSinglePage: true }}
      locale={{ emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={emptyText} /> }}
    />
  );
};

export default OrderIssueTable;

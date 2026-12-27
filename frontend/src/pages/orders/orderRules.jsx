/** Trạng thái đơn và thao tác được phép, dùng chung cho danh sách và cửa sổ chi tiết. */
import {
  CheckCircleOutlined, ClockCircleOutlined, CarOutlined, CloseCircleOutlined,
} from '@ant-design/icons';

export const ORDER_STATUS = {
  PENDING: { label: 'Chờ xác nhận', color: 'gold', icon: <ClockCircleOutlined /> },
  CONFIRMED: { label: 'Đã xác nhận', color: 'blue', icon: <CheckCircleOutlined /> },
  PROCESSING: { label: 'Đang xử lý', color: 'processing', icon: <ClockCircleOutlined /> },
  SHIPPING: { label: 'Đang giao', color: 'cyan', icon: <CarOutlined /> },
  COMPLETED: { label: 'Hoàn thành', color: 'success', icon: <CheckCircleOutlined /> },
  CANCELLED: { label: 'Đã hủy', color: 'error', icon: <CloseCircleOutlined /> },
};

const NEXT_STEPS = {
  PENDING: { key: 'confirm', label: 'Xác nhận đơn', status: 'CONFIRMED' },
  CONFIRMED: { key: 'process', label: 'Bắt đầu xử lý', status: 'PROCESSING' },
  PROCESSING: { key: 'ship', label: 'Giao hàng', status: 'SHIPPING' },
  SHIPPING: { key: 'complete', label: 'Hoàn thành', status: 'COMPLETED' },
};

// Server chỉ cho sửa đơn PENDING, hủy đơn PENDING hoặc CONFIRMED
export const canEditOrder = (order, can) => can('orders.edit') && order.status === 'PENDING';

export const canCancelOrder = (order, can) =>
  can('orders.edit') && ['PENDING', 'CONFIRMED'].includes(order.status);

export const nextOrderStep = (order, can) =>
  (can('orders.changeStatus') ? NEXT_STEPS[order.status] : undefined);

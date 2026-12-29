/** Trạng thái đơn và thao tác được phép, dùng chung cho danh sách và cửa sổ chi tiết. */
import {
  CheckCircleOutlined, ClockCircleOutlined, CarOutlined, CloseCircleOutlined,
} from '@ant-design/icons';
import { Tag } from 'antd';

export const ORDER_STATUS = {
  PENDING: { label: 'Chờ xác nhận', color: 'gold', icon: <ClockCircleOutlined /> },
  CONFIRMED: { label: 'Đã xác nhận', color: 'blue', icon: <CheckCircleOutlined /> },
  PROCESSING: { label: 'Đang xử lý', color: 'processing', icon: <ClockCircleOutlined /> },
  SHIPPING: { label: 'Đang giao', color: 'cyan', icon: <CarOutlined /> },
  COMPLETED: { label: 'Hoàn thành', color: 'success', icon: <CheckCircleOutlined /> },
  CANCELLED: { label: 'Đã hủy', color: 'error', icon: <CloseCircleOutlined /> },
};

// Trạng thái hàng của đơn. Để trống là đơn cũ đã giao mà thiếu phiếu xuất
export const STOCK_STATUS = {
  RESERVED: { label: 'Đã giữ hàng', color: 'blue' },
  REJECTED: { label: 'Thiếu hàng', color: 'error' },
  ISSUED: { label: 'Đã xuất kho', color: 'success' },
  RELEASED: { label: 'Đã bỏ giữ', color: 'default' },
};

const UNKNOWN_STOCK_STATUS = { label: 'Chưa rõ', color: 'warning' };

export const StockStatusTag = ({ status }) => {
  const { label, color } = STOCK_STATUS[status] ?? UNKNOWN_STOCK_STATUS;
  return <Tag color={color}>{label}</Tag>;
};

const HELD = ['RESERVED', 'ISSUED'];
const HELD_REASON = 'Đơn chưa giữ được hàng';

// `needs`: trạng thái hàng mà server đòi để đi bước đó, `reason`: câu nói khi chưa đạt
const NEXT_STEPS = {
  PENDING: { key: 'confirm', label: 'Xác nhận đơn', status: 'CONFIRMED', needs: HELD, reason: HELD_REASON },
  CONFIRMED: { key: 'process', label: 'Bắt đầu xử lý', status: 'PROCESSING', needs: HELD, reason: HELD_REASON },
  PROCESSING: { key: 'ship', label: 'Giao hàng', status: 'SHIPPING', needs: ['ISSUED'], reason: 'Kho chưa xuất đủ hàng' },
  SHIPPING: { key: 'complete', label: 'Hoàn thành', status: 'COMPLETED' },
};

// Server chỉ cho sửa đơn PENDING, hủy đơn PENDING hoặc CONFIRMED
export const canEditOrder = (order, can) => can('orders.edit') && order.status === 'PENDING';

export const isCancellableStatus = (status) => ['PENDING', 'CONFIRMED'].includes(status);

export const canCancelOrder = (order, can) =>
  can('orders.edit') && isCancellableStatus(order.status);

export const canReserveOrder = (order, can) =>
  can('orders.edit') && order.stockStatus === 'REJECTED' && order.status !== 'CANCELLED';

/** Bước kế của đơn. Có `disabledReason` thì nút vẫn hiện nhưng chưa bấm được. */
export const nextOrderStep = (order, can) => {
  const step = can('orders.changeStatus') ? NEXT_STEPS[order.status] : undefined;
  if (!step) return undefined;
  const blocked = step.needs && !step.needs.includes(order.stockStatus);
  return { ...step, disabledReason: blocked ? step.reason : undefined };
};

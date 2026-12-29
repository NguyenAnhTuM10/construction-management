import { useEffect, useState } from 'react';
import { message } from 'antd';
import TransactionFormModal from './TransactionFormModal';
import { inventoryTransactionApi } from '../../api/inventoryApi';
import warehouseApi from '../../api/warehouseApi';
import { showStockError } from '../../components/common';

/**
 * Tạo phiếu xuất bán cho một đơn (một dòng của danh sách chờ xuất), dùng chung cho màn
 * Đơn chờ xuất và Đối chiếu kho. Mở khi `order` có giá trị.
 */
const IssueSlipModal = ({ order, title, onClose, onCreated }) => {
  const [warehouses, setWarehouses] = useState([]);

  useEffect(() => {
    if (!order) return;
    warehouseApi.getAll()
      .then((res) => setWarehouses(res.data || res))
      .catch((error) => message.error(error.message || 'Không thể tải danh sách kho'));
  }, [order]);

  const handleSubmit = async (data) => {
    try {
      const res = await inventoryTransactionApi.create(data);
      const code = (res.data || res).transactionCode;
      message.success(`Đã tạo phiếu ${code}. Vào Giao dịch kho để hoàn thành phiếu thì kho mới trừ.`, 6);
      onClose();
      onCreated();
    } catch (error) {
      showStockError(error, 'Không thể tạo phiếu xuất');
      // 409: đơn đã đổi ở nơi khác, số điền sẵn không còn đúng nên đóng lại và tải danh sách mới
      if (error.status === 409) {
        onClose();
        onCreated();
      }
    }
  };

  return (
    <TransactionFormModal
      visible={!!order}
      issueOrder={order}
      title={order ? `${title} #${order.orderId}` : title}
      warehouses={warehouses}
      onCancel={onClose}
      onSuccess={handleSubmit}
    />
  );
};

export default IssueSlipModal;

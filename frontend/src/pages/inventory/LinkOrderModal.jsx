import { useEffect, useState } from 'react';
import { Form, Modal, Select, Table, Typography, message } from 'antd';
import { inventoryOrderApi } from '../../api/inventoryApi';
import orderApi from '../../api/orderApi';
import { showStockError } from '../../components/common';

const { Paragraph } = Typography;

const slipItemColumns = [
  { title: 'Sản phẩm', dataIndex: 'productName', key: 'productName' },
  { title: 'Số lượng', dataIndex: 'quantity', key: 'quantity', width: 90, align: 'right' },
  { title: 'ĐVT', dataIndex: 'unit', key: 'unit', width: 70 }
];

// Đơn còn nhận được phiếu cũ: chưa hủy và chưa xuất đủ
const canTakeSlip = (order) => order.status !== 'CANCELLED' && order.stockStatus !== 'ISSUED';

const toOption = (order) => ({ value: order.id, label: `#${order.id} - ${order.customerName}` });

/** Chọn đơn mà một phiếu xuất bán cũ đã xuất hàng cho. Mở khi `slip` có giá trị. */
const LinkOrderModal = ({ slip, onClose, onChanged }) => {
  const [orders, setOrders] = useState([]);
  const [loadingOrders, setLoadingOrders] = useState(false);
  const [orderId, setOrderId] = useState(null);
  const [saving, setSaving] = useState(false);

  const loadOrders = async () => {
    setLoadingOrders(true);
    try {
      const res = await orderApi.getAll();
      setOrders((res.data || res).filter(canTakeSlip));
    } catch (error) {
      message.error(error.message || 'Không thể tải danh sách đơn');
    } finally {
      setLoadingOrders(false);
    }
  };

  useEffect(() => {
    if (!slip) return;
    setOrderId(null);
    loadOrders();
  }, [slip]);

  const handleLink = async () => {
    setSaving(true);
    try {
      await inventoryOrderApi.linkOrder(slip.transactionId, orderId);
      message.success(`Đã gắn phiếu ${slip.transactionCode} vào đơn #${orderId}`);
      onClose();
    } catch (error) {
      showStockError(error, 'Không thể gắn phiếu');
      setOrderId(null);
      loadOrders();
    } finally {
      setSaving(false);
      onChanged();
    }
  };

  return (
    <Modal
      title={slip ? `Gắn phiếu ${slip.transactionCode} vào đơn` : 'Gắn phiếu vào đơn'}
      open={!!slip}
      onOk={handleLink}
      onCancel={onClose}
      okText="Gắn vào đơn"
      cancelText="Hủy"
      confirmLoading={saving}
      okButtonProps={{ disabled: !orderId }}
    >
      <Paragraph type="secondary">
        Chọn đơn mà phiếu này đã xuất hàng cho. Số hàng trong kho không đổi, vì phiếu đã trừ kho từ trước.
      </Paragraph>
      <Form layout="vertical">
        <Form.Item label="Đơn hàng">
          <Select
            aria-label="Đơn hàng"
            placeholder="Tìm theo mã đơn hoặc tên khách"
            showSearch
            optionFilterProp="label"
            loading={loadingOrders}
            value={orderId}
            onChange={setOrderId}
            options={orders.map(toOption)}
          />
        </Form.Item>
      </Form>
      <Table
        columns={slipItemColumns}
        dataSource={slip?.items}
        rowKey="productId"
        pagination={false}
        size="small"
      />
    </Modal>
  );
};

export default LinkOrderModal;

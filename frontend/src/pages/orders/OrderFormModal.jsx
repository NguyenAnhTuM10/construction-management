import { useState, useEffect } from 'react';
import { 
  Modal, Form, Select, Table, InputNumber, Button, 
  Space, Typography, Divider, Card, Empty, Alert, message
} from 'antd';
import { PlusOutlined, DeleteOutlined, ShoppingCartOutlined } from '@ant-design/icons';
import { ShortageList, getShortages } from '../../components/common';
import { formatCurrency } from '../../utils/formatters';

const { Text, Title } = Typography;

// Sao chép để sửa dòng không đụng đơn gốc
const toFormItems = (items = []) => items.map(item => ({ ...item }));

const toRequestItem = ({ productId, quantity, price }) => ({ productId, quantity, price });

// Người đã nghỉ chỉ còn hiện khi đang đứng tên đơn đang sửa
const toEmployeeOptions = (employees, currentId) => employees
  .filter(e => e.active !== false || e.id === currentId)
  .map(e => ({ value: e.id, label: e.departmentName ? `${e.name} (${e.departmentName})` : e.name }));

// Server giữ tiền với hai số lẻ
const roundPrice = (price) => (price === null ? null : Math.round(price * 100) / 100);

// Lỗi kiểm dữ liệu trả về theo ô, ví dụ `items[0].price`: đổi thành tên món cho dễ tìm
const toErrorDetails = (error, items) => Object.entries(error.data?.data ?? {}).map(([field, reason]) => {
  const item = items[field.match(/^items\[(\d+)\]/)?.[1]];
  return { field, text: item ? `${item.productName}: ${reason}` : String(reason) };
});

/** `employees` chỉ có nghĩa khi người dùng được chọn nhân viên (`canAssignEmployee`). */
const OrderFormModal = ({
  visible, order, customers, products, employees, canAssignEmployee, onCancel, onSuccess
}) => {
  const [form] = Form.useForm();
  const [loading, setLoading] = useState(false);
  const [orderItems, setOrderItems] = useState([]);
  const [selectedProduct, setSelectedProduct] = useState(null);
  const [quantity, setQuantity] = useState(1);
  const [failure, setFailure] = useState(null); // lần lưu gần nhất hỏng vì sao
  
  const isEditing = !!order;
  const productById = new Map(products.map(p => [p.id, p]));
  // Số đơn này đang giữ, chưa nằm trong số bán được
  const heldByThisOrder = (productId) => (order?.stockStatus === 'RESERVED'
    ? order.items?.filter(i => i.productId === productId).reduce((sum, i) => sum + i.quantity, 0)
    : 0) || 0;

  useEffect(() => {
    if (visible) {
      if (order) {
        form.resetFields();
        form.setFieldsValue({
          customerId: order.customerId,
          employeeId: order.employeeId
        });
        setOrderItems(toFormItems(order.items));
      } else {
        form.resetFields();
        setOrderItems([]);
      }
      setSelectedProduct(null);
      setQuantity(1);
      setFailure(null);
    }
    // Không phụ thuộc `products`: tải lại số bán được thì không được xóa dữ liệu đang nhập
  }, [visible, order, form]);

  // Thêm sản phẩm vào đơn
  const handleAddItem = () => {
    if (!selectedProduct) {
      message.warning('Vui lòng chọn sản phẩm!');
      return;
    }
    if (quantity <= 0) {
      message.warning('Số lượng phải > 0!');
      return;
    }

    const product = products.find(p => p.id === selectedProduct);
    
    // Check if product already in list
    const existingIndex = orderItems.findIndex(item => item.productId === selectedProduct);
    
    if (existingIndex >= 0) {
      // Update quantity
      const newItems = [...orderItems];
      newItems[existingIndex].quantity += quantity;
      newItems[existingIndex].subtotal = newItems[existingIndex].quantity * newItems[existingIndex].price;
      setOrderItems(newItems);
    } else {
      // Add new item
      const newItem = {
        productId: product.id,
        productCode: product.code,
        productName: product.name,
        quantity: quantity,
        price: product.sellPrice,
        subtotal: quantity * product.sellPrice
      };
      setOrderItems([...orderItems, newItem]);
    }

    setSelectedProduct(null);
    setQuantity(1);
    message.success('Đã thêm sản phẩm');
  };

  // Xóa sản phẩm khỏi đơn
  const handleRemoveItem = (productId) => {
    setOrderItems(orderItems.filter(item => item.productId !== productId));
  };

  // Cập nhật số lượng
  const handleQuantityChange = (productId, newQuantity) => {
    if (newQuantity <= 0) return;
    setOrderItems(orderItems.map(item => 
      item.productId === productId 
        ? { ...item, quantity: newQuantity, subtotal: newQuantity * item.price }
        : item
    ));
  };

  // Cập nhật giá
  const handlePriceChange = (productId, newPrice) => {
    if (newPrice < 0) return;
    const price = roundPrice(newPrice);
    setOrderItems(orderItems.map(item => 
      item.productId === productId 
        ? { ...item, price, subtotal: item.quantity * price }
        : item
    ));
  };

  // Tính tổng tiền
  const totalAmount = orderItems.reduce((sum, item) => sum + item.subtotal, 0);

  // Submit
  const handleSubmit = async () => {
    let values;
    try {
      values = await form.validateFields();
    } catch {
      return; // Ant Form đã tự hiện lỗi dưới từng ô
    }

    if (orderItems.length === 0) {
      message.warning('Vui lòng thêm ít nhất 1 sản phẩm!');
      return;
    }

    setLoading(true);
    setFailure(null);
    try {
      await onSuccess({
        customerId: values.customerId,
        employeeId: values.employeeId,
        items: orderItems.map(toRequestItem)
      });
    } catch (error) {
      const shortages = getShortages(error);
      setFailure(shortages
        ? { shortages }
        : { message: error.message, details: toErrorDetails(error, orderItems) });
    } finally {
      setLoading(false);
    }
  };

  // Columns cho bảng sản phẩm trong đơn
  const itemColumns = [
    {
      title: 'Sản phẩm',
      dataIndex: 'productName',
      key: 'productName',
      render: (text, record) => (
        <div>
          <div style={{ fontWeight: 500 }}>{text}</div>
          <small style={{ color: '#666' }}>{record.productCode}</small>
        </div>
      )
    },
    {
      title: 'ĐVT',
      key: 'unit',
      width: 70,
      align: 'center',
      render: (_, record) => productById.get(record.productId)?.unit
    },
    {
      title: 'Bán được',
      key: 'available',
      width: 100,
      align: 'right',
      render: (_, record) => {
        const held = heldByThisOrder(record.productId);
        return (
          <div>
            {productById.get(record.productId)?.stock}
            {held > 0 && <div style={{ fontSize: 12, color: '#666' }}>đang giữ {held}</div>}
          </div>
        );
      }
    },
    {
      title: 'Số lượng',
      dataIndex: 'quantity',
      key: 'quantity',
      width: 100,
      render: (qty, record) => (
        <InputNumber
          min={1}
          value={qty}
          onChange={(value) => handleQuantityChange(record.productId, value)}
          size="small"
          style={{ width: 70 }}
        />
      )
    },
    {
      title: 'Đơn giá',
      dataIndex: 'price',
      key: 'price',
      width: 130,
      render: (price, record) => (
        <InputNumber
          min={0}
          value={price}
          onChange={(value) => handlePriceChange(record.productId, value)}
          formatter={value => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
          parser={value => value.replace(/\$\s?|(,*)/g, '')}
          size="small"
          style={{ width: 110 }}
        />
      )
    },
    {
      title: 'Thành tiền',
      dataIndex: 'subtotal',
      key: 'subtotal',
      width: 120,
      align: 'right',
      render: (subtotal) => (
        <Text strong style={{ color: '#1890ff' }}>
          {formatCurrency(subtotal)}
        </Text>
      )
    },
    {
      title: '',
      key: 'action',
      width: 50,
      render: (_, record) => (
        <Button
          type="text"
          danger
          icon={<DeleteOutlined />}
          onClick={() => handleRemoveItem(record.productId)}
          size="small"
        />
      )
    }
  ];

  return (
    <Modal
      title={
        <Space>
          <ShoppingCartOutlined />
          {isEditing ? `Sửa đơn hàng #${order?.id}` : 'Tạo đơn hàng mới'}
        </Space>
      }
      open={visible}
      onOk={handleSubmit}
      onCancel={onCancel}
      confirmLoading={loading}
      okText={isEditing ? 'Cập nhật' : 'Tạo đơn hàng'}
      cancelText="Hủy"
      width={900}
      destroyOnClose
    >
      <Form form={form} layout="vertical">
        {/* Chọn khách hàng */}
        <Form.Item
          name="customerId"
          label="Khách hàng"
          rules={[{ required: true, message: 'Vui lòng chọn khách hàng!' }]}
        >
          <Select
            placeholder="Chọn khách hàng"
            showSearch
            optionFilterProp="children"
            style={{ width: '100%' }}
          >
            {customers.map(c => (
              <Select.Option key={c.id} value={c.id}>
                {c.name} - {c.phone}
              </Select.Option>
            ))}
          </Select>
        </Form.Item>

        {canAssignEmployee && (
          <Form.Item
            name="employeeId"
            label="Nhân viên bán hàng"
            extra={isEditing ? undefined : 'Để trống thì đơn được ghi cho nhân viên của bạn'}
          >
            <Select
              placeholder="Chọn nhân viên"
              allowClear={!isEditing}
              showSearch
              optionFilterProp="label"
              options={toEmployeeOptions(employees, order?.employeeId)}
            />
          </Form.Item>
        )}

        <Divider>Sản phẩm trong đơn</Divider>

        {/* Thêm sản phẩm */}
        <Card size="small" style={{ marginBottom: 16, background: '#fafafa' }}>
          <Space wrap>
            <Select
              placeholder="Chọn sản phẩm"
              value={selectedProduct}
              onChange={setSelectedProduct}
              style={{ width: 'min(360px, calc(100vw - 96px))' }}
              popupMatchSelectWidth={false}
              showSearch
              optionFilterProp="children"
            >
              {products.map(p => (
                <Select.Option key={p.id} value={p.id}>
                  {`${p.code} - ${p.name} (${formatCurrency(p.sellPrice)}/${p.unit}) · bán được ${p.stock}`}
                </Select.Option>
              ))}
            </Select>
            
            <InputNumber
              placeholder="SL"
              min={1}
              value={quantity}
              onChange={setQuantity}
              style={{ width: 80 }}
            />
            
            <Button 
              type="primary" 
              icon={<PlusOutlined />}
              onClick={handleAddItem}
            >
              Thêm
            </Button>
          </Space>
        </Card>

        {/* Danh sách sản phẩm */}
        {orderItems.length > 0 ? (
          <Table
            columns={itemColumns}
            dataSource={orderItems}
            rowKey="productId"
            pagination={false}
            size="small"
            scroll={{ x: 720 }}
            summary={() => (
              <Table.Summary>
                <Table.Summary.Row>
                  <Table.Summary.Cell index={0} colSpan={5}>
                    <Text strong>Tổng cộng ({orderItems.length} sản phẩm)</Text>
                  </Table.Summary.Cell>
                  <Table.Summary.Cell index={1} align="right">
                    <Title level={4} style={{ margin: 0, color: '#cf1322' }}>
                      {formatCurrency(totalAmount)}
                    </Title>
                  </Table.Summary.Cell>
                  <Table.Summary.Cell index={2} />
                </Table.Summary.Row>
              </Table.Summary>
            )}
          />
        ) : (
          <Empty 
            description="Chưa có sản phẩm nào" 
            image={Empty.PRESENTED_IMAGE_SIMPLE}
          />
        )}

        {failure?.shortages && (
          <ShortageList
            title="Không đủ hàng, đơn chưa được lưu"
            shortages={failure.shortages}
            style={{ marginTop: 16 }}
          />
        )}
        {failure && !failure.shortages && (
          <Alert
            type="error"
            showIcon
            style={{ marginTop: 16 }}
            message={failure.details.length ? 'Dữ liệu chưa hợp lệ, đơn chưa được lưu' : failure.message}
            description={failure.details.length > 0 && failure.details.map(d => <div key={d.field}>{d.text}</div>)}
          />
        )}
      </Form>
    </Modal>
  );
};

export default OrderFormModal;

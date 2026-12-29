import { useState, useEffect } from 'react';
import { 
  Table, Button, Space, Input, message, Tag,
  Tooltip, Card, Row, Col, Statistic, Select,
  DatePicker, Dropdown, Badge
} from 'antd';
import { 
  PlusOutlined, EyeOutlined, EditOutlined,
  SearchOutlined, ReloadOutlined, ShoppingCartOutlined,
  ClockCircleOutlined, CheckCircleOutlined,
  CarOutlined, MoreOutlined, DollarOutlined
} from '@ant-design/icons';
import { PageHeader, Loading, getShortages, showStockError } from '../../components/common';
import { formatCurrency, formatDateTime } from '../../utils/formatters';
import OrderFormModal from './OrderFormModal';
import OrderDetailModal from './OrderDetailModal';
import orderApi from '../../api/orderApi';
import customerApi from '../../api/customerApi';
import productApi from '../../api/productApi';
import employeeApi from '../../api/employeeApi';
import { usePermission } from '../../hooks/usePermission';
import { loadIf } from '../../utils/loadIf';
import {
  ORDER_STATUS, StockStatusTag, canCancelOrder, canEditOrder, nextOrderStep
} from './orderRules';

const { RangePicker } = DatePicker;

const OrderList = () => {
  const [loading, setLoading] = useState(true);
  const [orders, setOrders] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [products, setProducts] = useState([]);
  const [employees, setEmployees] = useState([]);
  const [searchText, setSearchText] = useState('');
  const [filterStatus, setFilterStatus] = useState(null);
  const [filterCustomer, setFilterCustomer] = useState(null);
  const [dateRange, setDateRange] = useState(null);
  const [formModalVisible, setFormModalVisible] = useState(false);
  const [detailModalVisible, setDetailModalVisible] = useState(false);
  const [selectedOrder, setSelectedOrder] = useState(null);
  const { can } = usePermission();
  const canEdit = can('orders.edit');
  const canViewPayment = can('orders.viewPayment');
  const canViewCustomers = can('customers.view');
  const canAssignEmployee = can('orders.assignEmployee');

  useEffect(() => {
    fetchData();
  }, []);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [ordersRes, customersRes, productsRes, employeesRes] = await Promise.all([
        orderApi.getAll(),
        loadIf(canViewCustomers, customerApi.getAll),
        loadIf(canEdit, productApi.getAll),
        loadIf(canAssignEmployee, employeeApi.getAll)
      ]);
      
      const ordersData = ordersRes.data || ordersRes;
      const customersData = customersRes.data || customersRes;
      const productsData = productsRes.data || productsRes;
      const employeesData = employeesRes.data || employeesRes;
      
      setOrders(Array.isArray(ordersData) ? ordersData : []);
      setCustomers(Array.isArray(customersData) ? customersData : []);
      setProducts(Array.isArray(productsData) ? productsData : []);
      setEmployees(Array.isArray(employeesData) ? employeesData : []);
    } catch (error) {
      message.error(error.message || 'Không thể tải dữ liệu');
    } finally {
      setLoading(false);
    }
  };

  // Số bán được đổi sau mỗi lần giữ hoặc trả hàng. Tải hỏng thì giữ số đang có, server vẫn chặn
  const refreshProducts = async () => {
    if (!canEdit) return;
    try {
      const res = await productApi.getAll();
      setProducts(res.data || res);
    } catch {
      // Không chặn thao tác đang làm
    }
  };

  // Ghép bản server vừa trả vào dòng cũ, vì dòng danh sách và chi tiết không cùng đủ trường
  const applyOrder = (updated) => {
    setOrders(prev => prev.map(o => o.id === updated.id ? { ...o, ...updated } : o));
  };

  // Thao tác bị từ chối thường là do đơn đã đổi ở nơi khác: lấy lại số mới của server
  const reloadOrders = async () => {
    try {
      const res = await orderApi.getAll();
      setOrders(res.data || res);
    } catch {
      // Lỗi của thao tác vừa rồi đã được báo, giữ danh sách đang có
    }
  };

  // Cửa sổ chi tiết đang mở cũng phải theo số mới. Form sửa thì không, để khỏi mất dữ liệu đang nhập
  const syncOrder = async (id) => {
    try {
      const res = await orderApi.getById(id);
      const fresh = res.data || res;
      applyOrder(fresh);
      setSelectedOrder(prev => (prev?.id === id ? fresh : prev));
    } catch {
      reloadOrders();
    }
  };

  // Handlers
  const handleCreate = () => {
    refreshProducts();
    setSelectedOrder(null);
    setFormModalVisible(true);
  };

  // Dòng trong danh sách không có sản phẩm, nên xem hay sửa đều phải tải chi tiết
  const openWithDetail = async (record, openModal) => {
    try {
      const res = await orderApi.getById(record.id);
      setSelectedOrder(res.data || res);
      openModal(true);
    } catch (error) {
      message.error(error.message || 'Không thể tải chi tiết đơn hàng');
      reloadOrders();
    }
  };

  const handleViewDetail = (record) => openWithDetail(record, setDetailModalVisible);

  const handleEdit = (record) => {
    refreshProducts();
    openWithDetail(record, setFormModalVisible);
  };

  const handleUpdateStatus = async (record, newStatus) => {
    try {
      const res = await orderApi.updateStatus(record.id, newStatus);
      applyOrder(res.data || res);
      message.success(`Cập nhật trạng thái thành công!`);
      setDetailModalVisible(false);
    } catch (error) {
      message.error(error.message || 'Không thể cập nhật trạng thái');
      syncOrder(record.id);
    }
  };

  const handleCancel = async (record) => {
    try {
      const res = await orderApi.cancel(record.id);
      applyOrder(res.data || res);
      message.success('Đã hủy đơn hàng');
      setDetailModalVisible(false);
    } catch (error) {
      message.error(error.message || 'Không thể hủy đơn hàng');
      syncOrder(record.id);
    }
  };

  const handleReserve = async (record) => {
    try {
      const res = await orderApi.reserve(record.id);
      const updated = res.data || res;
      applyOrder(updated);
      setSelectedOrder(updated);
      message.success('Đã giữ hàng cho đơn');
    } catch (error) {
      const shortages = getShortages(error);
      if (shortages) setSelectedOrder({ ...record, shortages });
      showStockError(error, 'Không thể giữ hàng');
      if (!shortages) syncOrder(record.id);
    }
  };

  /** Lỗi thì ném lại để form giữ nguyên dữ liệu và hiện lý do. */
  const handleFormSuccess = async (orderData) => {
    try {
      if (selectedOrder) {
        // Update
        const res = await orderApi.update(selectedOrder.id, orderData);
        applyOrder(res.data || res);
        message.success('Cập nhật đơn hàng thành công!');
      } else {
        // Create
        const res = await orderApi.create(orderData);
        const created = res.data || res;
        setOrders(prev => [...prev, created]);
        message.success('Tạo đơn hàng thành công!');
      }
      setFormModalVisible(false);
      setSelectedOrder(null);
    } catch (error) {
      if (getShortages(error)) await refreshProducts();
      if (selectedOrder && error.status === 409) reloadOrders();
      throw error;
    }
  };

  // Filter orders
  const filteredOrders = orders.filter(order => {
    const matchSearch = 
      !searchText || 
      order.customerName?.toLowerCase().includes(searchText.toLowerCase()) ||
      String(order.id).includes(searchText);
    
    const matchStatus = !filterStatus || order.status === filterStatus;
    const matchCustomer = !filterCustomer || order.customerId === filterCustomer;
    
    let matchDate = true;
    if (dateRange && dateRange[0] && dateRange[1]) {
      const orderDate = new Date(order.createdDate);
      matchDate = orderDate >= dateRange[0].startOf('day') && orderDate <= dateRange[1].endOf('day');
    }
    
    return matchSearch && matchStatus && matchCustomer && matchDate;
  });

  // Statistics
  const stats = {
    total: orders.length,
    pending: orders.filter(o => o.status === 'PENDING').length,
    processing: orders.filter(o => ['CONFIRMED', 'PROCESSING', 'SHIPPING'].includes(o.status)).length,
    completed: orders.filter(o => o.status === 'COMPLETED').length,
    totalRevenue: orders.filter(o => o.status === 'COMPLETED').reduce((sum, o) => sum + (o.total || 0), 0),
    totalDebt: orders.reduce((sum, o) => sum + (o.status === 'CANCELLED' ? 0 : o.remainingDebt || 0), 0)
  };

  // Action menu for each row
  const getActionMenu = (record) => {
    const step = nextOrderStep(record, can);
    return {
      items: [
        {
          key: 'view',
          label: 'Xem chi tiết',
          icon: <EyeOutlined />,
          onClick: () => handleViewDetail(record)
        },
        canEditOrder(record, can) && {
          key: 'edit',
          label: 'Chỉnh sửa',
          icon: <EditOutlined />,
          onClick: () => handleEdit(record)
        },
        step && {
          key: step.key,
          label: step.disabledReason ? (
            <div>
              {step.label}
              <div style={{ fontSize: 12 }}>{step.disabledReason}</div>
            </div>
          ) : step.label,
          disabled: !!step.disabledReason,
          onClick: () => handleUpdateStatus(record, step.status)
        },
        canCancelOrder(record, can) && {
          key: 'cancel',
          label: 'Hủy đơn',
          danger: true,
          onClick: () => handleCancel(record)
        }
      ].filter(Boolean)
    };
  };

  // Table columns
  const columns = [
    {
      title: 'Mã đơn',
      dataIndex: 'id',
      key: 'id',
      width: 80,
      fixed: 'left',
      render: (id) => <span style={{ fontWeight: 500, color: '#1890ff' }}>#{id}</span>
    },
    {
      title: 'Khách hàng',
      dataIndex: 'customerName',
      key: 'customerName',
      width: 200,
      ellipsis: true,
      render: (name, record) => (
        <div>
          <div style={{ fontWeight: 500 }}>{name}</div>
        </div>
      )
    },
    {
      title: 'Ngày tạo',
      dataIndex: 'createdDate',
      key: 'createdDate',
      width: 150,
      render: (date) => formatDateTime(date),
      sorter: (a, b) => new Date(a.createdDate) - new Date(b.createdDate)
    },
    {
      title: 'Tổng tiền',
      dataIndex: 'total',
      key: 'total',
      width: 130,
      align: 'right',
      render: (total) => <span style={{ fontWeight: 600 }}>{formatCurrency(total)}</span>,
      sorter: (a, b) => a.total - b.total
    },
    canViewPayment && {
      title: 'Thanh toán',
      key: 'payment',
      width: 140,
      align: 'right',
      render: (_, record) => {
        const debt = record.remainingDebt || 0;
        const isPaid = debt <= 0;
        return (
          <div>
            <div style={{ color: '#52c41a' }}>{formatCurrency(record.paidAmount || 0)}</div>
            {!isPaid && record.status !== 'CANCELLED' && (
              <small style={{ color: '#cf1322' }}>Còn nợ: {formatCurrency(debt)}</small>
            )}
          </div>
        );
      }
    },
    {
      title: 'Trạng thái',
      dataIndex: 'status',
      key: 'status',
      width: 130,
      render: (status) => {
        const statusConfig = ORDER_STATUS[status] || { label: status, color: 'default' };
        return (
          <Tag color={statusConfig.color} icon={statusConfig.icon}>
            {statusConfig.label}
          </Tag>
        );
      },
      filters: Object.entries(ORDER_STATUS).map(([key, value]) => ({
        text: value.label,
        value: key
      })),
      onFilter: (value, record) => record.status === value
    },
    {
      title: 'Hàng',
      dataIndex: 'stockStatus',
      key: 'stockStatus',
      width: 130,
      render: (stockStatus) => <StockStatusTag status={stockStatus} />
    },
    {
      title: 'NV bán hàng',
      dataIndex: 'employeeName',
      key: 'employeeName',
      width: 120,
      ellipsis: true
    },
    {
      title: '',
      key: 'actions',
      width: 60,
      fixed: 'right',
      render: (_, record) => (
        <Dropdown menu={getActionMenu(record)} trigger={['click']}>
          <Button type="text" icon={<MoreOutlined />} />
        </Dropdown>
      )
    }
  ].filter(Boolean);

  if (loading) {
    return <Loading tip="Đang tải đơn hàng..." />;
  }

  return (
    <div>
      <PageHeader
        title="Quản lý đơn hàng"
        subtitle="Tạo và quản lý đơn hàng bán vật liệu xây dựng"
        breadcrumbs={[
          { title: 'Bán hàng' },
          { title: 'Đơn hàng' }
        ]}
        extra={
          <Space>
            <Button icon={<ReloadOutlined />} onClick={fetchData}>
              Làm mới
            </Button>
            {canEdit && (
              <Button type="primary" icon={<PlusOutlined />} onClick={handleCreate}>
                Tạo đơn hàng
              </Button>
            )}
          </Space>
        }
      />

      {/* Statistics */}
      <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
        <Col xs={12} sm={8} md={4}>
          <Card size="small" hoverable>
            <Statistic 
              title="Tổng đơn" 
              value={stats.total}
              prefix={<ShoppingCartOutlined />}
              valueStyle={{ color: '#1890ff' }}
            />
          </Card>
        </Col>
        <Col xs={12} sm={8} md={4}>
          <Card size="small" hoverable>
            <Statistic 
              title="Chờ xử lý" 
              value={stats.pending}
              prefix={<ClockCircleOutlined />}
              valueStyle={{ color: '#faad14' }}
            />
          </Card>
        </Col>
        <Col xs={12} sm={8} md={4}>
          <Card size="small" hoverable>
            <Statistic 
              title="Đang xử lý" 
              value={stats.processing}
              prefix={<CarOutlined />}
              valueStyle={{ color: '#1890ff' }}
            />
          </Card>
        </Col>
        <Col xs={12} sm={8} md={4}>
          <Card size="small" hoverable>
            <Statistic 
              title="Hoàn thành" 
              value={stats.completed}
              prefix={<CheckCircleOutlined />}
              valueStyle={{ color: '#52c41a' }}
            />
          </Card>
        </Col>
        <Col xs={12} sm={8} md={4}>
          <Card size="small" hoverable>
            <Statistic 
              title="Doanh thu" 
              value={stats.totalRevenue}
              formatter={(value) => formatCurrency(value)}
              valueStyle={{ color: '#52c41a', fontSize: 16 }}
            />
          </Card>
        </Col>
        {canViewPayment && (
          <Col xs={12} sm={8} md={4}>
            <Card size="small" hoverable>
              <Statistic 
                title="Công nợ" 
                value={stats.totalDebt}
                prefix={<DollarOutlined />}
                formatter={(value) => formatCurrency(value)}
                valueStyle={{ color: '#cf1322', fontSize: 16 }}
              />
            </Card>
          </Col>
        )}
      </Row>

      {/* Filters */}
      <Card style={{ marginBottom: 16 }}>
        <Space wrap>
          <Input.Search
            placeholder="Tìm theo mã đơn, tên khách..."
            prefix={<SearchOutlined />}
            value={searchText}
            onChange={(e) => setSearchText(e.target.value)}
            style={{ width: 220 }}
            allowClear
          />
          
          <Select
            placeholder="Trạng thái"
            value={filterStatus}
            onChange={setFilterStatus}
            style={{ width: 150 }}
            allowClear
          >
            {Object.entries(ORDER_STATUS).map(([key, value]) => (
              <Select.Option key={key} value={key}>
                <Tag color={value.color}>{value.label}</Tag>
              </Select.Option>
            ))}
          </Select>
          
          {canViewCustomers && (
            <Select
              placeholder="Khách hàng"
              value={filterCustomer}
              onChange={setFilterCustomer}
              style={{ width: 200 }}
              allowClear
              showSearch
              optionFilterProp="children"
            >
              {customers.map(c => (
                <Select.Option key={c.id} value={c.id}>
                  {c.name}
                </Select.Option>
              ))}
            </Select>
          )}
          
          <RangePicker 
            placeholder={['Từ ngày', 'Đến ngày']}
            onChange={setDateRange}
            format="DD/MM/YYYY"
          />
        </Space>
      </Card>

      {/* Table */}
      <Card>
        <Table
          columns={columns}
          dataSource={filteredOrders}
          rowKey="id"
          scroll={{ x: 1330 }}
          pagination={{
            pageSize: 10,
            showSizeChanger: true,
            showTotal: (total) => `Tổng ${total} đơn hàng`
          }}
        />
      </Card>

      {/* Modal Create/Edit */}
      {canEdit && (
        <OrderFormModal
          visible={formModalVisible}
          order={selectedOrder}
          customers={customers}
          products={products}
          employees={employees}
          canAssignEmployee={canAssignEmployee}
          onCancel={() => {
            setFormModalVisible(false);
            setSelectedOrder(null);
          }}
          onSuccess={handleFormSuccess}
        />
      )}

      {/* Modal Detail */}
      <OrderDetailModal
        visible={detailModalVisible}
        order={selectedOrder}
        onCancel={() => {
          setDetailModalVisible(false);
          setSelectedOrder(null);
        }}
        onUpdateStatus={handleUpdateStatus}
        onCancelOrder={handleCancel}
        onReserve={handleReserve}
      />
    </div>
  );
};

export default OrderList;

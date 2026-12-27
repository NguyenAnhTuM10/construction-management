import { useState, useEffect } from 'react';
import { 
  Table, Button, Space, Input, message, 
  Tooltip, Popconfirm, Card, Modal, Form,
  Row, Col, Statistic
} from 'antd';
import { 
  PlusOutlined, EditOutlined, DeleteOutlined, 
  SearchOutlined, FolderOutlined, ReloadOutlined
} from '@ant-design/icons';
import { PageHeader, Loading } from '../../components/common';
import { usePermission } from '../../hooks/usePermission';
import categoryApi from '../../api/categoryApi';

const CategoryList = () => {
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [categories, setCategories] = useState([]);
  const [searchText, setSearchText] = useState('');
  const [modalVisible, setModalVisible] = useState(false);
  const [editingCategory, setEditingCategory] = useState(null);
  const [form] = Form.useForm();
  const { can } = usePermission();
  const canManage = can('categories.manage');

  useEffect(() => {
    fetchCategories();
  }, []);

  const fetchCategories = async () => {
    setLoading(true);
    try {
      const res = await categoryApi.getAll();
      setCategories(res.data || []);
    } catch (error) {
      message.error(error.message || 'Không thể tải danh mục');
    } finally {
      setLoading(false);
    }
  };

  // Mở modal tạo mới
  const handleCreate = () => {
    setEditingCategory(null);
    form.resetFields();
    setModalVisible(true);
  };

  // Mở modal sửa
  const handleEdit = (record) => {
    setEditingCategory(record);
    form.setFieldsValue({ name: record.name });
    setModalVisible(true);
  };

  // Xóa danh mục
  const handleDelete = async (record) => {
    try {
      await categoryApi.delete(record.id);
      message.success('Đã xóa danh mục');
      fetchCategories();
    } catch (error) {
      message.error(error.message || 'Không thể xóa danh mục');
    }
  };

  const saveCategory = (values) => (editingCategory
    ? categoryApi.update(editingCategory.id, values)
    : categoryApi.create(values));

  // Submit form
  const handleSubmit = async () => {
    try {
      const values = await form.validateFields();
      setSaving(true);
      await saveCategory(values);
      message.success(editingCategory ? 'Cập nhật danh mục thành công!' : 'Tạo danh mục thành công!');
      setModalVisible(false);
      form.resetFields();
      fetchCategories();
    } catch (error) {
      // Lỗi kiểm tra form đã hiện dưới từng ô
      if (!error?.errorFields) message.error(error.message || 'Có lỗi xảy ra');
    } finally {
      setSaving(false);
    }
  };

  // Filter categories
  const filteredCategories = categories.filter(cat =>
    cat.name.toLowerCase().includes(searchText.toLowerCase())
  );

  // Table columns
  const columns = [
    {
      title: 'ID',
      dataIndex: 'id',
      key: 'id',
      width: 70,
      sorter: (a, b) => a.id - b.id
    },
    {
      title: 'Tên danh mục',
      dataIndex: 'name',
      key: 'name',
      render: (text) => (
        <Space>
          <FolderOutlined style={{ color: '#1890ff' }} />
          <span style={{ fontWeight: 500 }}>{text}</span>
        </Space>
      ),
      sorter: (a, b) => a.name.localeCompare(b.name)
    },
    canManage && {
      title: 'Thao tác',
      key: 'actions',
      width: 120,
      render: (_, record) => (
        <Space size="small">
          <Tooltip title="Sửa">
            <Button 
              type="text" 
              icon={<EditOutlined />}
              onClick={() => handleEdit(record)}
            />
          </Tooltip>
          
          <Tooltip title="Xóa">
            <Popconfirm
              title="Xác nhận xóa danh mục này?"
              onConfirm={() => handleDelete(record)}
              okText="Xóa"
              cancelText="Hủy"
            >
              <Button type="text" danger icon={<DeleteOutlined />} />
            </Popconfirm>
          </Tooltip>
        </Space>
      )
    }
  ].filter(Boolean);

  if (loading) {
    return <Loading tip="Đang tải danh mục..." />;
  }

  return (
    <div>
      <PageHeader
        title="Quản lý danh mục"
        subtitle="Quản lý danh mục sản phẩm vật liệu xây dựng"
        breadcrumbs={[
          { title: 'Sản phẩm' },
          { title: 'Danh mục' }
        ]}
        extra={
          <Space>
            <Button icon={<ReloadOutlined />} onClick={fetchCategories}>
              Làm mới
            </Button>
            {canManage && (
              <Button type="primary" icon={<PlusOutlined />} onClick={handleCreate}>
                Thêm danh mục
              </Button>
            )}
          </Space>
        }
      />

      {/* Statistics */}
      <Row gutter={[16, 16]} style={{ marginBottom: 24 }}>
        <Col xs={12} sm={8} md={6}>
          <Card size="small" hoverable>
            <Statistic 
              title="Tổng danh mục" 
              value={categories.length}
              prefix={<FolderOutlined />}
              valueStyle={{ color: '#1890ff' }}
            />
          </Card>
        </Col>
      </Row>

      {/* Search */}
      <Card style={{ marginBottom: 16 }}>
        <Input.Search
          placeholder="Tìm kiếm theo tên danh mục..."
          prefix={<SearchOutlined />}
          value={searchText}
          onChange={(e) => setSearchText(e.target.value)}
          style={{ width: 300 }}
          allowClear
        />
      </Card>

      {/* Table */}
      <Card>
        <Table
          columns={columns}
          dataSource={filteredCategories}
          rowKey="id"
          pagination={{
            pageSize: 10,
            showSizeChanger: true,
            showTotal: (total) => `Tổng ${total} danh mục`
          }}
        />
      </Card>

      {/* Modal Create/Edit */}
      <Modal
        title={editingCategory ? 'Sửa danh mục' : 'Thêm danh mục mới'}
        open={modalVisible}
        onOk={handleSubmit}
        confirmLoading={saving}
        onCancel={() => {
          setModalVisible(false);
          form.resetFields();
        }}
        okText={editingCategory ? 'Cập nhật' : 'Tạo mới'}
        cancelText="Hủy"
      >
        <Form
          form={form}
          layout="vertical"
          style={{ marginTop: 16 }}
        >
          <Form.Item
            name="name"
            label="Tên danh mục"
            rules={[
              { required: true, whitespace: true, message: 'Vui lòng nhập tên danh mục!' },
              { min: 2, message: 'Tên danh mục tối thiểu 2 ký tự!' },
              { max: 100, message: 'Tên danh mục tối đa 100 ký tự!' }
            ]}
          >
            <Input 
              prefix={<FolderOutlined />}
              placeholder="Nhập tên danh mục"
            />
          </Form.Item>
        </Form>
      </Modal>
    </div>
  );
};

export default CategoryList;

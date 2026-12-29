import { useState, useMemo } from 'react';
import { Layout, Menu } from 'antd';
import { useNavigate, useLocation } from 'react-router-dom';
import { HomeOutlined } from '@ant-design/icons';
import { usePermission } from '../../hooks/usePermission';
import { buildMenuItems } from '../../routes/navigation';

const { Sider } = Layout;

const Sidebar = ({ collapsed, onCollapse, isNarrow }) => {
  const navigate = useNavigate();
  const location = useLocation();
  const { can } = usePermission();

  // Lấy phần đầu của đường dẫn làm mục đang chọn
  const selectedKey = useMemo(
    () => location.pathname.split('/').filter(Boolean)[0] || '',
    [location.pathname],
  );

  const menuItems = useMemo(() => buildMenuItems(can), [can]);

  // Handle menu click
  const handleMenuClick = ({ key }) => {
    navigate(`/${key}`);
    if (isNarrow) onCollapse(true);
  };

  return (
    <Sider
      collapsible
      collapsed={collapsed}
      onCollapse={onCollapse}
      collapsedWidth={isNarrow ? 0 : 80}
      // Màn hẹp đóng mở bằng nút trên thanh đầu trang
      trigger={isNarrow ? null : undefined}
      style={{
        overflow: 'auto',
        height: '100vh',
        position: 'fixed',
        left: 0,
        top: 0,
        bottom: 0,
        zIndex: 100,
        paddingBottom: 48
      }}
      theme="dark"
    >
      {/* Logo */}
      <div style={{
        height: 64,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        background: 'rgba(255, 255, 255, 0.1)',
        margin: 0,
        position: 'sticky',
        top: 0,
        zIndex: 1
      }}>
        <HomeOutlined style={{ 
          fontSize: collapsed ? 24 : 28, 
          color: '#fff' 
        }} />
        {!collapsed && (
          <span style={{ 
            color: '#fff', 
            marginLeft: 10, 
            fontSize: 16,
            fontWeight: 'bold',
            whiteSpace: 'nowrap'
          }}>
            VLXD Manager
          </span>
        )}
      </div>

      {/* Menu */}
      <Menu
        theme="dark"
        mode="inline"
        selectedKeys={[selectedKey]}
        items={menuItems}
        onClick={handleMenuClick}
        style={{ borderRight: 0, paddingBottom: 50 }}
      />
    </Sider>
  );
};

export default Sidebar;

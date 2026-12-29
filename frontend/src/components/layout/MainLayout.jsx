import { Suspense, useEffect, useState } from 'react';
import { Grid, Layout } from 'antd';
import { Outlet } from 'react-router-dom';
import Sidebar from './Sidebar';
import Header from './Header';
import { Loading, SessionTimeout } from '../common';

const { Content } = Layout;

const MainLayout = () => {
  const [collapsed, setCollapsed] = useState(false);
  // Màn hẹp: menu ẩn hẳn, mở ra thì đè lên nội dung. Lần dựng đầu chưa đo được nên `md` còn trống
  const isNarrow = Grid.useBreakpoint().md === false;
  const sideWidth = collapsed ? 80 : 200;

  useEffect(() => {
    setCollapsed(isNarrow);
  }, [isNarrow]);

  return (
    <Layout style={{ minHeight: '100vh' }}>
      {/* Session Timeout Warning */}
      <SessionTimeout />
      
      {/* Sidebar */}
      <Sidebar 
        collapsed={collapsed} 
        onCollapse={setCollapsed} 
        isNarrow={isNarrow}
      />
      {isNarrow && !collapsed && (
        <div
          aria-hidden="true"
          onClick={() => setCollapsed(true)}
          style={{ position: 'fixed', inset: 0, background: 'rgba(0, 0, 0, 0.45)', zIndex: 99 }}
        />
      )}

      {/* Main Content Area */}
      <Layout style={{ 
        marginLeft: isNarrow ? 0 : sideWidth,
        // Không co được thì bảng rộng đẩy cả trang ra ngoài màn hình
        minWidth: 0,
        transition: 'margin-left 0.2s'
      }}>
        {/* Header */}
        <Header 
          collapsed={collapsed}
          onToggle={() => setCollapsed(!collapsed)}
        />

        {/* Content */}
        <Content style={{
          margin: isNarrow ? 8 : 24,
          padding: isNarrow ? 12 : 24,
          background: '#fff',
          borderRadius: 8,
          minHeight: 'calc(100vh - 64px - 48px)' // Trừ header và margin
        }}>
          <Suspense fallback={<Loading />}>
            <Outlet />
          </Suspense>
        </Content>
      </Layout>
    </Layout>
  );
};

export default MainLayout;

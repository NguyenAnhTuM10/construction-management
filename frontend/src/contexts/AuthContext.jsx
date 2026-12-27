import { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { message } from 'antd';
import { authApi } from '../api';
import { 
  saveAuthData, 
  clearAuthData, 
  getAccessToken, 
  getRefreshToken,
  getUser,
  setUser as setStoredUser
} from '../utils/storage';
import { STORAGE_KEYS } from '../utils/constants';

const LOGIN_ERRORS = {
  401: 'Tên đăng nhập hoặc mật khẩu không đúng.',
  403: 'Tài khoản của bạn đã bị khóa.',
};

// Tạo context
const AuthContext = createContext(null);

// Provider component
export const AuthProvider = ({ children }) => {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [isAuthenticated, setIsAuthenticated] = useState(false);

  // Tải lại trang: thông tin và vai trò lấy từ server, không tin localStorage
  useEffect(() => {
    const initAuth = async () => {
      if (getAccessToken()) {
        try {
          const response = await authApi.getMyInfo();
          setUser(response.data?.data || response.data);
          setIsAuthenticated(true);
        } catch {
          // axiosClient đã xử lý phiên hết hạn
          setUser(null);
          setIsAuthenticated(false);
        }
      }

      setLoading(false);
    };

    initAuth();
  }, []);

  // Lắng nghe sự kiện session hết hạn từ axiosClient (thay thế window.location.href)
  useEffect(() => {
    const handleSessionExpired = () => {
      setUser(null);
      setIsAuthenticated(false);
      setLoading(false);
    };

    window.addEventListener('auth:sessionExpired', handleSessionExpired);
    return () => window.removeEventListener('auth:sessionExpired', handleSessionExpired);
  }, []);

  // Tab khác đăng nhập bằng tài khoản khác hoặc đăng xuất: tải lại để không còn menu và dữ liệu của người trước
  useEffect(() => {
    const handleOtherTab = (event) => {
      if (event.key === STORAGE_KEYS.USER && getUser()?.username !== user?.username) {
        window.location.reload();
      }
    };

    window.addEventListener('storage', handleOtherTab);
    return () => window.removeEventListener('storage', handleOtherTab);
  }, [user?.username]);

  // Login function
  const login = useCallback(async (credentials) => {
    try {
      setLoading(true);
      
      // Gọi API login
      const response = await authApi.login(credentials);
      
      // API trả về ApiResponse<LoginResponse>
      // LoginResponse: {accessToken, refreshToken, tokenType, username, role}
      const loginData = response.data?.data || response.data;
      
      if (!loginData || !loginData.accessToken) {
        return { 
          success: false, 
          error: response.data?.message || 'Đăng nhập thất bại' 
        };
      }

      // Lưu vào storage
      saveAuthData(loginData);
      
      // Cập nhật state
      setUser({
        username: loginData.username,
        role: loginData.role
      });
      setIsAuthenticated(true);
      
      message.success('Đăng nhập thành công!');
      
      return { success: true };
    } catch (error) {
      // Ưu tiên thông báo của server (sai mật khẩu, tài khoản bị khóa)
      const errorMessage = error.data?.message
        || LOGIN_ERRORS[error.status]
        || 'Đăng nhập thất bại. Vui lòng thử lại.';

      return { success: false, error: errorMessage };
    } finally {
      setLoading(false);
    }
  }, []);

  // Logout function
  const logout = useCallback(async () => {
    try {
      const refreshToken = getRefreshToken();
      
      if (refreshToken) {
        // Gọi API logout
        await authApi.logout(refreshToken);
      }
    } catch {
      // Server không nhận được thì vẫn đăng xuất ở máy này
    } finally {
      // Luôn clear local data dù API có lỗi
      clearAuthData();
      setUser(null);
      setIsAuthenticated(false);
      message.success('Đã đăng xuất!');
    }
  }, []);

  // Update user info
  const updateUser = useCallback((userData) => {
    setUser(prev => {
      const newUser = { ...prev, ...userData };
      setStoredUser(newUser);
      return newUser;
    });
  }, []);

  // Context value
  const value = {
    user,
    loading,
    isAuthenticated,
    login,
    logout,
    updateUser
  };

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
};

// Custom hook để sử dụng Auth context
export const useAuth = () => {
  const context = useContext(AuthContext);
  
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  
  return context;
};

export default AuthContext;

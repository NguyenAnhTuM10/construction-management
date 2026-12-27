import axios from 'axios';
import { API_URL } from '../utils/constants';
import {
  getAccessToken,
  getRefreshToken,
  setTokens,
  clearAuthData
} from '../utils/storage';

const TIMEOUT = 30000;

// Các API này trả 401 vì chính thông tin gửi lên sai, làm mới token không giúp gì
const NO_REFRESH_PATHS = ['/auth/login', '/auth/refresh', '/auth/logout'];

const FALLBACK_MESSAGES = {
  401: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
  403: 'Bạn không có quyền thực hiện thao tác này.',
};

const axiosClient = axios.create({
  baseURL: API_URL,
  headers: {
    'Content-Type': 'application/json',
  },
  timeout: TIMEOUT,
});

axiosClient.interceptors.request.use((config) => {
  const token = getAccessToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

const expireSession = () => {
  clearAuthData();
  window.dispatchEvent(new CustomEvent('auth:sessionExpired'));
};

const requestNewTokens = async () => {
  const usedToken = getRefreshToken();
  // Trong lúc chờ mà phiên đã đổi (đăng nhập lại, đăng xuất, tab khác làm mới) thì giữ phiên mới
  const sessionChanged = () => getRefreshToken() !== usedToken;

  try {
    if (!usedToken) throw new Error('Không còn refresh token');
    const response = await axios.post(
      `${API_URL}/auth/refresh`,
      { refreshToken: usedToken },
      { timeout: TIMEOUT },
    );
    if (sessionChanged()) return;
    const { accessToken, refreshToken } = response.data.data;
    setTokens(accessToken, refreshToken);
  } catch (error) {
    if (sessionChanged()) return;
    expireSession();
    throw error;
  }
};

// Các request lỗi cùng lúc dùng chung một lần làm mới
let pendingRefresh = null;

const refreshOnce = () => {
  pendingRefresh ??= requestNewTokens().finally(() => {
    pendingRefresh = null;
  });
  return pendingRefresh;
};

const canRefresh = (error) =>
  error.response?.status === 401
  && !error.config._retried
  && !NO_REFRESH_PATHS.includes(error.config.url);

const toAppError = (error) => {
  const status = error.response?.status;
  return {
    status,
    message: error.response?.data?.message || FALLBACK_MESSAGES[status] || error.message || 'Có lỗi xảy ra',
    data: error.response?.data,
  };
};

axiosClient.interceptors.response.use(
  // Trả về thẳng body ApiResponse
  (response) => response.data,
  async (error) => {
    if (!canRefresh(error)) {
      return Promise.reject(toAppError(error));
    }

    const request = error.config;
    request._retried = true;

    // Token trong kho đã khác token lúc gửi nghĩa là request khác vừa làm mới xong
    const currentToken = getAccessToken();
    if (!currentToken || request.headers.Authorization === `Bearer ${currentToken}`) {
      try {
        await refreshOnce();
      } catch {
        return Promise.reject(toAppError(error));
      }
    }

    return axiosClient(request);
  }
);

export default axiosClient;

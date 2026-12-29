import { useCallback, useEffect, useState } from 'react';

/**
 * Tải dữ liệu khi mở màn. Lỗi thì trả về `error` để màn không hiện nhầm là "không có gì phải làm".
 * `request` phải là hàm cố định (khai báo ngoài component hoặc lấy từ file api).
 */
export const useLoader = (request) => {
  const [state, setState] = useState({ data: null, error: null, loading: true });

  const reload = useCallback(async () => {
    setState((prev) => ({ ...prev, loading: true }));
    try {
      const res = await request();
      setState({ data: res.data || res, error: null, loading: false });
    } catch (error) {
      setState((prev) => ({ ...prev, error: error.message || 'Không thể tải dữ liệu', loading: false }));
    }
  }, [request]);

  useEffect(() => {
    reload();
  }, [reload]);

  return { ...state, reload };
};

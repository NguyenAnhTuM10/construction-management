import { useEffect, useState } from 'react';
import { message } from 'antd';
import { inventoryBalanceApi } from '../../api/inventoryApi';

/**
 * Số đang nằm trong một kho. Trả về hàm `quantityOf(productId)`: null khi chưa chọn kho hoặc chưa tải xong,
 * 0 khi kho không có món đó.
 */
export const useWarehouseStock = (warehouseId) => {
  const [stock, setStock] = useState({ warehouseId: null, quantities: null });

  useEffect(() => {
    if (!warehouseId) return undefined;
    // Đổi kho liên tục thì bỏ kết quả của kho chọn trước
    let outdated = false;
    inventoryBalanceApi.getByWarehouse(warehouseId)
      .then((res) => {
        const balances = res.data || res;
        if (!outdated) {
          setStock({ warehouseId, quantities: new Map(balances.map((b) => [b.productId, b.quantity])) });
        }
      })
      .catch((error) => {
        if (!outdated) message.error(error.message || 'Không thể tải tồn của kho');
      });
    return () => {
      outdated = true;
    };
  }, [warehouseId]);

  const quantities = stock.warehouseId === warehouseId ? stock.quantities : null;
  return (productId) => (quantities ? quantities.get(productId) ?? 0 : null);
};

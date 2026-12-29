/** Món thiếu hàng: đọc từ lỗi của server và hiện ra, dùng chung cho đơn hàng và phiếu kho. */
import { Alert, Modal, message } from 'antd';

/** Lỗi thiếu hàng thì trả về danh sách món thiếu, lỗi khác trả về null. */
export const getShortages = (error) => {
  const shortages = error?.data?.data?.shortages;
  return shortages?.length ? shortages : null;
};

const ShortageList = ({ title, shortages, style }) => (
  <Alert
    type="error"
    showIcon
    style={style}
    message={title}
    description={
      <ul style={{ paddingLeft: 16 }}>
        {shortages.map((item) => (
          <li key={item.productId}>
            {item.productName}: cần {item.requested}, còn {item.available}
          </li>
        ))}
      </ul>
    }
  />
);

/** Báo lỗi của một thao tác đụng tới hàng: thiếu hàng thì mở hộp liệt kê món thiếu. */
export const showStockError = (error, fallback) => {
  const shortages = getShortages(error);
  if (!shortages) {
    message.error(error.message || fallback);
    return;
  }
  Modal.error({
    title: 'Không đủ hàng',
    content: <ShortageList title={error.message || fallback} shortages={shortages} />,
  });
};

export default ShortageList;

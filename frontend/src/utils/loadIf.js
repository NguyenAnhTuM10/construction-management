/** Chỉ gọi API khi được phép; không thì coi như danh sách rỗng để khỏi nhận 403. */
export const loadIf = (allowed, request) => (allowed ? request() : Promise.resolve([]));

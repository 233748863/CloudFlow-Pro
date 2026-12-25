export interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface PageQueryParams {
  pageNum?: number;
  pageSize?: number;
}

export function emptyPageResult<T>(pageNum = 1, pageSize = 20): PageResult<T> {
  return { items: [], total: 0, pageNum, pageSize };
}

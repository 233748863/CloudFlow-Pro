/**
 * 将后端菜单 path 规范化为以 `/` 开头的绝对路径并剥离内联 query。
 */
export const normalizeMenuRoutePath = (path?: string): string => {
  const trimmed = (path || '').trim();
  if (!trimmed) {
    return '';
  }
  const [purePath] = trimmed.split('?');
  if (!purePath) {
    return '';
  }
  return purePath.startsWith('/') ? purePath : `/${purePath}`;
};

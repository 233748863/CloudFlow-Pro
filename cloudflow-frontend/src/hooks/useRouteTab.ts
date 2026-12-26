import * as React from 'react';
import { useLocation, useSearchParams } from 'react-router-dom';

/**
 * 多路由合并工作台专用的路径-页签同步 Hook。
 * - 响应 router.tsx 传入的 defaultTab 变更（同组件跨菜单路径切换时自动同步激活页签）
 * - 支持 URL 查询参数（默认 ?tab=...）直达指定页签
 * - 支持按权限过滤后的合法页签集合兜底，防止停留在无权页签
 */
export function useRouteTab<T extends string>(
  defaultTab: T,
  allowedTabs?: readonly T[],
  queryKey = 'tab',
): [T, (next: T) => void] {
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const queryVal = searchParams.get(queryKey) as T | null;

  // 按内容稳定 allowedTabs，避免调用方传内联数组字面量导致每次渲染引用变化而把页签重置回 defaultTab
  const allowedKey = allowedTabs ? allowedTabs.join('\u0000') : '';
  const allowedTabsRef = React.useRef(allowedTabs);
  allowedTabsRef.current = allowedTabs;

  const pickValidTab = React.useCallback((preferred: T | null, fallback: T): T => {
    const allowed = allowedTabsRef.current;
    if (preferred && (!allowed || allowed.includes(preferred))) {
      return preferred;
    }
    if (!allowed || allowed.includes(fallback)) {
      return fallback;
    }
    return allowed[0] ?? fallback;
  }, []);

  const [tab, setTab] = React.useState<T>(() => pickValidTab(queryVal, defaultTab));

  React.useEffect(() => {
    setTab(pickValidTab(queryVal, defaultTab));
    // 仅在路由路径、defaultTab 或查询参数变化时按路由目标同步页签
  }, [location.pathname, defaultTab, queryVal, pickValidTab]);

  React.useEffect(() => {
    const allowed = allowedTabsRef.current;
    if (!allowed || allowed.length === 0) {
      return;
    }
    setTab((prev) => (allowed.includes(prev) ? prev : pickValidTab(queryVal, defaultTab)));
  }, [allowedKey, defaultTab, queryVal, pickValidTab]);

  const handleSetTab = React.useCallback((next: T) => {
    const allowed = allowedTabsRef.current;
    if (allowed && !allowed.includes(next)) {
      return;
    }
    setTab(next);
  }, []);

  return [tab, handleSetTab];
}

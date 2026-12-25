/**
 * 全站唯一通用接口契约类型定义（对应后端 R<T> / PageQuery / PageResult<T> / RuleWarningVO）
 */

export interface RuleWarningVO {
  code?: string;
  ruleCode?: string;
  severity?: 'INFO' | 'WARNING' | 'WARN' | 'ERROR' | string;
  message: string;
}

export interface R<T = unknown> {
  code: number;
  msg: string;
  data: T;
  traceId?: string;
  warnings?: RuleWarningVO[];
}

export interface PageQuery {
  pageNum?: number;
  pageSize?: number;
  orderBy?: string;
  orderDirection?: 'ASC' | 'DESC';
}

export interface PageResult<T> {
  items: T[];
  total: number;
  pageNum: number;
  pageSize: number;
}

export interface OptionVO<V = string | number> {
  id: V;
  label: string;
  code?: string;
  extra?: Record<string, unknown>;
}

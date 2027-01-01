import request from '@/services/http';

export type CrmObjectType = 'LEAD' | 'CUSTOMER' | 'CONTACT' | 'OPPORTUNITY' | 'TICKET';

export type CustomFieldType =
  | 'TEXT'
  | 'TEXTAREA'
  | 'NUMBER'
  | 'CURRENCY'
  | 'DATE'
  | 'SELECT'
  | 'MULTI_SELECT'
  | 'BOOLEAN'
  | 'USER_REF';

export type CustomFieldFilterOperator =
  | 'EQ'
  | 'NEQ'
  | 'CONTAINS'
  | 'GT'
  | 'GTE'
  | 'LT'
  | 'LTE'
  | 'IN'
  | 'IS_EMPTY';

export type SavedViewType = 'TABLE' | 'KANBAN' | 'GROUPED';

export type SavedViewShareScope = 'PRIVATE' | 'DEPT' | 'TENANT';

export interface CustomFieldOption {
  value: string;
  label: string;
  color?: string;
}

export interface CrmCustomFieldDefVO {
  fieldId: number;
  objectType: CrmObjectType;
  fieldKey: string;
  fieldLabel: string;
  fieldType: CustomFieldType;
  groupName?: string;
  options: CustomFieldOption[];
  defaultValue?: string;
  placeholder?: string;
  requiredFlag: boolean;
  filterableFlag: boolean;
  defaultVisibleFlag: boolean;
  sortNo: number;
  status: 'ACTIVE' | 'DISABLED';
  version?: number;
  createTime?: string;
  updateTime?: string;
}

export interface CrmCustomFieldDefSavePayload {
  fieldId?: number;
  objectType: CrmObjectType;
  fieldKey: string;
  fieldLabel: string;
  fieldType: CustomFieldType;
  groupName?: string;
  options?: CustomFieldOption[];
  defaultValue?: string;
  placeholder?: string;
  requiredFlag?: boolean;
  filterableFlag?: boolean;
  defaultVisibleFlag?: boolean;
  sortNo?: number;
  status?: 'ACTIVE' | 'DISABLED';
}

export interface CustomFieldValueItem {
  fieldId?: number;
  fieldKey: string;
  fieldLabel?: string;
  fieldType?: CustomFieldType;
  textValue?: string | null;
  numberValue?: number | null;
  boolValue?: boolean | null;
  userRefId?: number | null;
  userRefName?: string | null;
  multiValues?: string[] | null;
  displayValue?: string;
}

export interface CrmRecordFieldValuesVO {
  objectType: CrmObjectType;
  recordId: number;
  items: CustomFieldValueItem[];
}

export interface CrmRecordFieldMatrixVO {
  objectType: CrmObjectType;
  records: CrmRecordFieldValuesVO[];
}

export interface CrmRecordFieldValuesSavePayload {
  recordId: number;
  values: Array<{
    fieldKey: string;
    textValue?: string | null;
    numberValue?: number | null;
    boolValue?: boolean | null;
    userRefId?: number | null;
    userRefName?: string | null;
    multiValues?: string[] | null;
  }>;
  partialUpdate?: boolean;
}

export interface ViewColumnConfig {
  columnKey: string;
  width?: number;
  visible?: boolean;
  sortNo?: number;
}

export interface ViewFilterCondition {
  fieldKey: string;
  source?: 'CUSTOM' | 'STANDARD';
  operator: CustomFieldFilterOperator;
  value?: string;
  values?: string[];
}

export interface ViewFilterDsl {
  logic: 'AND' | 'OR';
  conditions: ViewFilterCondition[];
}

export interface ViewSortConfig {
  field?: string;
  direction?: 'ASC' | 'DESC';
}

export interface CrmSavedViewVO {
  viewId: number;
  objectType: CrmObjectType;
  viewName: string;
  viewType: SavedViewType;
  groupByField?: string | null;
  visibleColumns: ViewColumnConfig[];
  filterDsl?: ViewFilterDsl | null;
  sortConfig?: ViewSortConfig | null;
  shareScope: SavedViewShareScope;
  ownerId: number;
  ownerName?: string;
  deptId?: number | null;
  isDefault: boolean;
  editable: boolean;
  sortNo: number;
  version?: number;
  createTime?: string;
  updateTime?: string;
}

export interface CrmSavedViewSavePayload {
  viewId?: number;
  objectType: CrmObjectType;
  viewName: string;
  viewType: SavedViewType;
  groupByField?: string | null;
  visibleColumns?: ViewColumnConfig[];
  filterDsl?: ViewFilterDsl | null;
  sortConfig?: ViewSortConfig | null;
  shareScope?: SavedViewShareScope;
  isDefault?: boolean;
  sortNo?: number;
}

export interface CrmWorkspaceMetadataVO {
  objectType: CrmObjectType;
  maxFieldsLimit: number;
  activeFieldCount: number;
  canManageFields: boolean;
  canManageViews: boolean;
  canShareViews: boolean;
  fields: CrmCustomFieldDefVO[];
  views: CrmSavedViewVO[];
  defaultViewId?: number | null;
}

export interface CrmCustomFieldFilterQueryPayload {
  logic?: 'AND' | 'OR';
  conditions: ViewFilterCondition[];
  candidateRecordIds?: number[];
}

export interface CrmCustomFieldFilterResultVO {
  objectType: CrmObjectType;
  filterApplied: boolean;
  matchedRecordIds: number[];
  totalMatched: number;
}

export const CRM_OBJECT_TYPE_OPTIONS: Array<{ value: CrmObjectType; label: string }> = [
  { value: 'CUSTOMER', label: '客户' },
  { value: 'LEAD', label: '线索' },
  { value: 'CONTACT', label: '联系人' },
  { value: 'OPPORTUNITY', label: '商机' },
  { value: 'TICKET', label: '工单' },
];

export const CUSTOM_FIELD_TYPE_OPTIONS: Array<{
  value: CustomFieldType;
  label: string;
  desc: string;
}> = [
  { value: 'TEXT', label: '单行文本', desc: '最多 500 字符，支持等值与包含索引筛选' },
  { value: 'TEXTAREA', label: '多行文本', desc: '长文本描述，支持前缀与关键词筛选' },
  { value: 'NUMBER', label: '数字', desc: '数值索引列，支持范围比较' },
  { value: 'CURRENCY', label: '金额', desc: '货币数值（两位小数），支持金额区间筛选' },
  { value: 'DATE', label: '日期', desc: '日期时间索引列，支持先后区间比较' },
  { value: 'SELECT', label: '单选下拉', desc: '固定枚举选项，可用于动态看板分列' },
  { value: 'MULTI_SELECT', label: '多选标签', desc: '可同时勾选多个枚举选项' },
  { value: 'BOOLEAN', label: '是 / 否开关', desc: '布尔标记，可用于看板分列与筛选' },
  { value: 'USER_REF', label: '内部员工', desc: '关联租户内部员工（如售前/实施负责人）' },
];

export const FILTER_OPERATOR_LABELS: Record<CustomFieldFilterOperator, string> = {
  EQ: '等于',
  NEQ: '不等于',
  CONTAINS: '包含',
  GT: '大于',
  GTE: '大于等于',
  LT: '小于',
  LTE: '小于等于',
  IN: '属于（多选）',
  IS_EMPTY: '为空',
};

export const SHARE_SCOPE_LABELS: Record<SavedViewShareScope, string> = {
  PRIVATE: '仅个人可见',
  DEPT: '部门共享',
  TENANT: '全员共享',
};

export function getAllowedOperatorsForFieldType(fieldType: CustomFieldType): CustomFieldFilterOperator[] {
  switch (fieldType) {
    case 'NUMBER':
    case 'CURRENCY':
      return ['EQ', 'NEQ', 'GT', 'GTE', 'LT', 'LTE', 'IN', 'IS_EMPTY'];
    case 'DATE':
      return ['EQ', 'NEQ', 'GT', 'GTE', 'LT', 'LTE', 'IS_EMPTY'];
    case 'SELECT':
      return ['EQ', 'NEQ', 'IN', 'IS_EMPTY'];
    case 'MULTI_SELECT':
      return ['EQ', 'NEQ', 'CONTAINS', 'IN', 'IS_EMPTY'];
    case 'BOOLEAN':
      return ['EQ', 'NEQ', 'IS_EMPTY'];
    case 'USER_REF':
      return ['EQ', 'NEQ', 'IN', 'IS_EMPTY'];
    case 'TEXT':
    case 'TEXTAREA':
    default:
      return ['EQ', 'NEQ', 'CONTAINS', 'IN', 'IS_EMPTY'];
  }
}

export function getCrmWorkspaceMetadata(objectType: CrmObjectType): Promise<CrmWorkspaceMetadataVO> {
  return request.get<CrmWorkspaceMetadataVO>(`/crm/metadata/${objectType}/workspace`, { silent: true });
}

export function listCrmCustomFields(
  objectType: CrmObjectType,
  includeDisabled = true,
): Promise<CrmCustomFieldDefVO[]> {
  return request.get<CrmCustomFieldDefVO[]>(`/crm/metadata/${objectType}/fields`, {
    params: { includeDisabled },
    silent: true,
  });
}

export function createCrmCustomField(
  payload: CrmCustomFieldDefSavePayload,
): Promise<CrmCustomFieldDefVO> {
  return request.post<CrmCustomFieldDefVO>('/crm/metadata/fields', payload);
}

export function updateCrmCustomField(
  fieldId: number,
  payload: CrmCustomFieldDefSavePayload,
): Promise<CrmCustomFieldDefVO> {
  return request.put<CrmCustomFieldDefVO>(`/crm/metadata/fields/${fieldId}`, payload);
}

export function updateCrmCustomFieldStatus(
  fieldId: number,
  status: 'ACTIVE' | 'DISABLED',
): Promise<CrmCustomFieldDefVO> {
  return request.put<CrmCustomFieldDefVO>(`/crm/metadata/fields/${fieldId}/status`, { status });
}

export function deleteCrmCustomField(fieldId: number): Promise<void> {
  return request.delete<void>(`/crm/metadata/fields/${fieldId}`);
}

export function getCrmRecordCustomFieldValues(
  objectType: CrmObjectType,
  recordId: number,
): Promise<CrmRecordFieldValuesVO> {
  return request.get<CrmRecordFieldValuesVO>(`/crm/metadata/${objectType}/values/${recordId}`, {
    silent: true,
  });
}

export function batchGetCrmRecordCustomFieldValues(
  objectType: CrmObjectType,
  recordIds: number[],
): Promise<CrmRecordFieldMatrixVO> {
  return request.post<CrmRecordFieldMatrixVO>(
    `/crm/metadata/${objectType}/values/batch`,
    { recordIds },
    { silent: true },
  );
}

export function saveCrmRecordCustomFieldValues(
  objectType: CrmObjectType,
  payload: CrmRecordFieldValuesSavePayload,
): Promise<CrmRecordFieldValuesVO> {
  return request.post<CrmRecordFieldValuesVO>(`/crm/metadata/${objectType}/values`, payload);
}

export function filterCrmRecordsByCustomFields(
  objectType: CrmObjectType,
  payload: CrmCustomFieldFilterQueryPayload,
): Promise<CrmCustomFieldFilterResultVO> {
  return request.post<CrmCustomFieldFilterResultVO>(
    `/crm/metadata/${objectType}/filter-records`,
    payload,
    { silent: true },
  );
}

export function listCrmSavedViews(objectType: CrmObjectType): Promise<CrmSavedViewVO[]> {
  return request.get<CrmSavedViewVO[]>(`/crm/metadata/${objectType}/views`, { silent: true });
}

export function createCrmSavedView(payload: CrmSavedViewSavePayload): Promise<CrmSavedViewVO> {
  return request.post<CrmSavedViewVO>('/crm/metadata/views', payload);
}

export function updateCrmSavedView(
  viewId: number,
  payload: CrmSavedViewSavePayload,
): Promise<CrmSavedViewVO> {
  return request.put<CrmSavedViewVO>(`/crm/metadata/views/${viewId}`, payload);
}

export function setDefaultCrmSavedView(viewId: number): Promise<CrmSavedViewVO> {
  return request.post<CrmSavedViewVO>(`/crm/metadata/views/${viewId}/default`, {});
}

export function deleteCrmSavedView(viewId: number): Promise<void> {
  return request.delete<void>(`/crm/metadata/views/${viewId}`);
}

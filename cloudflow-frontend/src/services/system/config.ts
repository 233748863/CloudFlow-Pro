import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface SysDictTypeVO {
  dictId: number;
  dictName: string;
  dictType: string;
  status: string;
  version?: number;
  remark?: string;
  createBy?: string;
  createTime?: string;
}

export interface SysDictDataVO {
  dictCode: number;
  dictSort?: number;
  dictLabel: string;
  dictValue: string;
  dictType: string;
  cssClass?: string;
  listClass?: string;
  isDefault?: string;
  status: string;
  riskLevel?: string;
  version?: number;
  remark?: string;
  createBy?: string;
  createTime?: string;
}

export interface SysDictVersionVO {
  versionId: number;
  dictType: string;
  versionNo: number;
  changeReason?: string;
  createBy?: string;
  createTime?: string;
}

export interface SysConfigVO {
  configId: number;
  configName: string;
  configKey: string;
  configValue: string;
  configType: string;
  configScope?: string;
  createBy?: string;
  createTime?: string;
  remark?: string;
}

export interface BusinessRuleVO {
  id: number;
  tenantId?: number;
  ruleCode: string;
  ruleName: string;
  module: string;
  thresholdValue?: number;
  effect: string;
  enabled: number;
  priority?: number;
  remark?: string;
  conditionExpression?: string;
  createBy?: string;
  createTime?: string;
}

export interface BusinessRuleVersionVO {
  id: number;
  ruleId: number;
  ruleCode?: string;
  versionNo: number;
  status: string;
  thresholdValue?: number;
  effect?: string;
  enabled?: number;
  priority?: number;
  remark?: string;
  conditionExpression?: string;
  snapshotJson?: string;
  publisherName?: string;
  publishedTime?: string;
  createBy?: string;
  createTime?: string;
}

export interface BusinessRuleHitRecordVO {
  id: number;
  ruleCode: string;
  businessType?: string;
  businessId?: number;
  thresholdValue?: number;
  actualValue?: number;
  effect?: string;
  hitResult?: string;
  createdTime?: string;
}

export interface RuleEvaluateResultVO {
  matched: boolean;
  blocked: boolean;
  warning: boolean;
  module?: string;
  ruleCode?: string;
  ruleName?: string;
  thresholdValue?: number;
  actualValue?: number;
  effect?: string;
  message?: string;
}

export function getDictTypePage(params: PageQueryParams & { dictName?: string; dictType?: string; status?: string }): Promise<PageResult<SysDictTypeVO>> {
  return request.get<PageResult<SysDictTypeVO>>('/auth/system/dict/type/list', { params });
}

export function saveDictType(payload: Partial<SysDictTypeVO>, isEdit: boolean): Promise<boolean> {
  return isEdit
    ? request.put<boolean>('/auth/system/dict/type', payload)
    : request.post<boolean>('/auth/system/dict/type', payload);
}

export function deleteDictTypes(dictIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/dict/type/${dictIds.join(',')}`);
}

export function getDictTypeVersions(dictType: string): Promise<SysDictVersionVO[]> {
  return request.get<SysDictVersionVO[]>(`/auth/system/dict/type/${encodeURIComponent(dictType)}/versions`);
}

export function rollbackDictVersion(versionId: number): Promise<void> {
  return request.post<void>(`/auth/system/dict/type/versions/${versionId}/rollback`);
}

export function getDictDataList(dictType?: string): Promise<SysDictDataVO[]> {
  return request.get<SysDictDataVO[]>('/auth/system/dict/data/list', { params: dictType ? { dictType } : undefined });
}

export type SysDictData = SysDictDataVO;

export const dictDataApi = {
  getByType: (dictType: string): Promise<SysDictDataVO[]> =>
    request.get<SysDictDataVO[]>(`/auth/system/dict/data/type/${dictType}`),
  list: (dictType?: string): Promise<SysDictDataVO[]> =>
    getDictDataList(dictType),
};

export function getClientConfigByKey(configKey: string): Promise<string> {
  return request.get<string>(`/auth/system/config/client/${encodeURIComponent(configKey)}`);
}

export function saveDictData(payload: Partial<SysDictDataVO>, isEdit: boolean): Promise<unknown> {
  return isEdit
    ? request.put<unknown>('/auth/system/dict/data', payload)
    : request.post<unknown>('/auth/system/dict/data', payload);
}

export function deleteDictData(dictCodes: number[]): Promise<unknown> {
  return request.delete<unknown>(`/auth/system/dict/data/${dictCodes.join(',')}`);
}

export function getConfigPage(params: PageQueryParams & { configName?: string; configKey?: string; configType?: string }): Promise<PageResult<SysConfigVO>> {
  return request.get<PageResult<SysConfigVO>>('/auth/system/config/list', { params });
}

export function saveConfig(payload: Partial<SysConfigVO>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/config', payload)
    : request.post<void>('/auth/system/config', payload);
}

export function deleteConfigs(configIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/config/${configIds.join(',')}`);
}

export function getBusinessRulePage(params: PageQueryParams & { module?: string; ruleCode?: string; enabled?: number }): Promise<PageResult<BusinessRuleVO>> {
  return request.get<PageResult<BusinessRuleVO>>('/auth/system/rules/list', { params });
}

export function createBusinessRule(payload: Partial<BusinessRuleVO>): Promise<void> {
  return request.post<void>('/auth/system/rules', payload);
}

export function createBusinessRuleDraft(payload: Partial<BusinessRuleVO>): Promise<BusinessRuleVersionVO> {
  return request.post<BusinessRuleVersionVO>('/auth/system/rules/draft', payload);
}

export function publishBusinessRuleVersion(versionId: number): Promise<void> {
  return request.post<void>(`/auth/system/rules/versions/${versionId}/publish`);
}

export function setBusinessRuleEnabled(id: number, enabled: number): Promise<void> {
  return request.put<void>(`/auth/system/rules/${id}/enabled`, undefined, { params: { enabled } });
}

export function getBusinessRuleVersions(params: PageQueryParams & { ruleId?: number; ruleCode?: string; status?: string }): Promise<PageResult<BusinessRuleVersionVO>> {
  return request.get<PageResult<BusinessRuleVersionVO>>('/auth/system/rules/versions', { params });
}

export function rollbackBusinessRuleVersion(ruleId: number, versionId: number): Promise<void> {
  return request.post<void>(`/auth/system/rules/${ruleId}/rollback/${versionId}`);
}

export function getBusinessRuleHitRecords(
  params: PageQueryParams & { ruleCode?: string; businessType?: string; hitResult?: string; deduplicate?: boolean },
): Promise<PageResult<BusinessRuleHitRecordVO>> {
  return request.get<PageResult<BusinessRuleHitRecordVO>>('/auth/system/rules/hit-records', { params });
}

export function evaluateBusinessRule(payload: {
  module: string;
  ruleCode: string;
  actualValue?: number;
  context?: Record<string, unknown>;
  recordHit?: boolean;
}): Promise<RuleEvaluateResultVO> {
  return request.post<RuleEvaluateResultVO>('/auth/system/rules/evaluate', payload);
}

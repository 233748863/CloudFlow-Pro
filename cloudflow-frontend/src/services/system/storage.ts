import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface SysFileVO {
  fileId: number;
  fileName: string;
  filePath?: string;
  url?: string;
  storageType?: string;
  configId?: number;
  bucket?: string;
  accessType?: string;
  bizType?: string;
  fileSize?: number;
  fileType?: string;
  createBy?: string;
  createTime?: string;
}

export interface TenantStorageSummaryVO {
  storageUsed: number;
  storageLimit: number;
  fileCount?: number;
  usagePercent?: number;
}

export interface SysFileWorkspaceVO {
  page: PageResult<SysFileVO>;
  storageSummary?: TenantStorageSummaryVO;
}

export interface SysFileConfigVO {
  configId: number;
  configCode: string;
  configName: string;
  storageType: string;
  masterFlag?: number;
  endpoint?: string;
  region?: string;
  bucket?: string;
  basePath?: string;
  domain?: string;
  maxFileSize?: number;
  allowedExtensions?: string;
  accessPolicy?: string;
  status: string;
  remark?: string;
  version?: number;
}

export interface SysPrintTemplateVO {
  templateId: number;
  templateCode: string;
  templateName: string;
  bizType: string;
  templateFormat: string;
  outputFormat: string;
  templateContent?: string;
  templateFileUrl?: string;
  status: string;
  version?: number;
  remark?: string;
  createTime?: string;
}

export interface SysPrintRecordVO {
  recordId: number;
  templateId?: number;
  templateName?: string;
  bizType?: string;
  bizId?: string;
  outputFormat?: string;
  status?: string;
  operatorName?: string;
  createTime?: string;
}

export function getFileWorkspace(params: PageQueryParams & { fileName?: string; fileType?: string }): Promise<SysFileWorkspaceVO> {
  return request.get<SysFileWorkspaceVO>('/auth/system/files/workspace', { params });
}

export function uploadSystemFile(file: File): Promise<SysFileVO> {
  const formData = new FormData();
  formData.append('file', file);
  return request.post<SysFileVO>('/auth/system/files/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
}

export function deleteSystemFiles(fileIds: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/files/${fileIds.join(',')}`);
}

export interface FilePreviewTicketVO {
  previewToken?: string;
  signature?: string;
  previewUrl?: string;
  contentType?: string;
  fileName?: string;
  previewMode?: string;
}

export function issueFilePreviewTicket(fileId: number): Promise<FilePreviewTicketVO> {
  return request.post<FilePreviewTicketVO>('/auth/system/file/preview-ticket', { fileId });
}

export interface FileDownloadTicketVO {
  downloadUrl?: string;
  token?: string;
  url?: string;
  fileName?: string;
}

export function issueFileDownloadTicket(fileId: number): Promise<FileDownloadTicketVO> {
  return request.get<FileDownloadTicketVO>(`/auth/system/file/${fileId}/url`);
}

export function refreshStorageSummary(): Promise<TenantStorageSummaryVO> {
  return request.post<TenantStorageSummaryVO>('/auth/system/files/storage/refresh');
}

export function getFileConfigPage(params: PageQueryParams): Promise<PageResult<SysFileConfigVO>> {
  return request.get<PageResult<SysFileConfigVO>>('/auth/system/files/configs', { params });
}

export function saveFileConfig(payload: Record<string, unknown>, isEdit: boolean): Promise<SysFileConfigVO> {
  return isEdit
    ? request.put<SysFileConfigVO>('/auth/system/files/configs', payload)
    : request.post<SysFileConfigVO>('/auth/system/files/configs', payload);
}

export function testFileConfig(configId: number): Promise<void> {
  return request.post<void>(`/auth/system/files/configs/${configId}/test`);
}

export function deleteFileConfig(configId: number): Promise<void> {
  return request.delete<void>(`/auth/system/files/configs/${configId}`);
}

export function getPrintTemplatePage(params: PageQueryParams & { templateName?: string; bizType?: string; status?: string }): Promise<PageResult<SysPrintTemplateVO>> {
  return request.get<PageResult<SysPrintTemplateVO>>('/auth/system/print/templates', { params });
}

export function savePrintTemplate(template: Record<string, unknown>, isEdit: boolean, file?: File): Promise<SysPrintTemplateVO> {
  const formData = new FormData();
  formData.append('template', new Blob([JSON.stringify(template)], { type: 'application/json' }));
  if (file) {
    formData.append('file', file);
  }
  return isEdit
    ? request.put<SysPrintTemplateVO>('/auth/system/print/templates', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
    : request.post<SysPrintTemplateVO>('/auth/system/print/templates', formData, { headers: { 'Content-Type': 'multipart/form-data' } });
}

export function deletePrintTemplate(id: number, version: number): Promise<void> {
  return request.delete<void>(`/auth/system/print/templates/${id}`, { params: { version } });
}

export function getPrintRecordPage(params: PageQueryParams & { bizType?: string }): Promise<PageResult<SysPrintRecordVO>> {
  return request.get<PageResult<SysPrintRecordVO>>('/auth/system/print/records', { params });
}

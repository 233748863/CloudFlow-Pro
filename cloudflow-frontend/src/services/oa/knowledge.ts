import request from '@/services/api/request';
import { normalizePage } from './common';

export interface KnowledgeDocVO {
  documentId: number;
  title: string;
  category?: string;
  summary?: string;
  content?: string;
  attachmentUrl?: string;
  scopeType?: string;
  scopeValue?: string;
  status?: string;
  externalVisibleFlag?: number;
  externalVersionId?: number;
  submitterId?: number;
  submitterName?: string;
  deptName?: string;
  submitTime?: string;
  publishTime?: string;
  isRead?: boolean;
  readCount?: number;
  version?: number;
}

export interface KnowledgeVersionVO {
  versionId?: number;
  versionNo: number;
  title?: string;
  summary?: string;
  content?: string;
  changeNote?: string;
  createBy?: string;
  createTime?: string;
}

export interface KnowledgeTemplateVO {
  id: number;
  templateCode?: string;
  templateName: string;
  category?: string;
  summary?: string;
  content?: string;
  status?: string;
  usageCount?: number;
  version?: number;
}

export interface KnowledgeReadStatsVO {
  expectedCount?: number;
  readCount?: number;
  unreadCount?: number;
  readUsers?: Array<{ userId: number; userName?: string; nickName?: string; deptName?: string; readTime?: string }>;
  unreadUsers?: Array<{ userId: number; userName?: string; nickName?: string; deptName?: string }>;
}

export const oaKnowledgeApi = {
  getMyList: (params?: { keyword?: string; category?: string; unreadOnly?: boolean }) =>
    request.get<KnowledgeDocVO[]>('/oa/knowledge/my-list', { params }),
  getMySubmissions: async (params?: Record<string, unknown>) =>
    normalizePage<KnowledgeDocVO>(await request.get('/oa/knowledge/my-submissions', { params })),
  getManageList: async (params?: Record<string, unknown>) =>
    normalizePage<KnowledgeDocVO>(await request.get('/oa/knowledge/manage-list', { params })),
  getDetail: (id: number) => request.get<KnowledgeDocVO>(`/oa/knowledge/${id}`),
  create: (data: Partial<KnowledgeDocVO>) => request.post('/oa/knowledge', data),
  update: (data: Partial<KnowledgeDocVO>) => request.put('/oa/knowledge', data),
  remove: (id: number) => request.delete(`/oa/knowledge/${id}`),
  submit: (id: number) => request.post(`/oa/knowledge/submit/${id}`),
  recall: (id: number) => request.post(`/oa/knowledge/recall/${id}`),
  markRead: (id: number) => request.post<boolean>(`/oa/knowledge/read/${id}`),
  getReadStats: (id: number) => request.get<KnowledgeReadStatsVO>(`/oa/knowledge/read-stats/${id}`),

  listVersions: (id: number) => request.get<KnowledgeVersionVO[]>(`/oa/knowledge/${id}/versions`),
  rollbackVersion: (id: number, versionNo: number) =>
    request.post(`/oa/knowledge/${id}/versions/${versionNo}/rollback`),
  externalPreview: (id: number, versionId?: number) =>
    request.get<Record<string, unknown>>(`/oa/knowledge/${id}/external-preview`, { params: { versionId } }),
  externalPublish: (id: number, data: Record<string, unknown>) =>
    request.post(`/oa/knowledge/${id}/external-publish`, data),
  externalWithdraw: (id: number, data: Record<string, unknown>) =>
    request.post(`/oa/knowledge/${id}/external-withdraw`, data),

  listTemplates: async (params?: Record<string, unknown>) =>
    normalizePage<KnowledgeTemplateVO>(await request.get('/oa/knowledge/template/page', { params })),
  listActiveTemplates: (category?: string) =>
    request.get<KnowledgeTemplateVO[]>('/oa/knowledge/template/active', { params: { category } }),
  createTemplate: (data: Partial<KnowledgeTemplateVO>) => request.post('/oa/knowledge/template', data),
  updateTemplate: (data: Partial<KnowledgeTemplateVO>) => request.put('/oa/knowledge/template', data),
  deleteTemplate: (id: number) => request.delete(`/oa/knowledge/template/${id}`),
  useTemplate: (id: number) => request.post<string>(`/oa/knowledge/template/${id}/use`),
};

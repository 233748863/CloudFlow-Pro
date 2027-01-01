import request from '@/services/http';

export type KbRoleLevel = 'NO_ACCESS' | 'VIEWER' | 'COMMENTER' | 'EDITOR' | 'ADMIN';
export type KbVisibilityMode = 'PRIVATE' | 'TENANT_READ' | 'TENANT_EDIT';
export type KbSubjectType = 'USER' | 'DEPT' | 'ROLE';
export type KbPermissionMode = 'INHERIT' | 'CUSTOM';
export type KbMandatoryScopeType = 'ALL' | 'DEPT' | 'USER';

export interface KbSpaceVO {
  spaceId: number;
  spaceKey: string;
  spaceName: string;
  icon?: string;
  description?: string;
  visibilityMode: KbVisibilityMode;
  ownerId: number;
  ownerName?: string;
  sortNo?: number;
  status?: string;
  effectiveRole: KbRoleLevel;
  pageCount: number;
  pendingMandatoryCount: number;
  version: number;
  createTime?: string;
  updateTime?: string;
}

export interface KbPermissionEntryVO {
  id?: number;
  subjectType: KbSubjectType;
  subjectId: number;
  subjectName?: string;
  roleLevel: KbRoleLevel;
  updateTime?: string;
}

export interface KbPageTreeNodeVO {
  pageId: number;
  spaceId: number;
  parentPageId: number;
  treePath?: string;
  title: string;
  status: string;
  permissionMode: KbPermissionMode;
  mandatoryReadFlag?: number;
  crmSnippetFlag?: number;
  sortNo?: number;
  currentVersionNo?: number;
  effectiveRole: KbRoleLevel;
  ackStatus?: string | null;
  updateTime?: string;
  children: KbPageTreeNodeVO[];
}

export interface KbSpaceWorkspaceVO {
  space: KbSpaceVO;
  effectiveRole: KbRoleLevel;
  pendingMandatoryCount: number;
  totalPageCount: number;
  tree: KbPageTreeNodeVO[];
}

export interface KbPageLinkVO {
  pageId: number;
  spaceId: number;
  spaceName?: string;
  title: string;
  linkLabel?: string;
  status?: string;
  updateTime?: string;
}

export interface KbPageCommentVO {
  commentId: number;
  pageId: number;
  parentCommentId: number;
  blockId?: string;
  quoteText?: string;
  content: string;
  mentionUserIds: number[];
  resolvedFlag: number;
  resolvedBy?: number;
  resolvedTime?: string;
  authorId: number;
  authorName?: string;
  createTime?: string;
  replies: KbPageCommentVO[];
}

export interface KbEditLockVO {
  pageId: number;
  locked: boolean;
  ownedByCurrentUser: boolean;
  editorUserId?: number;
  editorUserName?: string;
  expireAt?: string;
  ttlSeconds?: number;
  degraded?: boolean;
}

export interface KbReadReceiptVO {
  id?: number;
  pageId: number;
  pageVersionNo: number;
  userId: number;
  userName?: string;
  deptId?: number;
  deptName?: string;
  requiredFlag?: number;
  ackStatus: string;
  ackTime?: string;
  lastRemindTime?: string;
}

export interface KbMandatoryStatsVO {
  pageId: number;
  pageVersionNo: number;
  mandatoryReadFlag?: number;
  mandatoryScopeType?: string;
  mandatoryScopeIds: number[];
  readDeadline?: string;
  totalCount: number;
  ackCount: number;
  pendingCount: number;
  ackRatePercent: number;
  acknowledgedList: KbReadReceiptVO[];
  pendingList: KbReadReceiptVO[];
}

export interface KbPageDetailVO {
  pageId: number;
  spaceId: number;
  spaceName?: string;
  parentPageId: number;
  treePath?: string;
  legacyDocId?: number | null;
  title: string;
  summary?: string;
  contentJson?: string;
  contentHtml?: string;
  contentPlain?: string;
  permissionMode: KbPermissionMode;
  effectiveRole: KbRoleLevel;
  mandatoryReadFlag?: number;
  mandatoryScopeType?: KbMandatoryScopeType;
  mandatoryScopeIds: number[];
  readDeadline?: string;
  crmSnippetFlag?: number;
  externalVisibleFlag?: number;
  status: string;
  sortNo?: number;
  currentVersionNo: number;
  authorId: number;
  authorName?: string;
  publishTime?: string;
  version: number;
  createTime?: string;
  updateTime?: string;
  editLock?: KbEditLockVO;
  myReceipt?: KbReadReceiptVO | null;
  outboundLinks: KbPageLinkVO[];
  backlinks: KbPageLinkVO[];
  comments: KbPageCommentVO[];
  unresolvedCommentCount: number;
}

export interface KbPageSearchItemVO {
  pageId: number;
  spaceId: number;
  spaceName?: string;
  title: string;
  summary?: string;
  snippet?: string;
  status?: string;
  currentVersionNo?: number;
  effectiveRole: KbRoleLevel;
  updateTime?: string;
}

export interface KbMandatoryTodoVO {
  pageId: number;
  spaceId: number;
  spaceName?: string;
  title: string;
  pageVersionNo: number;
  readDeadline?: string;
  ackStatus: string;
  ackTime?: string;
  publishTime?: string;
}

export interface KbRemindResultVO {
  pageId: number;
  remindedCount: number;
  remindedUserIds: number[];
  remindTime?: string;
}

export interface KbPagePermissionDetailVO {
  pageId: number;
  permissionMode: KbPermissionMode;
  effectiveRole: KbRoleLevel;
  entries: KbPermissionEntryVO[];
}

export interface KbSpaceSaveDTO {
  spaceId?: number;
  spaceKey: string;
  spaceName: string;
  icon?: string;
  description?: string;
  visibilityMode: KbVisibilityMode;
  sortNo?: number;
  status?: string;
  version?: number;
}

export interface KbPermissionEntryDTO {
  subjectType: KbSubjectType;
  subjectId: number;
  subjectName?: string;
  roleLevel: KbRoleLevel;
}

export interface KbPageLinkTargetDTO {
  targetPageId: number;
  linkLabel?: string;
}

export interface KbPageCreateDTO {
  spaceId: number;
  parentPageId?: number;
  title: string;
  summary?: string;
  contentJson?: string;
  contentHtml?: string;
  contentPlain?: string;
  permissionMode?: KbPermissionMode;
  crmSnippetFlag?: number;
  externalVisibleFlag?: number;
  sortNo?: number;
  linkTargets?: KbPageLinkTargetDTO[];
}

export interface KbPageUpdateDTO {
  title: string;
  summary?: string;
  contentJson?: string;
  contentHtml?: string;
  contentPlain?: string;
  crmSnippetFlag?: number;
  externalVisibleFlag?: number;
  mandatoryReadFlag?: number;
  mandatoryScopeType?: KbMandatoryScopeType;
  mandatoryScopeIds?: number[];
  readDeadline?: string;
  version?: number;
  publish?: boolean;
  linkTargets?: KbPageLinkTargetDTO[];
}

export interface KbPageMoveDTO {
  targetSpaceId?: number;
  targetParentPageId: number;
  sortNo?: number;
  version?: number;
}

export interface KbPagePublishDTO {
  mandatoryReadFlag?: number;
  mandatoryScopeType?: KbMandatoryScopeType;
  mandatoryScopeIds?: number[];
  readDeadline?: string;
  crmSnippetFlag?: number;
  externalVisibleFlag?: number;
  version?: number;
}

export interface KbPagePermissionConfigDTO {
  permissionMode: KbPermissionMode;
  permissions: KbPermissionEntryDTO[];
}

export interface KbPageCommentCreateDTO {
  parentCommentId?: number;
  blockId?: string;
  quoteText?: string;
  content: string;
  mentionUserIds?: number[];
}

export interface KbMandatoryRemindDTO {
  userIds?: number[];
  remark?: string;
}

const ROLE_RANK: Record<KbRoleLevel, number> = {
  NO_ACCESS: 0,
  VIEWER: 1,
  COMMENTER: 2,
  EDITOR: 3,
  ADMIN: 4,
};

export function hasKbRoleAtLeast(role: KbRoleLevel | undefined, required: KbRoleLevel): boolean {
  if (!role) return false;
  return (ROLE_RANK[role] ?? 0) >= ROLE_RANK[required];
}

export const oaKbSpaceApi = {
  // 知识空间管理
  listSpaces: () => request.get<KbSpaceVO[]>('/oa/kb/spaces'),
  createSpace: (data: KbSpaceSaveDTO) => request.post<KbSpaceVO>('/oa/kb/spaces', data),
  updateSpace: (spaceId: number, data: KbSpaceSaveDTO) =>
    request.put<KbSpaceVO>(`/oa/kb/spaces/${spaceId}`, data),
  deleteSpace: (spaceId: number) => request.delete<void>(`/oa/kb/spaces/${spaceId}`),
  getWorkspace: (spaceId: number) =>
    request.get<KbSpaceWorkspaceVO>(`/oa/kb/spaces/${spaceId}/workspace`),
  listSpaceMembers: (spaceId: number) =>
    request.get<KbPermissionEntryVO[]>(`/oa/kb/spaces/${spaceId}/members`),
  saveSpaceMembers: (spaceId: number, members: KbPermissionEntryDTO[]) =>
    request.put<KbPermissionEntryVO[]>(`/oa/kb/spaces/${spaceId}/members`, { members }),

  // 知识页面与文档树
  searchPages: (params: { spaceId?: number; keyword?: string; limit?: number }) =>
    request.get<KbPageSearchItemVO[]>('/oa/kb/pages/search', { params }),
  getByLegacyDocId: (legacyDocId: number) =>
    request.get<KbPageDetailVO>(`/oa/kb/pages/legacy/${legacyDocId}`),
  listMyMandatoryTodos: (spaceId?: number) =>
    request.get<KbMandatoryTodoVO[]>('/oa/kb/pages/mandatory/my-todos', {
      params: spaceId ? { spaceId } : undefined,
    }),
  createPage: (data: KbPageCreateDTO) => request.post<KbPageDetailVO>('/oa/kb/pages', data),
  getPageDetail: (pageId: number) => request.get<KbPageDetailVO>(`/oa/kb/pages/${pageId}/detail`),
  updatePage: (pageId: number, data: KbPageUpdateDTO) =>
    request.put<KbPageDetailVO>(`/oa/kb/pages/${pageId}`, data),
  publishPage: (pageId: number, data?: KbPagePublishDTO) =>
    request.post<KbPageDetailVO>(`/oa/kb/pages/${pageId}/publish`, data ?? {}),
  movePage: (pageId: number, data: KbPageMoveDTO) =>
    request.post<KbPageDetailVO>(`/oa/kb/pages/${pageId}/move`, data),
  deletePage: (pageId: number) => request.delete<void>(`/oa/kb/pages/${pageId}`),

  // 页面级权限覆写
  getPagePermissions: (pageId: number) =>
    request.get<KbPagePermissionDetailVO>(`/oa/kb/pages/${pageId}/permissions`),
  savePagePermissions: (pageId: number, data: KbPagePermissionConfigDTO) =>
    request.put<KbPagePermissionDetailVO>(`/oa/kb/pages/${pageId}/permissions`, data),

  // Redis 编辑软锁
  acquireEditLock: (pageId: number) =>
    request.post<KbEditLockVO>(`/oa/kb/pages/${pageId}/lock/acquire`, undefined, { silent: true }),
  releaseEditLock: (pageId: number) =>
    request.post<void>(`/oa/kb/pages/${pageId}/lock/release`, undefined, { silent: true }),

  // 划词批注
  listComments: (pageId: number) =>
    request.get<KbPageCommentVO[]>(`/oa/kb/pages/${pageId}/comments`),
  createComment: (pageId: number, data: KbPageCommentCreateDTO) =>
    request.post<KbPageCommentVO>(`/oa/kb/pages/${pageId}/comments`, data),
  resolveComment: (pageId: number, commentId: number) =>
    request.post<KbPageCommentVO>(`/oa/kb/pages/${pageId}/comments/${commentId}/resolve`),
  reopenComment: (pageId: number, commentId: number) =>
    request.post<KbPageCommentVO>(`/oa/kb/pages/${pageId}/comments/${commentId}/reopen`),
  deleteComment: (pageId: number, commentId: number) =>
    request.delete<void>(`/oa/kb/pages/${pageId}/comments/${commentId}`),

  // 强制必读签收与催办
  acknowledgeMandatoryRead: (pageId: number) =>
    request.post<KbReadReceiptVO>(`/oa/kb/pages/${pageId}/mandatory/ack`),
  getMandatoryStats: (pageId: number) =>
    request.get<KbMandatoryStatsVO>(`/oa/kb/pages/${pageId}/mandatory/stats`),
  remindMandatoryUnread: (pageId: number, data?: KbMandatoryRemindDTO) =>
    request.post<KbRemindResultVO>(`/oa/kb/pages/${pageId}/mandatory/remind`, data ?? {}),
};

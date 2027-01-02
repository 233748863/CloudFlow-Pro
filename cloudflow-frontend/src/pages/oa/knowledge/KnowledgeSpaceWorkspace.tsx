import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowRight,
  IconArrowsMove,
  IconBell,
  IconBook,
  IconCheck,
  IconCheckupList,
  IconChevronDown,
  IconChevronRight,
  IconCircleCheck,
  IconCornerDownRight,
  IconEdit,
  IconFileText,
  IconFolder,
  IconFolderOpen,
  IconLink,
  IconLock,
  IconMessageCircle,
  IconPlus,
  IconRefresh,
  IconRotateClockwise,
  IconSearch,
  IconSend,
  IconSettings,
  IconShieldLock,
  IconSparkles,
  IconTrash,
  IconUsers,
  IconX,
} from '@tabler/icons-react';
import { UnifiedOrgPicker, type OrgOptionItem } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { ContextMenu, type ContextMenuItemDef } from '@/components/ui/context-menu';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Empty, EmptyAction, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { Input } from '@/components/ui/input';
import { Progress } from '@/components/ui/progress';
import { ResizableSplit } from '@/components/ui/resizable';
import { ScrollArea } from '@/components/ui/scroll-area';
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Switch } from '@/components/ui/switch';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  hasKbRoleAtLeast,
  oaKbSpaceApi,
  type KbMandatoryScopeType,
  type KbPageCommentVO,
  type KbPageLinkTargetDTO,
  type KbPageTreeNodeVO,
  type KbPermissionEntryDTO,
  type KbPermissionMode,
  type KbRoleLevel,
  type KbSpaceVO,
  type KbSubjectType,
  type KbVisibilityMode,
} from '@/services/oa/kbSpace';
import { TiptapBlockEditor, type TiptapBlockChangePayload } from './TiptapBlockEditor';

type InspectorTab = 'backlinks' | 'comments' | 'permissions' | 'mandatory';

export interface KnowledgeSpaceWorkspaceProps {
  initialSpaceId?: number;
  initialPageId?: number;
  legacyDocId?: number;
}

const VISIBILITY_LABELS: Record<KbVisibilityMode, string> = {
  PRIVATE: '私有空间（仅授权成员可见）',
  TENANT_READ: '租户全员只读（授权成员可协作）',
  TENANT_EDIT: '租户全员可协作编辑',
};

const ROLE_LABELS: Record<KbRoleLevel, string> = {
  NO_ACCESS: '拒绝访问',
  VIEWER: '只读',
  COMMENTER: '可批注',
  EDITOR: '可编辑',
  ADMIN: '管理员',
};

const ROLE_TONES: Record<KbRoleLevel, BadgeTone> = {
  NO_ACCESS: 'danger',
  VIEWER: 'neutral',
  COMMENTER: 'info',
  EDITOR: 'success',
  ADMIN: 'purple',
};

const SUBJECT_TYPE_LABELS: Record<KbSubjectType, string> = {
  USER: '用户',
  DEPT: '部门',
  ROLE: '角色',
};

function flattenTreeNodes(
  nodes: KbPageTreeNodeVO[],
  depth = 0,
): Array<{ node: KbPageTreeNodeVO; depth: number }> {
  const result: Array<{ node: KbPageTreeNodeVO; depth: number }> = [];
  for (const node of nodes) {
    result.push({ node, depth });
    if (node.children && node.children.length > 0) {
      result.push(...flattenTreeNodes(node.children, depth + 1));
    }
  }
  return result;
}

function collectFirstPageId(nodes: KbPageTreeNodeVO[]): number | null {
  if (!nodes || nodes.length === 0) return null;
  return nodes[0].pageId;
}

function collectAllNodeIds(nodes: KbPageTreeNodeVO[]): number[] {
  const ids: number[] = [];
  for (const node of nodes) {
    ids.push(node.pageId);
    if (node.children && node.children.length > 0) {
      ids.push(...collectAllNodeIds(node.children));
    }
  }
  return ids;
}

function formatDeadlineInput(raw?: string): string {
  if (!raw) return '';
  return raw.replace(' ', 'T').slice(0, 16);
}

function toBackendDateTime(input: string): string | undefined {
  const trimmed = input.trim();
  if (!trimmed) return undefined;
  if (trimmed.includes('T')) {
    return `${trimmed.replace('T', ' ')}:00`.slice(0, 19);
  }
  return trimmed.length === 16 ? `${trimmed}:00` : trimmed;
}

export function KnowledgeSpaceWorkspace({
  initialSpaceId,
  initialPageId,
  legacyDocId,
}: KnowledgeSpaceWorkspaceProps) {
  const queryClient = useQueryClient();

  // 当前选中空间与页面
  const [selectedSpaceId, setSelectedSpaceId] = React.useState<number | null>(initialSpaceId ?? null);
  const [selectedPageId, setSelectedPageId] = React.useState<number | null>(initialPageId ?? null);
  const [expandedIds, setExpandedIds] = React.useState<Set<number>>(new Set());

  // 搜索
  const [searchKeyword, setSearchKeyword] = React.useState('');
  const [searchFocused, setSearchFocused] = React.useState(false);

  // 编辑态与表单草稿
  const [editMode, setEditMode] = React.useState(false);
  const [dirty, setDirty] = React.useState(false);
  const [draftTitle, setDraftTitle] = React.useState('');
  const [draftSummary, setDraftSummary] = React.useState('');
  const [draftJson, setDraftJson] = React.useState('');
  const [draftHtml, setDraftHtml] = React.useState('');
  const [draftPlain, setDraftPlain] = React.useState('');
  const [draftLinks, setDraftLinks] = React.useState<KbPageLinkTargetDTO[]>([]);
  const [draftCrmSnippet, setDraftCrmSnippet] = React.useState(false);
  const [draftExternalVisible, setDraftExternalVisible] = React.useState(false);
  const [lockNoticeText, setLockNoticeText] = React.useState<string | null>(null);

  // 右侧抽屉（反向链接 / 划词批注 / 页面权限 / 必读签收）
  const [inspectorOpen, setInspectorOpen] = React.useState(true);
  const [inspectorTab, setInspectorTab] = React.useState<InspectorTab>('backlinks');

  // 批注草稿状态
  const [commentFilterResolved, setCommentFilterResolved] = React.useState<'open' | 'all'>('open');
  const [commentQuote, setCommentQuote] = React.useState('');
  const [commentBody, setCommentBody] = React.useState('');
  const [commentMentions, setCommentMentions] = React.useState<number[]>([]);
  const [replyingCommentId, setReplyingCommentId] = React.useState<number | null>(null);
  const [replyDraft, setReplyDraft] = React.useState('');

  // 页面权限编辑状态
  const [permModeDraft, setPermModeDraft] = React.useState<KbPermissionMode>('INHERIT');
  const [permEntriesDraft, setPermEntriesDraft] = React.useState<KbPermissionEntryDTO[]>([]);
  const [newPermSubjectType, setNewPermSubjectType] = React.useState<KbSubjectType>('USER');
  const [newPermSubjectIds, setNewPermSubjectIds] = React.useState<number[]>([]);
  const [newPermSubjectItems, setNewPermSubjectItems] = React.useState<OrgOptionItem[]>([]);
  const [newPermRoleLevel, setNewPermRoleLevel] = React.useState<KbRoleLevel>('VIEWER');

  // 空间新建/编辑弹窗
  const [spaceDialogOpen, setSpaceDialogOpen] = React.useState(false);
  const [editingSpace, setEditingSpace] = React.useState<KbSpaceVO | null>(null);
  const [spaceForm, setSpaceForm] = React.useState<{
    spaceKey: string;
    spaceName: string;
    description: string;
    visibilityMode: KbVisibilityMode;
  }>({
    spaceKey: '',
    spaceName: '',
    description: '',
    visibilityMode: 'TENANT_READ',
  });

  // 空间成员权限弹窗
  const [spaceMemberDialogOpen, setSpaceMemberDialogOpen] = React.useState(false);
  const [spaceMembersDraft, setSpaceMembersDraft] = React.useState<KbPermissionEntryDTO[]>([]);
  const [spaceMemberType, setSpaceMemberType] = React.useState<KbSubjectType>('USER');
  const [spaceMemberIds, setSpaceMemberIds] = React.useState<number[]>([]);
  const [spaceMemberItems, setSpaceMemberItems] = React.useState<OrgOptionItem[]>([]);
  const [spaceMemberRole, setSpaceMemberRole] = React.useState<KbRoleLevel>('EDITOR');

  // 新建文档弹窗
  const [createPageDialogOpen, setCreatePageDialogOpen] = React.useState(false);
  const [createPageParentId, setCreatePageParentId] = React.useState<number>(0);
  const [createPageTitle, setCreatePageTitle] = React.useState('');
  const [createPageSummary, setCreatePageSummary] = React.useState('');

  // 移动文档弹窗
  const [moveDialogPage, setMoveDialogPage] = React.useState<KbPageTreeNodeVO | null>(null);
  const [moveTargetParentId, setMoveTargetParentId] = React.useState<number>(0);
  const [moveSortNo, setMoveSortNo] = React.useState<string>('10');

  // 发布与强制必读配置弹窗
  const [publishDialogOpen, setPublishDialogOpen] = React.useState(false);
  const [publishMandatory, setPublishMandatory] = React.useState(false);
  const [publishScopeType, setPublishScopeType] = React.useState<KbMandatoryScopeType>('ALL');
  const [publishScopeIds, setPublishScopeIds] = React.useState<number[]>([]);
  const [publishDeadline, setPublishDeadline] = React.useState('');
  const [publishCrmSnippet, setPublishCrmSnippet] = React.useState(false);
  const [publishExternalVisible, setPublishExternalVisible] = React.useState(false);

  // 催办弹窗备注
  const [remindRemark, setRemindRemark] = React.useState('');

  // 我的待签必读弹窗
  const [todosDialogOpen, setTodosDialogOpen] = React.useState(false);

  // 删除确认弹窗
  const [deleteTargetPage, setDeleteTargetPage] = React.useState<KbPageTreeNodeVO | null>(null);

  // 兼容旧链接 ?docId= 自动跳转至映射页面
  const legacyQuery = useQuery({
    queryKey: ['oa-kb-legacy-doc', legacyDocId],
    queryFn: () => oaKbSpaceApi.getByLegacyDocId(legacyDocId!),
    enabled: Boolean(legacyDocId && legacyDocId > 0),
    retry: false,
  });

  React.useEffect(() => {
    if (legacyQuery.data) {
      setSelectedSpaceId(legacyQuery.data.spaceId);
      setSelectedPageId(legacyQuery.data.pageId);
    }
  }, [legacyQuery.data]);

  // 查询可访问空间列表
  const spacesQuery = useQuery({
    queryKey: ['oa-kb-spaces'],
    queryFn: () => oaKbSpaceApi.listSpaces(),
  });

  const spaces = spacesQuery.data ?? [];

  React.useEffect(() => {
    if (spaces.length === 0) return;
    if (!selectedSpaceId || !spaces.some((s) => s.spaceId === selectedSpaceId)) {
      setSelectedSpaceId(spaces[0].spaceId);
    }
  }, [spaces, selectedSpaceId]);

  // 查询空间工作台聚合数据（空间摘要 + 文档树）
  const workspaceQuery = useQuery({
    queryKey: ['oa-kb-workspace', selectedSpaceId],
    queryFn: () => oaKbSpaceApi.getWorkspace(selectedSpaceId!),
    enabled: Boolean(selectedSpaceId),
  });

  const workspace = workspaceQuery.data;
  const treeNodes = workspace?.tree ?? [];

  // 默认展开所有节点并选中第一篇文档
  React.useEffect(() => {
    if (treeNodes.length === 0) return;
    setExpandedIds((prev) => {
      if (prev.size > 0) return prev;
      return new Set<number>(collectAllNodeIds(treeNodes));
    });
    const allIds = collectAllNodeIds(treeNodes);
    if (!selectedPageId || !allIds.includes(selectedPageId)) {
      const first = collectFirstPageId(treeNodes);
      if (first) setSelectedPageId(first);
    }
  }, [treeNodes, selectedPageId]);

  // 查询当前文档详情
  const pageDetailQuery = useQuery({
    queryKey: ['oa-kb-page-detail', selectedPageId],
    queryFn: () => oaKbSpaceApi.getPageDetail(selectedPageId!),
    enabled: Boolean(selectedPageId),
  });

  const activePage = pageDetailQuery.data;

  // 查询当前文档页面权限
  const pagePermQuery = useQuery({
    queryKey: ['oa-kb-page-perms', selectedPageId],
    queryFn: () => oaKbSpaceApi.getPagePermissions(selectedPageId!),
    enabled: Boolean(selectedPageId) && inspectorOpen && inspectorTab === 'permissions',
  });

  React.useEffect(() => {
    if (pagePermQuery.data) {
      setPermModeDraft(pagePermQuery.data.permissionMode);
      setPermEntriesDraft(
        pagePermQuery.data.entries.map((entry) => ({
          subjectType: entry.subjectType,
          subjectId: entry.subjectId,
          subjectName: entry.subjectName,
          roleLevel: entry.roleLevel,
        })),
      );
    }
  }, [pagePermQuery.data]);

  // 查询必读签收统计
  const mandatoryStatsQuery = useQuery({
    queryKey: ['oa-kb-mandatory-stats', selectedPageId],
    queryFn: () => oaKbSpaceApi.getMandatoryStats(selectedPageId!),
    enabled:
      Boolean(selectedPageId) &&
      inspectorOpen &&
      inspectorTab === 'mandatory' &&
      activePage?.mandatoryReadFlag === 1,
    retry: false,
  });

  // 查询我的待签必读列表
  const myTodosQuery = useQuery({
    queryKey: ['oa-kb-my-todos'],
    queryFn: () => oaKbSpaceApi.listMyMandatoryTodos(),
  });

  // 实时检索
  const searchQuery = useQuery({
    queryKey: ['oa-kb-search', selectedSpaceId, searchKeyword.trim()],
    queryFn: () =>
      oaKbSpaceApi.searchPages({
        keyword: searchKeyword.trim(),
        limit: 15,
      }),
    enabled: searchKeyword.trim().length > 0,
  });

  // 空间成员查询（弹窗打开时）
  const spaceMembersQuery = useQuery({
    queryKey: ['oa-kb-space-members', selectedSpaceId],
    queryFn: () => oaKbSpaceApi.listSpaceMembers(selectedSpaceId!),
    enabled: Boolean(selectedSpaceId) && spaceMemberDialogOpen,
  });

  React.useEffect(() => {
    if (spaceMembersQuery.data) {
      setSpaceMembersDraft(
        spaceMembersQuery.data.map((m) => ({
          subjectType: m.subjectType,
          subjectId: m.subjectId,
          subjectName: m.subjectName,
          roleLevel: m.roleLevel,
        })),
      );
    }
  }, [spaceMembersQuery.data]);

  const invalidateWorkspace = React.useCallback(
    (spaceId?: number | null, pageId?: number | null) => {
      void queryClient.invalidateQueries({ queryKey: ['oa-kb-spaces'] });
      void queryClient.invalidateQueries({ queryKey: ['oa-kb-my-todos'] });
      if (spaceId) {
        void queryClient.invalidateQueries({ queryKey: ['oa-kb-workspace', spaceId] });
      }
      if (pageId) {
        void queryClient.invalidateQueries({ queryKey: ['oa-kb-page-detail', pageId] });
        void queryClient.invalidateQueries({ queryKey: ['oa-kb-page-perms', pageId] });
        void queryClient.invalidateQueries({ queryKey: ['oa-kb-mandatory-stats', pageId] });
      }
    },
    [queryClient],
  );

  // 编辑软锁租约续期（每 45 秒续期，退出编辑或卸载时释放）
  React.useEffect(() => {
    if (!editMode || !selectedPageId) return;
    let active = true;
    const renew = () => {
      void oaKbSpaceApi
        .acquireEditLock(selectedPageId)
        .then((lock) => {
          if (!active || !lock) return;
          if (lock.locked && !lock.ownedByCurrentUser) {
            setLockNoticeText(
              `${lock.editorUserName || '其他成员'} 正在编辑此文档（约 ${lock.ttlSeconds ?? 120} 秒租约），保存时将执行版本冲突校验`,
            );
          } else if (lock.degraded) {
            setLockNoticeText('编辑锁服务当前降级运行，已启用版本乐观锁保护防止覆盖');
          } else {
            setLockNoticeText(null);
          }
        })
        .catch(() => {
          // 软锁静默降级
        });
    };
    renew();
    const timer = window.setInterval(renew, 45_000);
    return () => {
      active = false;
      window.clearInterval(timer);
      void oaKbSpaceApi.releaseEditLock(selectedPageId).catch(() => {});
    };
  }, [editMode, selectedPageId]);

  const actionMutation = useMutation({
    mutationFn: async (runner: () => Promise<unknown>) => runner(),
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  // 保存页面逻辑（支持手动保存 & 30秒自动草稿保存）
  const saveDraftPage = React.useCallback(
    async (silent = false) => {
      if (!activePage || !draftTitle.trim()) {
        if (!silent) toast.warning('请输入文档标题');
        return;
      }
      try {
        const updated = await oaKbSpaceApi.updatePage(activePage.pageId, {
          title: draftTitle.trim(),
          summary: draftSummary.trim(),
          contentJson: draftJson,
          contentHtml: draftHtml,
          contentPlain: draftPlain,
          crmSnippetFlag: draftCrmSnippet ? 1 : 0,
          externalVisibleFlag: draftExternalVisible ? 1 : 0,
          version: activePage.version,
          linkTargets: draftLinks,
        });
        setDirty(false);
        queryClient.setQueryData(['oa-kb-page-detail', activePage.pageId], updated);
        invalidateWorkspace(activePage.spaceId, activePage.pageId);
        if (!silent) {
          toast.success('文档内容已保存，双向引用已同步更新');
        }
      } catch (err) {
        if (!silent) {
          toast.error(getErrorMessage(err, '保存失败，请刷新最新版本后重试'));
        }
      }
    },
    [
      activePage,
      draftTitle,
      draftSummary,
      draftJson,
      draftHtml,
      draftPlain,
      draftCrmSnippet,
      draftExternalVisible,
      draftLinks,
      queryClient,
      invalidateWorkspace,
    ],
  );

  // 编辑态 30s 防抖自动保存草稿
  React.useEffect(() => {
    if (!editMode || !dirty || !activePage) return;
    const timer = window.setTimeout(() => {
      void saveDraftPage(true);
    }, 30_000);
    return () => window.clearTimeout(timer);
  }, [editMode, dirty, activePage, saveDraftPage]);

  const enterEditMode = () => {
    if (!activePage) return;
    setDraftTitle(activePage.title);
    setDraftSummary(activePage.summary ?? '');
    setDraftJson(activePage.contentJson ?? '');
    setDraftHtml(activePage.contentHtml ?? '');
    setDraftPlain(activePage.contentPlain ?? '');
    setDraftLinks(
      (activePage.outboundLinks ?? []).map((item) => ({
        targetPageId: item.pageId,
        linkLabel: item.linkLabel || item.title,
      })),
    );
    setDraftCrmSnippet(activePage.crmSnippetFlag === 1);
    setDraftExternalVisible(activePage.externalVisibleFlag === 1);
    setDirty(false);
    setEditMode(true);
  };

  const exitEditMode = () => {
    setEditMode(false);
    setDirty(false);
    setLockNoticeText(null);
  };

  const handleNavigatePage = (targetPageId: number, targetSpaceId?: number) => {
    if (editMode) {
      exitEditMode();
    }
    if (targetSpaceId && targetSpaceId !== selectedSpaceId) {
      setSelectedSpaceId(targetSpaceId);
    }
    setSelectedPageId(targetPageId);
    setSearchFocused(false);
  };

  const handleNavigateByPageIdOnly = (targetPageId: number) => {
    if (editMode) {
      exitEditMode();
    }
    void oaKbSpaceApi
      .getPageDetail(targetPageId)
      .then((detail) => {
        setSelectedSpaceId(detail.spaceId);
        setSelectedPageId(detail.pageId);
        queryClient.setQueryData(['oa-kb-page-detail', detail.pageId], detail);
      })
      .catch((err) => {
        toast.error(getErrorMessage(err, '目标文档不存在或无访问权限'));
      });
  };

  const openCreateSpaceDialog = (space?: KbSpaceVO) => {
    if (space) {
      setEditingSpace(space);
      setSpaceForm({
        spaceKey: space.spaceKey,
        spaceName: space.spaceName,
        description: space.description ?? '',
        visibilityMode: space.visibilityMode,
      });
    } else {
      setEditingSpace(null);
      setSpaceForm({
        spaceKey: '',
        spaceName: '',
        description: '',
        visibilityMode: 'TENANT_READ',
      });
    }
    setSpaceDialogOpen(true);
  };

  const handleSaveSpace = () => {
    if (!spaceForm.spaceName.trim()) {
      toast.warning('请输入知识空间名称');
      return;
    }
    if (!editingSpace && !spaceForm.spaceKey.trim()) {
      toast.warning('请输入空间唯一标识键（如 product-handbook）');
      return;
    }
    actionMutation.mutate(
      () =>
        editingSpace
          ? oaKbSpaceApi.updateSpace(editingSpace.spaceId, {
              spaceId: editingSpace.spaceId,
              spaceKey: editingSpace.spaceKey,
              spaceName: spaceForm.spaceName.trim(),
              description: spaceForm.description.trim(),
              visibilityMode: spaceForm.visibilityMode,
              version: editingSpace.version,
            })
          : oaKbSpaceApi.createSpace({
              spaceKey: spaceForm.spaceKey.trim(),
              spaceName: spaceForm.spaceName.trim(),
              description: spaceForm.description.trim(),
              visibilityMode: spaceForm.visibilityMode,
            }),
      {
        onSuccess: (res) => {
          const saved = res as KbSpaceVO;
          toast.success(editingSpace ? '知识空间已更新' : '知识空间已创建');
          setSpaceDialogOpen(false);
          invalidateWorkspace(saved.spaceId, null);
          setSelectedSpaceId(saved.spaceId);
          if (!editingSpace) {
            setSelectedPageId(null);
          }
        },
      },
    );
  };

  const openCreatePageDialog = (parentPageId: number) => {
    setCreatePageParentId(parentPageId);
    setCreatePageTitle('');
    setCreatePageSummary('');
    setCreatePageDialogOpen(true);
  };

  const handleCreatePage = () => {
    if (!selectedSpaceId) return;
    if (!createPageTitle.trim()) {
      toast.warning('请输入文档标题');
      return;
    }
    actionMutation.mutate(
      () =>
        oaKbSpaceApi.createPage({
          spaceId: selectedSpaceId,
          parentPageId: createPageParentId,
          title: createPageTitle.trim(),
          summary: createPageSummary.trim(),
          contentHtml: '<p></p>',
          contentPlain: '',
        }),
      {
        onSuccess: (res) => {
          const created = res as { pageId: number; spaceId: number };
          toast.success('文档已创建');
          setCreatePageDialogOpen(false);
          setExpandedIds((prev) => new Set<number>([...prev, createPageParentId, created.pageId]));
          setSelectedPageId(created.pageId);
          invalidateWorkspace(created.spaceId, created.pageId);
        },
      },
    );
  };

  const openPublishDialog = () => {
    if (!activePage) return;
    setPublishMandatory(activePage.mandatoryReadFlag === 1);
    setPublishScopeType(activePage.mandatoryScopeType || 'ALL');
    setPublishScopeIds(activePage.mandatoryScopeIds ?? []);
    setPublishDeadline(formatDeadlineInput(activePage.readDeadline));
    setPublishCrmSnippet(editMode ? draftCrmSnippet : activePage.crmSnippetFlag === 1);
    setPublishExternalVisible(editMode ? draftExternalVisible : activePage.externalVisibleFlag === 1);
    setPublishDialogOpen(true);
  };

  const handleConfirmPublish = () => {
    if (!activePage) return;
    if (publishMandatory && publishScopeType !== 'ALL' && publishScopeIds.length === 0) {
      toast.warning('请至少选择一个必读目标部门或人员');
      return;
    }
    actionMutation.mutate(
      async () => {
        if (editMode) {
          return oaKbSpaceApi.updatePage(activePage.pageId, {
            title: draftTitle.trim() || activePage.title,
            summary: draftSummary.trim(),
            contentJson: draftJson,
            contentHtml: draftHtml,
            contentPlain: draftPlain,
            crmSnippetFlag: publishCrmSnippet ? 1 : 0,
            externalVisibleFlag: publishExternalVisible ? 1 : 0,
            mandatoryReadFlag: publishMandatory ? 1 : 0,
            mandatoryScopeType: publishMandatory ? publishScopeType : undefined,
            mandatoryScopeIds: publishMandatory ? publishScopeIds : undefined,
            readDeadline: publishMandatory ? toBackendDateTime(publishDeadline) : undefined,
            version: activePage.version,
            publish: true,
            linkTargets: draftLinks,
          });
        }
        return oaKbSpaceApi.publishPage(activePage.pageId, {
          mandatoryReadFlag: publishMandatory ? 1 : 0,
          mandatoryScopeType: publishMandatory ? publishScopeType : undefined,
          mandatoryScopeIds: publishMandatory ? publishScopeIds : undefined,
          readDeadline: publishMandatory ? toBackendDateTime(publishDeadline) : undefined,
          crmSnippetFlag: publishCrmSnippet ? 1 : 0,
          externalVisibleFlag: publishExternalVisible ? 1 : 0,
          version: activePage.version,
        });
      },
      {
        onSuccess: (updated) => {
          toast.success(
            publishMandatory ? '文档已发布并下发强制必读签收待办' : '文档新版本已正式发布',
          );
          setPublishDialogOpen(false);
          if (editMode) exitEditMode();
          queryClient.setQueryData(['oa-kb-page-detail', activePage.pageId], updated);
          invalidateWorkspace(activePage.spaceId, activePage.pageId);
        },
      },
    );
  };

  const handleConfirmMove = () => {
    if (!moveDialogPage) return;
    const sortNum = Number(moveSortNo);
    actionMutation.mutate(
      () =>
        oaKbSpaceApi.movePage(moveDialogPage.pageId, {
          targetSpaceId: moveDialogPage.spaceId,
          targetParentPageId: moveTargetParentId,
          sortNo: Number.isFinite(sortNum) ? sortNum : undefined,
        }),
      {
        onSuccess: () => {
          toast.success('文档层级位置已更新');
          setMoveDialogPage(null);
          invalidateWorkspace(selectedSpaceId, moveDialogPage.pageId);
        },
      },
    );
  };

  const handleCreateComment = () => {
    if (!activePage) return;
    if (!commentBody.trim()) {
      toast.warning('请输入批注内容');
      return;
    }
    actionMutation.mutate(
      () =>
        oaKbSpaceApi.createComment(activePage.pageId, {
          parentCommentId: 0,
          quoteText: commentQuote.trim() || undefined,
          content: commentBody.trim(),
          mentionUserIds: commentMentions.length > 0 ? commentMentions : undefined,
        }),
      {
        onSuccess: () => {
          toast.success('批注已发表');
          setCommentQuote('');
          setCommentBody('');
          setCommentMentions([]);
          invalidateWorkspace(activePage.spaceId, activePage.pageId);
        },
      },
    );
  };

  const handleReplyComment = (parentId: number) => {
    if (!activePage || !replyDraft.trim()) return;
    actionMutation.mutate(
      () =>
        oaKbSpaceApi.createComment(activePage.pageId, {
          parentCommentId: parentId,
          content: replyDraft.trim(),
        }),
      {
        onSuccess: () => {
          toast.success('回复已发表');
          setReplyingCommentId(null);
          setReplyDraft('');
          invalidateWorkspace(activePage.spaceId, activePage.pageId);
        },
      },
    );
  };

  const handleAddPermissionEntry = (
    target: 'page' | 'space',
    subjectType: KbSubjectType,
    subjectIds: number[],
    subjectItems: OrgOptionItem[],
    roleLevel: KbRoleLevel,
  ) => {
    if (subjectIds.length === 0) {
      toast.warning('请先选择授权对象');
      return;
    }
    const nameMap = new Map<number, string>(subjectItems.map((item) => [item.id, item.name]));
    const updater = (prev: KbPermissionEntryDTO[]): KbPermissionEntryDTO[] => {
      const next = [...prev];
      for (const sid of subjectIds) {
        const idx = next.findIndex((e) => e.subjectType === subjectType && e.subjectId === sid);
        const entry: KbPermissionEntryDTO = {
          subjectType,
          subjectId: sid,
          subjectName: nameMap.get(sid) || `${SUBJECT_TYPE_LABELS[subjectType]}#${sid}`,
          roleLevel,
        };
        if (idx >= 0) next[idx] = entry;
        else next.push(entry);
      }
      return next;
    };
    if (target === 'page') {
      setPermEntriesDraft(updater);
      setNewPermSubjectIds([]);
      setNewPermSubjectItems([]);
    } else {
      setSpaceMembersDraft(updater);
      setSpaceMemberIds([]);
      setSpaceMemberItems([]);
    }
  };

  const flattenedTree = React.useMemo(() => flattenTreeNodes(treeNodes), [treeNodes]);
  const currentSpace = workspace?.space ?? spaces.find((s) => s.spaceId === selectedSpaceId) ?? null;
  const canEditSpace = hasKbRoleAtLeast(workspace?.effectiveRole, 'EDITOR');
  const canAdminSpace = hasKbRoleAtLeast(workspace?.effectiveRole, 'ADMIN');
  const canEditPage = hasKbRoleAtLeast(activePage?.effectiveRole, 'EDITOR');
  const canCommentPage = hasKbRoleAtLeast(activePage?.effectiveRole, 'COMMENTER');
  const canAdminPage = hasKbRoleAtLeast(activePage?.effectiveRole, 'ADMIN');
  const totalTodos = (myTodosQuery.data ?? []).length;

  const visibleComments = React.useMemo(() => {
    const all = activePage?.comments ?? [];
    if (commentFilterResolved === 'all') return all;
    return all.filter((c) => c.resolvedFlag !== 1);
  }, [activePage?.comments, commentFilterResolved]);

  // 渲染递归无限层级文档树节点
  const renderTreeNode = (node: KbPageTreeNodeVO, depth: number): React.ReactNode => {
    const hasChildren = node.children && node.children.length > 0;
    const expanded = expandedIds.has(node.pageId);
    const active = selectedPageId === node.pageId;
    const nodeCanEdit = hasKbRoleAtLeast(node.effectiveRole, 'EDITOR');
    const nodeCanAdmin = hasKbRoleAtLeast(node.effectiveRole, 'ADMIN');

    const menuItems: ContextMenuItemDef[] = [
      {
        key: 'add-child',
        label: '新建子文档',
        icon: <IconPlus className="size-3.5" stroke={1.75} />,
        disabled: !nodeCanEdit,
        onSelect: () => openCreatePageDialog(node.pageId),
      },
      {
        key: 'move',
        label: '移动层级',
        icon: <IconArrowsMove className="size-3.5" stroke={1.75} />,
        disabled: !nodeCanEdit,
        onSelect: () => {
          setMoveDialogPage(node);
          setMoveTargetParentId(node.parentPageId);
          setMoveSortNo(String(node.sortNo ?? 10));
        },
      },
      {
        key: 'perm',
        label: '页面权限配置',
        icon: <IconShieldLock className="size-3.5" stroke={1.75} />,
        disabled: !nodeCanAdmin,
        onSelect: () => {
          handleNavigatePage(node.pageId, node.spaceId);
          setInspectorOpen(true);
          setInspectorTab('permissions');
        },
      },
      {
        key: 'delete',
        label: '删除文档',
        icon: <IconTrash className="size-3.5" stroke={1.75} />,
        danger: true,
        separatorBefore: true,
        disabled: !nodeCanEdit,
        onSelect: () => setDeleteTargetPage(node),
      },
    ];

    return (
      <div key={node.pageId}>
        <ContextMenu items={menuItems}>
          <div
            style={{ paddingLeft: `${depth * 14 + 8}px` }}
            className={cn(
              'group flex items-center justify-between gap-1 rounded-[7px] py-1.5 pr-1.5 text-[13px] transition-colors',
              active
                ? 'bg-primary/10 font-medium text-primary'
                : 'text-foreground/85 hover:bg-muted/70 hover:text-foreground',
            )}
          >
            <div className="flex min-w-0 flex-1 items-center gap-1">
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  if (!hasChildren) return;
                  setExpandedIds((prev) => {
                    const next = new Set(prev);
                    if (next.has(node.pageId)) next.delete(node.pageId);
                    else next.add(node.pageId);
                    return next;
                  });
                }}
                className={cn(
                  'flex size-4 shrink-0 cursor-pointer items-center justify-center rounded text-muted-foreground hover:bg-foreground/10',
                  !hasChildren && 'invisible',
                )}
              >
                {expanded ? (
                  <IconChevronDown className="size-3.5" stroke={1.75} />
                ) : (
                  <IconChevronRight className="size-3.5" stroke={1.75} />
                )}
              </button>
              <button
                type="button"
                onClick={() => handleNavigatePage(node.pageId, node.spaceId)}
                className="flex min-w-0 flex-1 cursor-pointer items-center gap-1.5 text-left"
              >
                {hasChildren ? (
                  expanded ? (
                    <IconFolderOpen className="size-3.5 shrink-0 opacity-75" stroke={1.75} />
                  ) : (
                    <IconFolder className="size-3.5 shrink-0 opacity-75" stroke={1.75} />
                  )
                ) : (
                  <IconFileText className="size-3.5 shrink-0 opacity-75" stroke={1.75} />
                )}
                <span className="truncate">{node.title}</span>
              </button>
            </div>

            <div className="flex shrink-0 items-center gap-1">
              {node.permissionMode === 'CUSTOM' ? (
                <IconLock className="size-3 text-amber-600" stroke={1.75} title="自定义独立权限" />
              ) : null}
              {node.mandatoryReadFlag === 1 && node.ackStatus === 'PENDING' ? (
                <Badge tone="warning">待签</Badge>
              ) : null}
              {node.status === 'DRAFT' ? (
                <span className="size-1.5 rounded-full bg-amber-500" title="草稿" />
              ) : null}
              {nodeCanEdit ? (
                <button
                  type="button"
                  title="新建子文档"
                  onClick={(e) => {
                    e.stopPropagation();
                    openCreatePageDialog(node.pageId);
                  }}
                  className="hidden size-5 cursor-pointer items-center justify-center rounded text-muted-foreground hover:bg-background hover:text-foreground group-hover:inline-flex"
                >
                  <IconPlus className="size-3.5" stroke={1.75} />
                </button>
              ) : null}
            </div>
          </div>
        </ContextMenu>
        {hasChildren && expanded ? (
          <div>{node.children.map((child) => renderTreeNode(child, depth + 1))}</div>
        ) : null}
      </div>
    );
  };

  // 左侧面板：空间切换器 + 全文搜索 + 无限层级文档树
  const leftPane = (
    <div className="flex h-full flex-col border-r border-border bg-card">
      {/* 空间切换头部 */}
      <div className="space-y-2 border-b border-border p-3">
        <div className="flex items-center justify-between gap-1.5">
          <span className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
            <IconBook className="size-4 text-primary" stroke={1.75} />
            知识空间
          </span>
          <div className="flex items-center gap-1">
            {totalTodos > 0 ? (
              <Button
                size="xs"
                variant="outline"
                onClick={() => setTodosDialogOpen(true)}
                title="我的必读待签收"
              >
                <IconBell className="size-3.5 text-amber-600" stroke={1.75} />
                <span>{totalTodos}</span>
              </Button>
            ) : null}
            <Button
              size="xs"
              variant="outline"
              onClick={() => openCreateSpaceDialog()}
              title="新建知识空间"
            >
              <IconPlus className="size-3.5" stroke={1.75} />
              空间
            </Button>
          </div>
        </div>

        <Select
          value={selectedSpaceId ? String(selectedSpaceId) : ''}
          onValueChange={(v) => {
            const nextId = Number(v);
            if (Number.isFinite(nextId) && nextId > 0) {
              if (editMode) exitEditMode();
              setSelectedSpaceId(nextId);
              setSelectedPageId(null);
              setExpandedIds(new Set());
            }
          }}
        >
          <SelectTrigger className="h-8 text-xs">
            <SelectValue placeholder={spacesQuery.isLoading ? '加载空间…' : '选择知识空间'} />
          </SelectTrigger>
          <SelectContent>
            {spaces.map((space) => (
              <SelectItem key={space.spaceId} value={String(space.spaceId)}>
                {space.spaceName}（{space.pageCount} 篇）
              </SelectItem>
            ))}
          </SelectContent>
        </Select>

        {currentSpace ? (
          <div className="flex items-center justify-between gap-1 text-[11px] text-muted-foreground">
            <div className="flex items-center gap-1.5 truncate">
              <Badge tone={ROLE_TONES[currentSpace.effectiveRole]}>
                {ROLE_LABELS[currentSpace.effectiveRole]}
              </Badge>
              <span className="truncate">
                {currentSpace.visibilityMode === 'PRIVATE'
                  ? '私有空间'
                  : currentSpace.visibilityMode === 'TENANT_EDIT'
                    ? '全员协作'
                    : '全员只读'}
              </span>
            </div>
            {canAdminSpace ? (
              <div className="flex shrink-0 items-center gap-0.5">
                <Button
                  size="xs"
                  variant="ghost"
                  className="h-6 px-1.5"
                  onClick={() => setSpaceMemberDialogOpen(true)}
                  title="空间成员权限"
                >
                  <IconUsers className="size-3.5" stroke={1.75} />
                </Button>
                <Button
                  size="xs"
                  variant="ghost"
                  className="h-6 px-1.5"
                  onClick={() => openCreateSpaceDialog(currentSpace)}
                  title="空间设置"
                >
                  <IconSettings className="size-3.5" stroke={1.75} />
                </Button>
              </div>
            ) : null}
          </div>
        ) : null}

        {/* 快速搜索框 */}
        <div className="relative">
          <IconSearch
            className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-muted-foreground"
            stroke={1.75}
          />
          <Input
            value={searchKeyword}
            onFocus={() => setSearchFocused(true)}
            onChange={(e) => setSearchKeyword(e.target.value)}
            placeholder="检索权限范围内文档…"
            className="h-8 pl-8 pr-7 text-xs"
          />
          {searchKeyword ? (
            <button
              type="button"
              onClick={() => {
                setSearchKeyword('');
                setSearchFocused(false);
              }}
              className="absolute right-2 top-2 cursor-pointer text-muted-foreground hover:text-foreground"
            >
              <IconX className="size-3.5" stroke={1.75} />
            </button>
          ) : null}
        </div>
      </div>

      {/* 搜索结果或无限层级文档树 */}
      <ScrollArea className="min-h-0 flex-1">
        {searchFocused && searchKeyword.trim() ? (
          <div className="space-y-1 p-2">
            <div className="px-2 py-1 text-[11px] font-medium text-muted-foreground">
              搜索结果（已按权限过滤）
            </div>
            {searchQuery.isLoading ? (
              <div className="py-6 text-center text-xs text-muted-foreground">正在检索…</div>
            ) : (searchQuery.data ?? []).length === 0 ? (
              <div className="py-6 text-center text-xs text-muted-foreground">未命中可读文档</div>
            ) : (
              (searchQuery.data ?? []).map((hit) => (
                <button
                  key={hit.pageId}
                  type="button"
                  onClick={() => handleNavigatePage(hit.pageId, hit.spaceId)}
                  className="flex w-full cursor-pointer flex-col gap-0.5 rounded-[7px] px-2.5 py-2 text-left hover:bg-muted"
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="truncate text-xs font-medium text-foreground">{hit.title}</span>
                    <Badge tone="neutral">{hit.spaceName}</Badge>
                  </div>
                  {hit.snippet ? (
                    <span className="line-clamp-2 text-[11px] text-muted-foreground">{hit.snippet}</span>
                  ) : null}
                </button>
              ))
            )}
          </div>
        ) : (
          <div className="space-y-1 p-2">
            <div className="flex items-center justify-between px-2 py-1">
              <span className="text-[11px] font-semibold uppercase tracking-wide text-muted-foreground">
                文档目录 ({workspace?.totalPageCount ?? 0})
              </span>
              {canEditSpace && selectedSpaceId ? (
                <Button
                  size="xs"
                  variant="ghost"
                  className="h-6 px-1.5 text-xs"
                  onClick={() => openCreatePageDialog(0)}
                >
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建页
                </Button>
              ) : null}
            </div>

            {workspaceQuery.isLoading ? (
              <div className="py-8 text-center text-xs text-muted-foreground">加载文档树…</div>
            ) : treeNodes.length === 0 ? (
              <div className="rounded-[8px] border border-dashed border-border px-3 py-8 text-center text-xs text-muted-foreground">
                <div>当前空间暂无文档</div>
                {canEditSpace && selectedSpaceId ? (
                  <Button
                    size="xs"
                    variant="outline"
                    className="mt-2.5"
                    onClick={() => openCreatePageDialog(0)}
                  >
                    <IconPlus className="size-3.5" stroke={1.75} />
                    创建第一篇文档
                  </Button>
                ) : null}
              </div>
            ) : (
              <div className="space-y-0.5">{treeNodes.map((node) => renderTreeNode(node, 0))}</div>
            )}
          </div>
        )}
      </ScrollArea>
    </div>
  );

  // 中间主区：文档阅读/块级编辑工作台
  const centerPane = (
    <div className="flex h-full min-w-0 flex-col bg-background">
      {!selectedSpaceId && spaces.length === 0 && !spacesQuery.isLoading ? (
        <div className="flex flex-1 items-center justify-center p-6">
          <Empty>
            <EmptyIcon>
              <IconBook className="size-6" stroke={1.75} />
            </EmptyIcon>
            <EmptyTitle>尚未创建协作知识空间</EmptyTitle>
            <EmptyDescription>
              创建公司制度库、研发规范或客服 FAQ 知识空间，开启多级文档树与双向链接协作
            </EmptyDescription>
            <EmptyAction>
              <Button size="sm" onClick={() => openCreateSpaceDialog()}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建首个知识空间
              </Button>
            </EmptyAction>
          </Empty>
        </div>
      ) : !selectedPageId ? (
        <div className="flex flex-1 items-center justify-center p-6">
          <Empty>
            <EmptyIcon>
              <IconFileText className="size-6" stroke={1.75} />
            </EmptyIcon>
            <EmptyTitle>选择或新建一篇知识文档</EmptyTitle>
            <EmptyDescription>
              从左侧目录树选择文档阅读，或创建新页面体验块级编辑、Slash 命令与双向引用
            </EmptyDescription>
            {canEditSpace && selectedSpaceId ? (
              <EmptyAction>
                <Button size="sm" onClick={() => openCreatePageDialog(0)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建文档
                </Button>
              </EmptyAction>
            ) : null}
          </Empty>
        </div>
      ) : pageDetailQuery.isLoading ? (
        <div className="flex flex-1 items-center justify-center text-xs text-muted-foreground">
          正在加载文档详情…
        </div>
      ) : pageDetailQuery.isError || !activePage ? (
        <div className="flex flex-1 items-center justify-center p-6">
          <Alert variant="error" className="max-w-md">
            <AlertTitle>无法访问该知识文档</AlertTitle>
            <AlertDescription>
              {getErrorMessage(pageDetailQuery.error, '文档不存在或当前账号无权限查看')}
            </AlertDescription>
          </Alert>
        </div>
      ) : (
        <>
          {/* 文档顶栏操作区 */}
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-card px-4 py-2.5">
            <div className="flex min-w-0 items-center gap-2">
              <Badge tone={activePage.status === 'PUBLISHED' ? 'success' : 'warning'} dot>
                {activePage.status === 'PUBLISHED' ? '已发布' : '草稿'}
              </Badge>
              <Badge tone="info">V{activePage.currentVersionNo}</Badge>
              <Badge tone={ROLE_TONES[activePage.effectiveRole]}>
                {ROLE_LABELS[activePage.effectiveRole]}
              </Badge>
              {activePage.permissionMode === 'CUSTOM' ? (
                <Badge tone="warning" icon={<IconLock className="size-3" stroke={1.75} />}>
                  独立权限
                </Badge>
              ) : null}
              {activePage.crmSnippetFlag === 1 ? (
                <Badge tone="purple" icon={<IconSparkles className="size-3" stroke={1.75} />}>
                  CRM 话术库
                </Badge>
              ) : null}
              {editMode && dirty ? (
                <span className="text-[11px] text-amber-600">未保存修改…</span>
              ) : null}
            </div>

            <div className="flex flex-wrap items-center gap-1.5">
              {canEditPage ? (
                editMode ? (
                  <>
                    <Button size="xs" variant="outline" onClick={exitEditMode}>
                      退出编辑
                    </Button>
                    <Button
                      size="xs"
                      variant="outline"
                      disabled={actionMutation.isPending}
                      onClick={() => void saveDraftPage(false)}
                    >
                      <IconCheck className="size-3.5" stroke={1.75} />
                      保存草稿
                    </Button>
                    <Button size="xs" disabled={actionMutation.isPending} onClick={openPublishDialog}>
                      <IconSend className="size-3.5" stroke={1.75} />
                      发布版本
                    </Button>
                  </>
                ) : (
                  <>
                    <Button size="xs" variant="outline" onClick={enterEditMode}>
                      <IconEdit className="size-3.5" stroke={1.75} />
                      编辑
                    </Button>
                    <Button size="xs" onClick={openPublishDialog}>
                      <IconSend className="size-3.5" stroke={1.75} />
                      发布设置
                    </Button>
                  </>
                )
              ) : null}

              <div className="mx-0.5 h-4 w-px bg-border" />

              <Button
                size="xs"
                variant={inspectorOpen && inspectorTab === 'backlinks' ? 'default' : 'ghost'}
                onClick={() => {
                  setInspectorOpen(true);
                  setInspectorTab('backlinks');
                }}
              >
                <IconLink className="size-3.5" stroke={1.75} />
                引用 ({(activePage.outboundLinks?.length ?? 0) + (activePage.backlinks?.length ?? 0)})
              </Button>
              <Button
                size="xs"
                variant={inspectorOpen && inspectorTab === 'comments' ? 'default' : 'ghost'}
                onClick={() => {
                  setInspectorOpen(true);
                  setInspectorTab('comments');
                }}
              >
                <IconMessageCircle className="size-3.5" stroke={1.75} />
                批注 ({activePage.unresolvedCommentCount ?? 0})
              </Button>
              <Button
                size="xs"
                variant={inspectorOpen && inspectorTab === 'permissions' ? 'default' : 'ghost'}
                onClick={() => {
                  setInspectorOpen(true);
                  setInspectorTab('permissions');
                }}
              >
                <IconShieldLock className="size-3.5" stroke={1.75} />
                权限
              </Button>
              {activePage.mandatoryReadFlag === 1 ? (
                <Button
                  size="xs"
                  variant={inspectorOpen && inspectorTab === 'mandatory' ? 'default' : 'ghost'}
                  onClick={() => {
                    setInspectorOpen(true);
                    setInspectorTab('mandatory');
                  }}
                >
                  <IconCheckupList className="size-3.5" stroke={1.75} />
                  签收台账
                </Button>
              ) : null}
              <Button
                size="xs"
                variant="ghost"
                onClick={() => invalidateWorkspace(activePage.spaceId, activePage.pageId)}
                title="刷新当前文档"
              >
                <IconRefresh className="size-3.5" stroke={1.75} />
              </Button>
            </div>
          </div>

          {/* 滚动正文区 */}
          <ScrollArea className="min-h-0 flex-1">
            <div className="mx-auto max-w-4xl space-y-4 px-6 py-5">
              {/* Redis 编辑软锁提示横幅 */}
              {lockNoticeText ? (
                <Alert variant="warning">
                  <AlertTitle>协同编辑锁提示</AlertTitle>
                  <AlertDescription>{lockNoticeText}</AlertDescription>
                </Alert>
              ) : !editMode && activePage.editLock?.locked && !activePage.editLock.ownedByCurrentUser ? (
                <Alert variant="warning">
                  <AlertTitle>文档正在被他人编辑</AlertTitle>
                  <AlertDescription>
                    {activePage.editLock.editorUserName || '某成员'} 正在编辑此文档（租约剩余约{' '}
                    {activePage.editLock.ttlSeconds ?? 120} 秒），为避免内容覆盖建议稍后进入编辑。
                  </AlertDescription>
                </Alert>
              ) : null}

              {/* 强制必读签收状态条 */}
              {activePage.mandatoryReadFlag === 1 && activePage.status === 'PUBLISHED' ? (
                activePage.myReceipt?.ackStatus === 'ACKNOWLEDGED' ? (
                  <Alert variant="success">
                    <AlertTitle>您已签收本版必读制度（V{activePage.currentVersionNo}）</AlertTitle>
                    <AlertDescription>
                      签收时间：{activePage.myReceipt.ackTime || '-'}
                    </AlertDescription>
                  </Alert>
                ) : (
                  <Alert variant="warning">
                    <AlertTitle>强制必读制度待签收（V{activePage.currentVersionNo}）</AlertTitle>
                    <AlertDescription className="flex flex-wrap items-center justify-between gap-2 pt-0.5">
                      <span>
                        请完整阅读正文并在下方或此处确认知悉
                        {activePage.readDeadline ? `，截止时间：${activePage.readDeadline}` : ''}
                      </span>
                      <Button
                        size="xs"
                        disabled={actionMutation.isPending}
                        onClick={() =>
                          actionMutation.mutate(
                            () => oaKbSpaceApi.acknowledgeMandatoryRead(activePage.pageId),
                            {
                              onSuccess: () => {
                                toast.success('已完成必读制度签收确认');
                                invalidateWorkspace(activePage.spaceId, activePage.pageId);
                              },
                            },
                          )
                        }
                      >
                        <IconCircleCheck className="size-3.5" stroke={1.75} />
                        我已完整阅读并知悉
                      </Button>
                    </AlertDescription>
                  </Alert>
                )
              ) : null}

              {editMode ? (
                <div className="space-y-3">
                  <Input
                    value={draftTitle}
                    onChange={(e) => {
                      setDraftTitle(e.target.value);
                      setDirty(true);
                    }}
                    placeholder="输入文档标题…"
                    className="h-11 text-lg font-semibold"
                  />
                  <Input
                    value={draftSummary}
                    onChange={(e) => {
                      setDraftSummary(e.target.value);
                      setDirty(true);
                    }}
                    placeholder="一句话摘要（选填，用于全文检索和 CRM 话术预览）"
                    className="text-xs"
                  />
                  <div className="flex flex-wrap items-center gap-4 rounded-[8px] border border-border bg-muted/20 px-3 py-2 text-xs">
                    <label className="flex items-center gap-2">
                      <Switch
                        checked={draftCrmSnippet}
                        onCheckedChange={(checked) => {
                          setDraftCrmSnippet(checked);
                          setDirty(true);
                        }}
                      />
                      <span>开放为 CRM 客服话术片段</span>
                    </label>
                    <label className="flex items-center gap-2">
                      <Switch
                        checked={draftExternalVisible}
                        onCheckedChange={(checked) => {
                          setDraftExternalVisible(checked);
                          setDirty(true);
                        }}
                      />
                      <span>允许外部门户展示</span>
                    </label>
                  </div>
                  <TiptapBlockEditor
                    pageId={activePage.pageId}
                    spaceId={activePage.spaceId}
                    contentJson={draftJson}
                    contentHtml={draftHtml}
                    readOnly={false}
                    onChange={(payload: TiptapBlockChangePayload) => {
                      setDraftJson(payload.contentJson);
                      setDraftHtml(payload.contentHtml);
                      setDraftPlain(payload.contentPlain);
                      setDraftLinks(payload.linkTargets);
                      setDirty(true);
                    }}
                  />
                </div>
              ) : (
                <div className="space-y-4">
                  <div className="space-y-1.5 border-b border-border pb-3">
                    <h1 className="text-2xl font-bold tracking-tight text-foreground">
                      {activePage.title}
                    </h1>
                    <div className="flex flex-wrap items-center gap-3 text-xs text-muted-foreground">
                      <span>空间：{activePage.spaceName}</span>
                      <span>作者：{activePage.authorName || '-'}</span>
                      <span>更新：{activePage.updateTime || activePage.createTime || '-'}</span>
                      {activePage.publishTime ? <span>发布：{activePage.publishTime}</span> : null}
                    </div>
                    {activePage.summary ? (
                      <div className="mt-2 rounded-[8px] border border-border bg-muted/30 px-3 py-2 text-xs text-muted-foreground">
                        {activePage.summary}
                      </div>
                    ) : null}
                  </div>

                  <TiptapBlockEditor
                    pageId={activePage.pageId}
                    spaceId={activePage.spaceId}
                    contentJson={activePage.contentJson}
                    contentHtml={activePage.contentHtml}
                    readOnly
                    canComment={canCommentPage}
                    onNavigatePage={handleNavigateByPageIdOnly}
                    onRequestComment={(quote) => {
                      setCommentQuote(quote);
                      setInspectorOpen(true);
                      setInspectorTab('comments');
                    }}
                  />

                  {/* 页底必读签收确认卡 */}
                  {activePage.mandatoryReadFlag === 1 &&
                  activePage.status === 'PUBLISHED' &&
                  activePage.myReceipt?.ackStatus !== 'ACKNOWLEDGED' ? (
                    <Card className="border-amber-300/70 bg-amber-50/40">
                      <CardContent className="flex flex-wrap items-center justify-between gap-3 p-4">
                        <div>
                          <div className="text-sm font-semibold text-foreground">
                            已阅读至文末？请完成制度签收
                          </div>
                          <div className="text-xs text-muted-foreground">
                            点击签收将记录带时间戳的个人知悉凭证（版本 V{activePage.currentVersionNo}）
                          </div>
                        </div>
                        <Button
                          size="sm"
                          disabled={actionMutation.isPending}
                          onClick={() =>
                            actionMutation.mutate(
                              () => oaKbSpaceApi.acknowledgeMandatoryRead(activePage.pageId),
                              {
                                onSuccess: () => {
                                  toast.success('已完成必读制度签收确认');
                                  invalidateWorkspace(activePage.spaceId, activePage.pageId);
                                },
                              },
                            )
                          }
                        >
                          <IconCircleCheck className="size-4" stroke={1.75} />
                          我已完整阅读并知悉
                        </Button>
                      </CardContent>
                    </Card>
                  ) : null}
                </div>
              )}
            </div>
          </ScrollArea>
        </>
      )}
    </div>
  );

  // 右侧协作检验抽屉：反向链接 / 划词批注 / 页面权限 / 必读签收统计
  const rightPane =
    inspectorOpen && activePage ? (
      <div className="flex h-full flex-col border-l border-border bg-card">
        <div className="flex items-center justify-between border-b border-border px-3 py-2">
          <span className="text-xs font-semibold text-foreground">文档协作面板</span>
          <Button size="xs" variant="ghost" onClick={() => setInspectorOpen(false)}>
            <IconX className="size-3.5" stroke={1.75} />
          </Button>
        </div>

        <Tabs
          value={inspectorTab}
          onValueChange={(v) => setInspectorTab(String(v) as InspectorTab)}
          className="flex min-h-0 flex-1 flex-col"
        >
          <TabsList className="gap-2 px-3">
            <TabsTrigger value="backlinks" className="text-xs">
              关联引用
            </TabsTrigger>
            <TabsTrigger value="comments" className="text-xs">
              批注({activePage.unresolvedCommentCount ?? 0})
            </TabsTrigger>
            <TabsTrigger value="permissions" className="text-xs">
              权限
            </TabsTrigger>
            {activePage.mandatoryReadFlag === 1 ? (
              <TabsTrigger value="mandatory" className="text-xs">
                必读统计
              </TabsTrigger>
            ) : null}
          </TabsList>

          {/* 1. 双向链接 Backlinks Tab */}
          <TabsContent value="backlinks" className="min-h-0 flex-1 overflow-y-auto p-3">
            <div className="space-y-4">
              <div className="space-y-2">
                <div className="flex items-center justify-between text-xs font-semibold text-foreground">
                  <span>反向链接 · 引用了本文 ({activePage.backlinks?.length ?? 0})</span>
                </div>
                {(activePage.backlinks ?? []).length === 0 ? (
                  <div className="rounded-[8px] border border-dashed border-border p-3 text-center text-xs text-muted-foreground">
                    暂无可读文档引用本文
                  </div>
                ) : (
                  <div className="space-y-1.5">
                    {(activePage.backlinks ?? []).map((link) => (
                      <button
                        key={`back-${link.pageId}`}
                        type="button"
                        onClick={() => handleNavigatePage(link.pageId, link.spaceId)}
                        className="flex w-full cursor-pointer items-center justify-between gap-2 rounded-[8px] border border-border bg-background p-2.5 text-left transition-colors hover:border-primary/40 hover:bg-muted/40"
                      >
                        <div className="min-w-0">
                          <div className="truncate text-xs font-medium text-foreground">
                            {link.title}
                          </div>
                          <div className="truncate text-[11px] text-muted-foreground">
                            {link.spaceName || `空间#${link.spaceId}`}
                          </div>
                        </div>
                        <IconArrowRight className="size-3.5 shrink-0 text-muted-foreground" stroke={1.75} />
                      </button>
                    ))}
                  </div>
                )}
              </div>

              <div className="space-y-2">
                <div className="text-xs font-semibold text-foreground">
                  正向引用 · 本文引用了 ({activePage.outboundLinks?.length ?? 0})
                </div>
                {(activePage.outboundLinks ?? []).length === 0 ? (
                  <div className="rounded-[8px] border border-dashed border-border p-3 text-center text-xs text-muted-foreground">
                    在编辑正文时输入 [[ 可插入双向文档引用
                  </div>
                ) : (
                  <div className="space-y-1.5">
                    {(activePage.outboundLinks ?? []).map((link) => (
                      <button
                        key={`out-${link.pageId}`}
                        type="button"
                        onClick={() => handleNavigatePage(link.pageId, link.spaceId)}
                        className="flex w-full cursor-pointer items-center justify-between gap-2 rounded-[8px] border border-border bg-background p-2.5 text-left transition-colors hover:border-primary/40 hover:bg-muted/40"
                      >
                        <div className="min-w-0">
                          <div className="truncate text-xs font-medium text-foreground">
                            {link.linkLabel || link.title}
                          </div>
                          <div className="truncate text-[11px] text-muted-foreground">
                            {link.spaceName || `空间#${link.spaceId}`}
                          </div>
                        </div>
                        <IconArrowRight className="size-3.5 shrink-0 text-muted-foreground" stroke={1.75} />
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </div>
          </TabsContent>

          {/* 2. 划词批注讨论串 Tab */}
          <TabsContent value="comments" className="min-h-0 flex-1 overflow-y-auto p-3">
            <div className="space-y-3">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-1">
                  <Button
                    size="xs"
                    variant={commentFilterResolved === 'open' ? 'default' : 'outline'}
                    onClick={() => setCommentFilterResolved('open')}
                  >
                    未解决
                  </Button>
                  <Button
                    size="xs"
                    variant={commentFilterResolved === 'all' ? 'default' : 'outline'}
                    onClick={() => setCommentFilterResolved('all')}
                  >
                    全部 ({activePage.comments?.length ?? 0})
                  </Button>
                </div>
                <span className="text-[11px] text-muted-foreground">阅读态划词可快捷锚定引用</span>
              </div>

              {canCommentPage ? (
                <Card>
                  <CardContent className="space-y-2 p-2.5">
                    {commentQuote ? (
                      <div className="flex items-start justify-between gap-1.5 rounded bg-amber-50/70 px-2 py-1.5 text-[11px] text-amber-900">
                        <span className="line-clamp-2 italic">“{commentQuote}”</span>
                        <button
                          type="button"
                          className="shrink-0 cursor-pointer"
                          onClick={() => setCommentQuote('')}
                        >
                          <IconX className="size-3" stroke={1.75} />
                        </button>
                      </div>
                    ) : null}
                    <Textarea
                      rows={2}
                      value={commentBody}
                      onChange={(e) => setCommentBody(e.target.value)}
                      placeholder="输入批注意见或修订建议…"
                      className="text-xs"
                    />
                    <div className="space-y-1">
                      <span className="text-[11px] text-muted-foreground">@提及成员（选填）</span>
                      <UnifiedOrgPicker
                        mode="user"
                        multiple
                        value={commentMentions}
                        placeholder="选择需要通知的成员…"
                        onChange={(val) => {
                          const ids = Array.isArray(val) ? val : val ? [val] : [];
                          setCommentMentions(ids);
                        }}
                      />
                    </div>
                    <div className="flex justify-end">
                      <Button
                        size="xs"
                        disabled={actionMutation.isPending || !commentBody.trim()}
                        onClick={handleCreateComment}
                      >
                        <IconSend className="size-3.5" stroke={1.75} />
                        发表批注
                      </Button>
                    </div>
                  </CardContent>
                </Card>
              ) : (
                <div className="rounded-[8px] border border-dashed border-border p-2.5 text-center text-[11px] text-muted-foreground">
                  当前权限为只读，无法发表批注
                </div>
              )}

              {visibleComments.length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">暂无批注讨论</div>
              ) : (
                <div className="space-y-2.5">
                  {visibleComments.map((comment: KbPageCommentVO) => (
                    <Card key={comment.commentId}>
                      <CardContent className="space-y-2 p-3">
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-1.5">
                            <span className="text-xs font-semibold text-foreground">
                              {comment.authorName || `#${comment.authorId}`}
                            </span>
                            {comment.resolvedFlag === 1 ? (
                              <Badge tone="success">已解决</Badge>
                            ) : (
                              <Badge tone="warning">讨论中</Badge>
                            )}
                          </div>
                          <span className="font-mono text-[10px] text-muted-foreground">
                            {comment.createTime || ''}
                          </span>
                        </div>

                        {comment.quoteText ? (
                          <div className="rounded border-l-2 border-primary/60 bg-muted/40 px-2 py-1 text-[11px] italic text-muted-foreground">
                            “{comment.quoteText}”
                          </div>
                        ) : null}

                        <div className="whitespace-pre-wrap text-xs leading-relaxed text-foreground">
                          {comment.content}
                        </div>

                        {/* 子回复列表 */}
                        {comment.replies && comment.replies.length > 0 ? (
                          <div className="space-y-1.5 border-t border-border/60 pt-2">
                            {comment.replies.map((reply) => (
                              <div
                                key={reply.commentId}
                                className="rounded-[6px] bg-muted/40 px-2.5 py-1.5 text-xs"
                              >
                                <div className="flex items-center justify-between text-[11px]">
                                  <span className="font-medium text-foreground">
                                    {reply.authorName || `#${reply.authorId}`}
                                  </span>
                                  <span className="font-mono text-[10px] text-muted-foreground">
                                    {reply.createTime || ''}
                                  </span>
                                </div>
                                <div className="mt-0.5 text-foreground/90">{reply.content}</div>
                              </div>
                            ))}
                          </div>
                        ) : null}

                        {/* 操作按钮 */}
                        {canCommentPage ? (
                          <div className="flex flex-wrap items-center gap-1 pt-1">
                            <Button
                              size="xs"
                              variant="ghost"
                              onClick={() => {
                                setReplyingCommentId(
                                  replyingCommentId === comment.commentId ? null : comment.commentId,
                                );
                                setReplyDraft('');
                              }}
                            >
                              <IconCornerDownRight className="size-3.5" stroke={1.75} />
                              回复
                            </Button>
                            {comment.resolvedFlag === 1 ? (
                              <Button
                                size="xs"
                                variant="ghost"
                                onClick={() =>
                                  actionMutation.mutate(
                                    () => oaKbSpaceApi.reopenComment(activePage.pageId, comment.commentId),
                                    {
                                      onSuccess: () => {
                                        toast.success('已重开批注');
                                        invalidateWorkspace(activePage.spaceId, activePage.pageId);
                                      },
                                    },
                                  )
                                }
                              >
                                <IconRotateClockwise className="size-3.5" stroke={1.75} />
                                重开
                              </Button>
                            ) : (
                              <Button
                                size="xs"
                                variant="ghost"
                                onClick={() =>
                                  actionMutation.mutate(
                                    () => oaKbSpaceApi.resolveComment(activePage.pageId, comment.commentId),
                                    {
                                      onSuccess: () => {
                                        toast.success('批注已标记解决');
                                        invalidateWorkspace(activePage.spaceId, activePage.pageId);
                                      },
                                    },
                                  )
                                }
                              >
                                <IconCheck className="size-3.5 text-emerald-600" stroke={1.75} />
                                标为已解决
                              </Button>
                            )}
                            <Button
                              size="xs"
                              variant="ghost"
                              onClick={() =>
                                actionMutation.mutate(
                                  () => oaKbSpaceApi.deleteComment(activePage.pageId, comment.commentId),
                                  {
                                    onSuccess: () => {
                                      toast.success('批注已删除');
                                      invalidateWorkspace(activePage.spaceId, activePage.pageId);
                                    },
                                  },
                                )
                              }
                            >
                              <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                            </Button>
                          </div>
                        ) : null}

                        {replyingCommentId === comment.commentId ? (
                          <div className="space-y-1.5 pt-1">
                            <Textarea
                              rows={2}
                              value={replyDraft}
                              onChange={(e) => setReplyDraft(e.target.value)}
                              placeholder="输入回复内容…"
                              className="text-xs"
                            />
                            <div className="flex justify-end gap-1">
                              <Button
                                size="xs"
                                variant="ghost"
                                onClick={() => setReplyingCommentId(null)}
                              >
                                取消
                              </Button>
                              <Button
                                size="xs"
                                disabled={actionMutation.isPending || !replyDraft.trim()}
                                onClick={() => handleReplyComment(comment.commentId)}
                              >
                                发送回复
                              </Button>
                            </div>
                          </div>
                        ) : null}
                      </CardContent>
                    </Card>
                  ))}
                </div>
              )}
            </div>
          </TabsContent>

          {/* 3. 页面级继承/覆写权限 Tab */}
          <TabsContent value="permissions" className="min-h-0 flex-1 overflow-y-auto p-3">
            <div className="space-y-3">
              <div className="space-y-1.5">
                <label className="text-xs font-semibold text-foreground">页面权限模式</label>
                <Select
                  value={permModeDraft}
                  disabled={!canAdminPage}
                  onValueChange={(v) => setPermModeDraft(String(v) as KbPermissionMode)}
                >
                  <SelectTrigger className="h-8 text-xs">
                    <SelectValue />
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="INHERIT">INHERIT · 继承父页面/空间权限</SelectItem>
                    <SelectItem value="CUSTOM">CUSTOM · 独立覆写（仅授权对象可见）</SelectItem>
                  </SelectContent>
                </Select>
                <p className="text-[11px] text-muted-foreground">
                  切为 CUSTOM 后，仅下方显式授权对象可访问；显式设置「拒绝访问」优先于一切部门/角色授权。
                </p>
              </div>

              {canAdminPage ? (
                <Card>
                  <CardContent className="space-y-2 p-2.5">
                    <div className="text-xs font-medium text-foreground">添加权限规则</div>
                    <div className="grid grid-cols-2 gap-1.5">
                      <Select
                        value={newPermSubjectType}
                        onValueChange={(v) => {
                          setNewPermSubjectType(String(v) as KbSubjectType);
                          setNewPermSubjectIds([]);
                          setNewPermSubjectItems([]);
                        }}
                      >
                        <SelectTrigger className="h-8 text-xs">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="USER">用户</SelectItem>
                          <SelectItem value="DEPT">部门</SelectItem>
                          <SelectItem value="ROLE">角色</SelectItem>
                        </SelectContent>
                      </Select>
                      <Select
                        value={newPermRoleLevel}
                        onValueChange={(v) => setNewPermRoleLevel(String(v) as KbRoleLevel)}
                      >
                        <SelectTrigger className="h-8 text-xs">
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          <SelectItem value="VIEWER">只读</SelectItem>
                          <SelectItem value="COMMENTER">可批注</SelectItem>
                          <SelectItem value="EDITOR">可编辑</SelectItem>
                          <SelectItem value="ADMIN">管理员</SelectItem>
                          <SelectItem value="NO_ACCESS">拒绝访问</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>
                    <UnifiedOrgPicker
                      mode={
                        newPermSubjectType === 'DEPT'
                          ? 'dept'
                          : newPermSubjectType === 'ROLE'
                            ? 'role'
                            : 'user'
                      }
                      multiple
                      value={newPermSubjectIds}
                      onChange={(val, items) => {
                        const ids = Array.isArray(val) ? val : val ? [val] : [];
                        setNewPermSubjectIds(ids);
                        setNewPermSubjectItems(items);
                      }}
                    />
                    <Button
                      size="xs"
                      variant="outline"
                      className="w-full"
                      onClick={() =>
                        handleAddPermissionEntry(
                          'page',
                          newPermSubjectType,
                          newPermSubjectIds,
                          newPermSubjectItems,
                          newPermRoleLevel,
                        )
                      }
                    >
                      <IconPlus className="size-3.5" stroke={1.75} />
                      加入规则列表
                    </Button>
                  </CardContent>
                </Card>
              ) : null}

              <div className="space-y-1.5">
                <div className="text-xs font-semibold text-foreground">
                  已配置规则 ({permEntriesDraft.length})
                </div>
                {permEntriesDraft.length === 0 ? (
                  <div className="rounded-[8px] border border-dashed border-border p-3 text-center text-xs text-muted-foreground">
                    暂无页面级覆写规则
                  </div>
                ) : (
                  permEntriesDraft.map((entry) => (
                    <div
                      key={`${entry.subjectType}-${entry.subjectId}`}
                      className="flex items-center justify-between gap-2 rounded-[7px] border border-border bg-background px-2.5 py-1.5 text-xs"
                    >
                      <div className="min-w-0 truncate">
                        <Badge tone="neutral" className="mr-1.5">
                          {SUBJECT_TYPE_LABELS[entry.subjectType]}
                        </Badge>
                        <span className="font-medium text-foreground">
                          {entry.subjectName || `#${entry.subjectId}`}
                        </span>
                      </div>
                      <div className="flex shrink-0 items-center gap-1">
                        <Badge tone={ROLE_TONES[entry.roleLevel]}>{ROLE_LABELS[entry.roleLevel]}</Badge>
                        {canAdminPage ? (
                          <button
                            type="button"
                            className="cursor-pointer text-muted-foreground hover:text-destructive"
                            onClick={() =>
                              setPermEntriesDraft((prev) =>
                                prev.filter(
                                  (item) =>
                                    !(
                                      item.subjectType === entry.subjectType &&
                                      item.subjectId === entry.subjectId
                                    ),
                                ),
                              )
                            }
                          >
                            <IconTrash className="size-3.5" stroke={1.75} />
                          </button>
                        ) : null}
                      </div>
                    </div>
                  ))
                )}
              </div>

              {canAdminPage ? (
                <Button
                  size="sm"
                  className="w-full"
                  disabled={actionMutation.isPending}
                  onClick={() =>
                    actionMutation.mutate(
                      () =>
                        oaKbSpaceApi.savePagePermissions(activePage.pageId, {
                          permissionMode: permModeDraft,
                          permissions: permEntriesDraft,
                        }),
                      {
                        onSuccess: () => {
                          toast.success('页面权限配置已保存生效');
                          invalidateWorkspace(activePage.spaceId, activePage.pageId);
                        },
                      },
                    )
                  }
                >
                  保存页面权限
                </Button>
              ) : null}
            </div>
          </TabsContent>

          {/* 4. 必读签收进度统计与催办 Tab */}
          {activePage.mandatoryReadFlag === 1 ? (
            <TabsContent value="mandatory" className="min-h-0 flex-1 overflow-y-auto p-3">
              {mandatoryStatsQuery.isLoading ? (
                <div className="py-6 text-center text-xs text-muted-foreground">加载签收统计…</div>
              ) : mandatoryStatsQuery.isError ? (
                <Alert variant="info">
                  <AlertTitle>权限说明</AlertTitle>
                  <AlertDescription>
                    仅具备必读签收管理权限（oa:kb-page:mandatory）的人员可查看完整签收台账与发起催办。
                  </AlertDescription>
                </Alert>
              ) : mandatoryStatsQuery.data ? (
                <div className="space-y-3">
                  <Card>
                    <CardContent className="space-y-2.5 p-3">
                      <Progress
                        value={Number(mandatoryStatsQuery.data.ackRatePercent ?? 0)}
                        max={100}
                        tone={
                          Number(mandatoryStatsQuery.data.ackRatePercent ?? 0) >= 100
                            ? 'success'
                            : 'warning'
                        }
                        showLabel
                        label={`V${mandatoryStatsQuery.data.pageVersionNo} 签收完成率`}
                      />
                      <div className="grid grid-cols-3 gap-2 text-center">
                        <div className="rounded bg-muted/40 p-2">
                          <div className="text-[11px] text-muted-foreground">应签人数</div>
                          <div className="text-sm font-semibold tabular-nums">
                            {mandatoryStatsQuery.data.totalCount}
                          </div>
                        </div>
                        <div className="rounded bg-emerald-50/70 p-2">
                          <div className="text-[11px] text-emerald-700">已签收</div>
                          <div className="text-sm font-semibold tabular-nums text-emerald-700">
                            {mandatoryStatsQuery.data.ackCount}
                          </div>
                        </div>
                        <div className="rounded bg-amber-50/70 p-2">
                          <div className="text-[11px] text-amber-700">未签收</div>
                          <div className="text-sm font-semibold tabular-nums text-amber-700">
                            {mandatoryStatsQuery.data.pendingCount}
                          </div>
                        </div>
                      </div>
                    </CardContent>
                  </Card>

                  {mandatoryStatsQuery.data.pendingCount > 0 && canEditPage ? (
                    <Card>
                      <CardContent className="space-y-2 p-2.5">
                        <Input
                          value={remindRemark}
                          onChange={(e) => setRemindRemark(e.target.value)}
                          placeholder="催办附言（选填，例如：请本周五前完成）"
                          className="h-8 text-xs"
                        />
                        <Button
                          size="xs"
                          className="w-full"
                          disabled={actionMutation.isPending}
                          onClick={() =>
                            actionMutation.mutate(
                              () =>
                                oaKbSpaceApi.remindMandatoryUnread(activePage.pageId, {
                                  remark: remindRemark.trim() || undefined,
                                }),
                              {
                                onSuccess: (res) => {
                                  const data = res as { remindedCount: number };
                                  toast.success(`已向 ${data.remindedCount} 位未读人员发送催办通知`);
                                  setRemindRemark('');
                                  invalidateWorkspace(activePage.spaceId, activePage.pageId);
                                },
                              },
                            )
                          }
                        >
                          <IconBell className="size-3.5" stroke={1.75} />
                          一键催办全部未读 ({mandatoryStatsQuery.data.pendingCount})
                        </Button>
                      </CardContent>
                    </Card>
                  ) : null}

                  <div className="space-y-1.5">
                    <div className="text-xs font-semibold text-foreground">
                      未签收名单 ({mandatoryStatsQuery.data.pendingList.length})
                    </div>
                    {mandatoryStatsQuery.data.pendingList.length === 0 ? (
                      <div className="rounded bg-emerald-50/60 p-2.5 text-center text-xs text-emerald-700">
                        目标范围内全员均已签收
                      </div>
                    ) : (
                      <div className="max-h-44 space-y-1 overflow-y-auto">
                        {mandatoryStatsQuery.data.pendingList.map((u) => (
                          <div
                            key={u.userId}
                            className="flex items-center justify-between rounded bg-muted/40 px-2.5 py-1.5 text-xs"
                          >
                            <span className="truncate font-medium text-foreground">
                              {u.userName || `#${u.userId}`}
                              {u.deptName ? ` · ${u.deptName}` : ''}
                            </span>
                            <span className="shrink-0 text-[10px] text-muted-foreground">
                              {u.lastRemindTime ? `已催 ${u.lastRemindTime.slice(5, 16)}` : '待签收'}
                            </span>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>

                  <div className="space-y-1.5">
                    <div className="text-xs font-semibold text-foreground">
                      已签收名单 ({mandatoryStatsQuery.data.acknowledgedList.length})
                    </div>
                    <div className="max-h-44 space-y-1 overflow-y-auto">
                      {mandatoryStatsQuery.data.acknowledgedList.length === 0 ? (
                        <div className="text-xs text-muted-foreground">暂无已签收记录</div>
                      ) : (
                        mandatoryStatsQuery.data.acknowledgedList.map((u) => (
                          <div
                            key={u.userId}
                            className="flex items-center justify-between rounded bg-muted/30 px-2.5 py-1.5 text-xs"
                          >
                            <span className="truncate text-foreground">
                              {u.userName || `#${u.userId}`}
                            </span>
                            <span className="shrink-0 font-mono text-[10px] text-muted-foreground">
                              {u.ackTime || ''}
                            </span>
                          </div>
                        ))
                      )}
                    </div>
                  </div>
                </div>
              ) : null}
            </TabsContent>
          ) : null}
        </Tabs>
      </div>
    ) : undefined;

  const [mobileNavOpen, setMobileNavOpen] = React.useState(false);
  const [mobileInspectorOpen, setMobileInspectorOpen] = React.useState(false);
  const isMobile = useBreakpoint() === 'mobile';

  return (
    <div className="flex min-h-0 flex-1 flex-col overflow-hidden">
      {isMobile ? (
        <div className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <div className="flex shrink-0 items-center justify-between gap-2 border-b border-border bg-card px-3 py-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="min-h-9"
              onClick={() => setMobileNavOpen(true)}
            >
              <IconFolder className="mr-1.5 size-4" stroke={1.75} />
              空间与目录
            </Button>
            {rightPane ? (
              <Button
                type="button"
                variant="outline"
                size="sm"
                className="min-h-9"
                onClick={() => setMobileInspectorOpen(true)}
              >
                <IconMessageCircle className="mr-1.5 size-4" stroke={1.75} />
                批注与属性
              </Button>
            ) : null}
          </div>

          <div className="min-h-0 flex-1 overflow-y-auto">
            {centerPane}
          </div>

          <Sheet open={mobileNavOpen} onOpenChange={setMobileNavOpen}>
            <SheetContent side="left" className="flex flex-col p-0">
              <SheetHeader className="px-4 py-3">
                <SheetTitle>知识空间与文档目录</SheetTitle>
              </SheetHeader>
              <div className="min-h-0 flex-1 overflow-hidden">
                {leftPane}
              </div>
            </SheetContent>
          </Sheet>

          {rightPane ? (
            <Sheet open={mobileInspectorOpen} onOpenChange={setMobileInspectorOpen}>
              <SheetContent side="right" className="flex flex-col p-0">
                <SheetHeader className="px-4 py-3">
                  <SheetTitle>文档关联与批注</SheetTitle>
                </SheetHeader>
                <div className="min-h-0 flex-1 overflow-hidden">
                  {rightPane}
                </div>
              </SheetContent>
            </Sheet>
          ) : null}
        </div>
      ) : (
        <ResizableSplit
          left={leftPane}
          center={centerPane}
          right={rightPane}
          defaultLeftWidth={272}
          minLeftWidth={220}
          maxLeftWidth={400}
          defaultRightWidth={340}
          minRightWidth={280}
          maxRightWidth={480}
        />
      )}

      {/* 新建/编辑知识空间弹窗 */}
      <Dialog open={spaceDialogOpen} onOpenChange={setSpaceDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>{editingSpace ? '编辑知识空间设置' : '新建知识空间'}</DialogTitle>
            <DialogDescription>
              按业务域划分知识空间，并配置默认可见范围与成员协作权限
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">空间唯一标识键 *</label>
              <Input
                value={spaceForm.spaceKey}
                disabled={Boolean(editingSpace)}
                onChange={(e) => setSpaceForm((prev) => ({ ...prev, spaceKey: e.target.value }))}
                placeholder="例如：company-policy、rd-specs、cs-faq"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">空间名称 *</label>
              <Input
                value={spaceForm.spaceName}
                onChange={(e) => setSpaceForm((prev) => ({ ...prev, spaceName: e.target.value }))}
                placeholder="例如：公司制度库 / 研发规范 / 客服 FAQ"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">空间可见模式</label>
              <Select
                value={spaceForm.visibilityMode}
                onValueChange={(v) =>
                  setSpaceForm((prev) => ({
                    ...prev,
                    visibilityMode: String(v) as KbVisibilityMode,
                  }))
                }
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="PRIVATE">{VISIBILITY_LABELS.PRIVATE}</SelectItem>
                  <SelectItem value="TENANT_READ">{VISIBILITY_LABELS.TENANT_READ}</SelectItem>
                  <SelectItem value="TENANT_EDIT">{VISIBILITY_LABELS.TENANT_EDIT}</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">空间说明</label>
              <Textarea
                rows={3}
                value={spaceForm.description}
                onChange={(e) =>
                  setSpaceForm((prev) => ({ ...prev, description: e.target.value }))
                }
                placeholder="简要说明本知识空间的沉淀目标与维护规范…"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSpaceDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveSpace} disabled={actionMutation.isPending}>
              {editingSpace ? '保存设置' : '立即创建'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 空间成员权限配置弹窗 */}
      <Dialog open={spaceMemberDialogOpen} onOpenChange={setSpaceMemberDialogOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>空间成员权限配置 · {currentSpace?.spaceName}</DialogTitle>
            <DialogDescription>
              支持按用户、部门、角色授予 5 级权限；显式「拒绝访问」优先于其他授权
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-2">
              <Select
                value={spaceMemberType}
                onValueChange={(v) => {
                  setSpaceMemberType(String(v) as KbSubjectType);
                  setSpaceMemberIds([]);
                  setSpaceMemberItems([]);
                }}
              >
                <SelectTrigger className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="USER">用户</SelectItem>
                  <SelectItem value="DEPT">部门</SelectItem>
                  <SelectItem value="ROLE">角色</SelectItem>
                </SelectContent>
              </Select>
              <Select
                value={spaceMemberRole}
                onValueChange={(v) => setSpaceMemberRole(String(v) as KbRoleLevel)}
              >
                <SelectTrigger className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="VIEWER">只读</SelectItem>
                  <SelectItem value="COMMENTER">可批注</SelectItem>
                  <SelectItem value="EDITOR">可编辑</SelectItem>
                  <SelectItem value="ADMIN">管理员</SelectItem>
                  <SelectItem value="NO_ACCESS">拒绝访问</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="flex items-center gap-2">
              <div className="flex-1">
                <UnifiedOrgPicker
                  mode={
                    spaceMemberType === 'DEPT'
                      ? 'dept'
                      : spaceMemberType === 'ROLE'
                        ? 'role'
                        : 'user'
                  }
                  multiple
                  value={spaceMemberIds}
                  onChange={(val, items) => {
                    const ids = Array.isArray(val) ? val : val ? [val] : [];
                    setSpaceMemberIds(ids);
                    setSpaceMemberItems(items);
                  }}
                />
              </div>
              <Button
                size="sm"
                variant="outline"
                onClick={() =>
                  handleAddPermissionEntry(
                    'space',
                    spaceMemberType,
                    spaceMemberIds,
                    spaceMemberItems,
                    spaceMemberRole,
                  )
                }
              >
                <IconPlus className="size-3.5" stroke={1.75} />
                添加
              </Button>
            </div>

            <div className="max-h-60 space-y-1.5 overflow-y-auto rounded-[8px] border border-border p-2">
              {spaceMembersDraft.length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">
                  暂无显式授权成员
                </div>
              ) : (
                spaceMembersDraft.map((entry) => (
                  <div
                    key={`sm-${entry.subjectType}-${entry.subjectId}`}
                    className="flex items-center justify-between gap-2 rounded bg-muted/40 px-2.5 py-1.5 text-xs"
                  >
                    <div className="truncate">
                      <Badge tone="neutral" className="mr-1.5">
                        {SUBJECT_TYPE_LABELS[entry.subjectType]}
                      </Badge>
                      <span className="font-medium text-foreground">
                        {entry.subjectName || `#${entry.subjectId}`}
                      </span>
                    </div>
                    <div className="flex shrink-0 items-center gap-1.5">
                      <Badge tone={ROLE_TONES[entry.roleLevel]}>{ROLE_LABELS[entry.roleLevel]}</Badge>
                      <button
                        type="button"
                        className="cursor-pointer text-muted-foreground hover:text-destructive"
                        onClick={() =>
                          setSpaceMembersDraft((prev) =>
                            prev.filter(
                              (item) =>
                                !(
                                  item.subjectType === entry.subjectType &&
                                  item.subjectId === entry.subjectId
                                ),
                            ),
                          )
                        }
                      >
                        <IconTrash className="size-3.5" stroke={1.75} />
                      </button>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSpaceMemberDialogOpen(false)}>
              取消
            </Button>
            <Button
              disabled={actionMutation.isPending || !selectedSpaceId}
              onClick={() => {
                if (!selectedSpaceId) return;
                actionMutation.mutate(
                  () => oaKbSpaceApi.saveSpaceMembers(selectedSpaceId, spaceMembersDraft),
                  {
                    onSuccess: () => {
                      toast.success('空间成员权限已保存');
                      setSpaceMemberDialogOpen(false);
                      invalidateWorkspace(selectedSpaceId, selectedPageId);
                    },
                  },
                );
              }}
            >
              保存成员权限
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建文档弹窗 */}
      <Dialog open={createPageDialogOpen} onOpenChange={setCreatePageDialogOpen}>
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>{createPageParentId > 0 ? '新建子文档' : '新建空间文档'}</DialogTitle>
            <DialogDescription>创建后可在右侧工作区使用 Slash 块级编辑器撰写内容</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">文档标题 *</label>
              <Input
                value={createPageTitle}
                onChange={(e) => setCreatePageTitle(e.target.value)}
                placeholder="例如：信息安全管理制度 V2"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">摘要（选填）</label>
              <Input
                value={createPageSummary}
                onChange={(e) => setCreatePageSummary(e.target.value)}
                placeholder="简要概括核心内容"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreatePageDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleCreatePage} disabled={actionMutation.isPending}>
              创建文档
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发布版本与强制必读配置弹窗 */}
      <Dialog open={publishDialogOpen} onOpenChange={setPublishDialogOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>发布知识文档与必读签收设置</DialogTitle>
            <DialogDescription>
              发布将递增文档版本号；开启强制必读后会自动为目标人员生成签收台账并下发待办通知
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="flex items-center justify-between rounded-[8px] border border-border bg-muted/20 px-3 py-2.5">
              <div>
                <div className="text-xs font-semibold text-foreground">设为强制必读制度</div>
                <div className="text-[11px] text-muted-foreground">
                  要求目标员工阅读后点击签收并实时统计签收率
                </div>
              </div>
              <Switch checked={publishMandatory} onCheckedChange={setPublishMandatory} />
            </div>

            {publishMandatory ? (
              <div className="space-y-3 rounded-[8px] border border-amber-200 bg-amber-50/30 p-3">
                <div className="space-y-1">
                  <label className="text-xs font-medium text-muted-foreground">必读目标范围</label>
                  <Select
                    value={publishScopeType}
                    onValueChange={(v) => {
                      setPublishScopeType(String(v) as KbMandatoryScopeType);
                      setPublishScopeIds([]);
                    }}
                  >
                    <SelectTrigger className="h-8 text-xs">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALL">全员必读</SelectItem>
                      <SelectItem value="DEPT">指定部门必读</SelectItem>
                      <SelectItem value="USER">指定人员必读</SelectItem>
                    </SelectContent>
                  </Select>
                </div>

                {publishScopeType !== 'ALL' ? (
                  <div className="space-y-1">
                    <label className="text-xs font-medium text-muted-foreground">
                      {publishScopeType === 'DEPT' ? '选择必读部门 *' : '选择必读人员 *'}
                    </label>
                    <UnifiedOrgPicker
                      mode={publishScopeType === 'DEPT' ? 'dept' : 'user'}
                      multiple
                      value={publishScopeIds}
                      onChange={(val) => {
                        const ids = Array.isArray(val) ? val : val ? [val] : [];
                        setPublishScopeIds(ids);
                      }}
                    />
                  </div>
                ) : null}

                <div className="space-y-1">
                  <label className="text-xs font-medium text-muted-foreground">签收截止时间（选填）</label>
                  <Input
                    type="datetime-local"
                    value={publishDeadline}
                    onChange={(e) => setPublishDeadline(e.target.value)}
                    className="h-8 text-xs"
                  />
                </div>
              </div>
            ) : null}

            <div className="flex flex-wrap items-center gap-4 pt-1 text-xs">
              <label className="flex items-center gap-2">
                <Switch checked={publishCrmSnippet} onCheckedChange={setPublishCrmSnippet} />
                <span>开放至 CRM 客服话术检索</span>
              </label>
              <label className="flex items-center gap-2">
                <Switch
                  checked={publishExternalVisible}
                  onCheckedChange={setPublishExternalVisible}
                />
                <span>允许外部门户可见</span>
              </label>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setPublishDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleConfirmPublish} disabled={actionMutation.isPending}>
              <IconSend className="size-3.5" stroke={1.75} />
              确认发布
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 移动层级弹窗 */}
      <Dialog
        open={Boolean(moveDialogPage)}
        onOpenChange={(open) => {
          if (!open) setMoveDialogPage(null);
        }}
      >
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>移动文档层级 · {moveDialogPage?.title}</DialogTitle>
            <DialogDescription>
              支持无限层级自由调整，服务端自动校验防循环层级并刷新子树路径
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">目标父文档</label>
              <Select
                value={String(moveTargetParentId)}
                onValueChange={(v) => setMoveTargetParentId(Number(v))}
              >
                <SelectTrigger className="h-8 text-xs">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="0">空间根目录（顶级节点）</SelectItem>
                  {flattenedTree
                    .filter(
                      ({ node }) =>
                        moveDialogPage &&
                        node.pageId !== moveDialogPage.pageId &&
                        !(node.treePath || '').includes(`/${moveDialogPage.pageId}/`),
                    )
                    .map(({ node, depth }) => (
                      <SelectItem key={node.pageId} value={String(node.pageId)}>
                        {'　'.repeat(depth)}
                        {node.title}
                      </SelectItem>
                    ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">同级排序号（越小越靠前）</label>
              <Input
                type="number"
                value={moveSortNo}
                onChange={(e) => setMoveSortNo(e.target.value)}
                className="h-8 text-xs"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setMoveDialogPage(null)}>
              取消
            </Button>
            <Button onClick={handleConfirmMove} disabled={actionMutation.isPending}>
              确认移动
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 我的待签必读弹窗 */}
      <Dialog open={todosDialogOpen} onOpenChange={setTodosDialogOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>我的待签收必读制度 ({totalTodos})</DialogTitle>
            <DialogDescription>点击任一制度直接跳转阅读并完成签收确认</DialogDescription>
          </DialogHeader>
          <div className="max-h-80 space-y-2 overflow-y-auto px-5 py-4">
            {(myTodosQuery.data ?? []).length === 0 ? (
              <div className="py-8 text-center text-xs text-muted-foreground">
                暂无待签收的强制必读制度
              </div>
            ) : (
              (myTodosQuery.data ?? []).map((todo) => (
                <button
                  key={`${todo.pageId}-${todo.pageVersionNo}`}
                  type="button"
                  onClick={() => {
                    setTodosDialogOpen(false);
                    handleNavigatePage(todo.pageId, todo.spaceId);
                  }}
                  className="flex w-full cursor-pointer items-center justify-between gap-3 rounded-[8px] border border-border bg-card p-3 text-left hover:border-primary/40 hover:bg-muted/40"
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-1.5">
                      <Badge tone="warning">待签收</Badge>
                      <span className="truncate text-xs font-semibold text-foreground">
                        {todo.title}
                      </span>
                    </div>
                    <div className="mt-1 text-[11px] text-muted-foreground">
                      {todo.spaceName} · V{todo.pageVersionNo}
                      {todo.readDeadline ? ` · 截止 ${todo.readDeadline}` : ''}
                    </div>
                  </div>
                  <IconArrowRight className="size-4 shrink-0 text-muted-foreground" stroke={1.75} />
                </button>
              ))
            )}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTodosDialogOpen(false)}>
              关闭
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除文档确认弹窗 */}
      <ConfirmAlertDialog
        open={Boolean(deleteTargetPage)}
        onOpenChange={(open) => {
          if (!open) setDeleteTargetPage(null);
        }}
        title="确认删除知识文档"
        description={`将删除「${deleteTargetPage?.title ?? ''}」及其全部子文档，并同步清理关联双向引用。`}
        alertTitle="级联删除提醒"
        alertMessage="删除后该文档及其子文档将从空间目录中移除，请确认操作无误。"
        destructive
        confirmLabel="确认删除"
        loading={actionMutation.isPending}
        onConfirm={() => {
          if (!deleteTargetPage) return;
          const target = deleteTargetPage;
          actionMutation.mutate(() => oaKbSpaceApi.deletePage(target.pageId), {
            onSuccess: () => {
              toast.success('文档已删除');
              setDeleteTargetPage(null);
              if (selectedPageId === target.pageId) {
                setSelectedPageId(null);
              }
              invalidateWorkspace(target.spaceId, null);
            },
          });
        }}
      />
    </div>
  );
}

import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useSearchParams } from 'react-router-dom';
import {
  IconArrowBackUp,
  IconBook,
  IconCheck,
  IconEdit,
  IconEye,
  IconFileText,
  IconFolderOpen,
  IconHistory,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconTemplate,
  IconTrash,
  IconUsers,
  IconWorld,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import {
  UnifiedFileUploader,
  type UploadedFileItem,
} from '@/components/patterns/file-uploader/UnifiedFileUploader';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { getStatusMeta, type BadgeTone as OaBadgeTone } from '@/services/oa/common';
import {
  oaKnowledgeApi,
  type KnowledgeDocVO,
  type KnowledgeTemplateVO,
  type KnowledgeVersionVO,
} from '@/services/oa/knowledge';
import { KnowledgeSpaceWorkspace } from './KnowledgeSpaceWorkspace';

type MainTab = 'spaces' | 'reading' | 'manage' | 'templates';
type ManageMode = 'submissions' | 'manage';
type DrawerTab = 'content' | 'versions' | 'external' | 'stats';

const PRESET_CATEGORIES = [
  { value: 'ALL', label: '全部分类' },
  { value: 'POLICY', label: '规章制度' },
  { value: 'SOP', label: '操作手册' },
  { value: 'TECH', label: '技术文档' },
  { value: 'TRAIN', label: '培训资料' },
  { value: 'FAQ', label: '常见问题' },
  { value: 'OTHER', label: '其他文档' },
];

const CATEGORY_LABELS: Record<string, string> = Object.fromEntries(
  PRESET_CATEGORIES.map((c) => [c.value, c.label]),
);

const SCOPE_LABELS: Record<string, string> = {
  ALL: '全员可见',
  DEPT: '指定部门',
  ROLE: '指定角色',
  USER: '指定人员',
};

function toBadgeTone(tone?: OaBadgeTone): BadgeTone {
  if (!tone) return 'neutral';
  return tone === 'brand' ? 'purple' : tone;
}

function upper(s?: string | null): string {
  return (s || '').toUpperCase();
}

function canEditDoc(status?: string | null): boolean {
  const s = upper(status);
  return s === 'DRAFT' || s === 'REJECTED' || s === 'PUBLISHED';
}

function canSubmitDoc(status?: string | null): boolean {
  const s = upper(status);
  return s === 'DRAFT' || s === 'REJECTED';
}

function canRecallDoc(status?: string | null): boolean {
  const s = upper(status);
  return s === 'APPROVING' || s === 'PENDING' || s === 'SUBMITTED';
}

function canDeleteDoc(status?: string | null): boolean {
  const s = upper(status);
  return s === 'DRAFT' || s === 'REJECTED' || s === 'CANCELLED';
}

export default function KnowledgeBasePage() {
  const queryClient = useQueryClient();
  const [searchParams] = useSearchParams();
  const initialSpaceId = React.useMemo(() => {
    const raw = Number(searchParams.get('spaceId'));
    return Number.isFinite(raw) && raw > 0 ? raw : undefined;
  }, [searchParams]);
  const initialPageId = React.useMemo(() => {
    const raw = Number(searchParams.get('pageId'));
    return Number.isFinite(raw) && raw > 0 ? raw : undefined;
  }, [searchParams]);
  const legacyDocId = React.useMemo(() => {
    const raw = Number(searchParams.get('docId'));
    return Number.isFinite(raw) && raw > 0 ? raw : undefined;
  }, [searchParams]);

  const [tab, setTab] = React.useState<MainTab>('spaces');
  const [manageMode, setManageMode] = React.useState<ManageMode>('submissions');
  const [category, setCategory] = React.useState('ALL');
  const [keyword, setKeyword] = React.useState('');
  const [unreadOnly, setUnreadOnly] = React.useState(false);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  // 文档详情抽屉
  const [activeDocId, setActiveDocId] = React.useState<number | null>(null);
  const [drawerTab, setDrawerTab] = React.useState<DrawerTab>('content');
  const [externalPreviewData, setExternalPreviewData] = React.useState<Record<string, unknown> | null>(null);
  const [externalRemark, setExternalRemark] = React.useState('');

  // 文档新建/编辑弹窗
  const [docDialogOpen, setDocDialogOpen] = React.useState(false);
  const [editingDoc, setEditingDoc] = React.useState<KnowledgeDocVO | null>(null);
  const [docForm, setDocForm] = React.useState({
    title: '',
    category: 'POLICY',
    scopeType: 'ALL',
    scopeValue: '',
    summary: '',
    content: '',
    attachmentUrl: '',
  });

  // 模板新建/编辑弹窗
  const [tplDialogOpen, setTplDialogOpen] = React.useState(false);
  const [editingTpl, setEditingTpl] = React.useState<KnowledgeTemplateVO | null>(null);
  const [tplForm, setTplForm] = React.useState({
    templateCode: '',
    templateName: '',
    category: 'SOP',
    summary: '',
    content: '',
    status: 'ACTIVE',
  });

  // 数据查询
  const myListQuery = useQuery({
    queryKey: ['oa-knowledge-my-list', category, keyword, unreadOnly],
    queryFn: () =>
      oaKnowledgeApi.getMyList({
        keyword: keyword.trim() || undefined,
        category: category === 'ALL' ? undefined : category,
        unreadOnly: unreadOnly || undefined,
      }),
    enabled: tab === 'reading',
  });

  const manageParams = React.useMemo(
    () => ({
      pageNum,
      pageSize,
      keyword: keyword.trim() || undefined,
      category: category === 'ALL' ? undefined : category,
    }),
    [pageNum, pageSize, keyword, category],
  );

  const submissionsQuery = useQuery({
    queryKey: ['oa-knowledge-submissions', manageParams],
    queryFn: () => oaKnowledgeApi.getMySubmissions(manageParams),
    enabled: tab === 'manage' && manageMode === 'submissions',
  });

  const manageListQuery = useQuery({
    queryKey: ['oa-knowledge-manage-list', manageParams],
    queryFn: () => oaKnowledgeApi.getManageList(manageParams),
    enabled: tab === 'manage' && manageMode === 'manage',
  });

  const templatesQuery = useQuery({
    queryKey: ['oa-knowledge-templates', manageParams],
    queryFn: () => oaKnowledgeApi.listTemplates(manageParams),
    enabled: tab === 'templates',
  });

  const activeTemplatesQuery = useQuery({
    queryKey: ['oa-knowledge-active-templates'],
    queryFn: () => oaKnowledgeApi.listActiveTemplates(),
  });

  // 详情抽屉相关查询
  const detailQuery = useQuery({
    queryKey: ['oa-knowledge-detail', activeDocId],
    queryFn: () => oaKnowledgeApi.getDetail(activeDocId!),
    enabled: Boolean(activeDocId),
  });

  const versionsQuery = useQuery({
    queryKey: ['oa-knowledge-versions', activeDocId],
    queryFn: () => oaKnowledgeApi.listVersions(activeDocId!),
    enabled: Boolean(activeDocId) && (drawerTab === 'versions' || drawerTab === 'external'),
  });

  const readStatsQuery = useQuery({
    queryKey: ['oa-knowledge-read-stats', activeDocId],
    queryFn: () => oaKnowledgeApi.getReadStats(activeDocId!),
    enabled: Boolean(activeDocId) && drawerTab === 'stats',
  });

  const invalidateAll = React.useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-my-list'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-submissions'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-manage-list'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-templates'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-active-templates'] });
    if (activeDocId) {
      void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-detail', activeDocId] });
      void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-versions', activeDocId] });
      void queryClient.invalidateQueries({ queryKey: ['oa-knowledge-read-stats', activeDocId] });
    }
  }, [queryClient, activeDocId]);

  const actionMutation = useMutation({
    mutationFn: async (fn: () => Promise<unknown>) => fn(),
    onSuccess: () => invalidateAll(),
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const openDocDetail = (doc: KnowledgeDocVO) => {
    setActiveDocId(doc.documentId);
    setDrawerTab('content');
    setExternalPreviewData(null);
    setExternalRemark('');
  };

  const openDocEditor = (doc?: KnowledgeDocVO) => {
    if (doc) {
      setEditingDoc(doc);
      setDocForm({
        title: doc.title || '',
        category: doc.category || 'POLICY',
        scopeType: doc.scopeType || 'ALL',
        scopeValue: doc.scopeValue || '',
        summary: doc.summary || '',
        content: doc.content || '',
        attachmentUrl: doc.attachmentUrl || '',
      });
    } else {
      setEditingDoc(null);
      setDocForm({
        title: '',
        category: category === 'ALL' ? 'POLICY' : category,
        scopeType: 'ALL',
        scopeValue: '',
        summary: '',
        content: '',
        attachmentUrl: '',
      });
    }
    setDocDialogOpen(true);
  };

  const handleApplyTemplate = (tpl: KnowledgeTemplateVO) => {
    actionMutation.mutate(() => oaKnowledgeApi.useTemplate(tpl.id), {
      onSuccess: (renderedContent) => {
        setEditingDoc(null);
        setDocForm({
          title: `${tpl.templateName} - 新文档`,
          category: tpl.category || 'SOP',
          scopeType: 'ALL',
          scopeValue: '',
          summary: tpl.summary || '',
          content: typeof renderedContent === 'string' && renderedContent.trim() ? renderedContent : tpl.content || '',
          attachmentUrl: '',
        });
        setDocDialogOpen(true);
        toast.success(`已套用模板「${tpl.templateName}」`);
      },
    });
  };

  const handleSaveDoc = () => {
    if (!docForm.title.trim()) {
      toast.warning('请输入文档标题');
      return;
    }
    if (!docForm.content.trim()) {
      toast.warning('请输入正文内容');
      return;
    }
    const payload: Partial<KnowledgeDocVO> = {
      ...(editingDoc ? { documentId: editingDoc.documentId, version: editingDoc.version } : {}),
      title: docForm.title.trim(),
      category: docForm.category,
      scopeType: docForm.scopeType,
      scopeValue: docForm.scopeValue.trim() || undefined,
      summary: docForm.summary.trim() || undefined,
      content: docForm.content,
      attachmentUrl: docForm.attachmentUrl.trim() || undefined,
    };
    actionMutation.mutate(
      () => (editingDoc ? oaKnowledgeApi.update(payload) : oaKnowledgeApi.create(payload)),
      {
        onSuccess: () => {
          toast.success(editingDoc ? '文档已更新' : '文档草稿已保存');
          setDocDialogOpen(false);
        },
      },
    );
  };

  const openTplEditor = (tpl?: KnowledgeTemplateVO) => {
    if (tpl) {
      setEditingTpl(tpl);
      setTplForm({
        templateCode: tpl.templateCode || '',
        templateName: tpl.templateName || '',
        category: tpl.category || 'SOP',
        summary: tpl.summary || '',
        content: tpl.content || '',
        status: tpl.status || 'ACTIVE',
      });
    } else {
      setEditingTpl(null);
      setTplForm({
        templateCode: '',
        templateName: '',
        category: 'SOP',
        summary: '',
        content: '',
        status: 'ACTIVE',
      });
    }
    setTplDialogOpen(true);
  };

  const handleSaveTpl = () => {
    if (!tplForm.templateName.trim()) {
      toast.warning('请输入模板名称');
      return;
    }
    const payload: Partial<KnowledgeTemplateVO> = {
      ...(editingTpl ? { id: editingTpl.id, version: editingTpl.version } : {}),
      templateCode: tplForm.templateCode.trim() || undefined,
      templateName: tplForm.templateName.trim(),
      category: tplForm.category,
      summary: tplForm.summary.trim() || undefined,
      content: tplForm.content,
      status: tplForm.status,
    };
    actionMutation.mutate(
      () => (editingTpl ? oaKnowledgeApi.updateTemplate(payload) : oaKnowledgeApi.createTemplate(payload)),
      {
        onSuccess: () => {
          toast.success(editingTpl ? '模板已更新' : '模板已创建');
          setTplDialogOpen(false);
        },
      },
    );
  };

  const readingDocs = myListQuery.data ?? [];
  const unreadCount = React.useMemo(
    () => readingDocs.filter((doc) => doc.isRead === false).length,
    [readingDocs],
  );

  // 动态合并后端出现的分类
  const categoryOptions = React.useMemo(() => {
    const map = new Map<string, string>(PRESET_CATEGORIES.map((c) => [c.value, c.label]));
    for (const d of readingDocs) {
      if (d.category && !map.has(d.category)) {
        map.set(d.category, d.category);
      }
    }
    return Array.from(map.entries()).map(([value, label]) => ({ value, label }));
  }, [readingDocs]);

  // 列定义：知识阅读
  const readingColumns: DataTableColumn<KnowledgeDocVO>[] = [
    {
      key: 'title',
      title: '文档标题 / 摘要',
      render: (row) => (
        <div className="min-w-0">
          <div className="flex items-center gap-1.5">
            {row.isRead === false ? <Badge tone="warning">未读</Badge> : null}
            <span className="truncate font-medium text-foreground">{row.title}</span>
            {row.externalVisibleFlag === 1 ? <Badge tone="info">门户公开</Badge> : null}
          </div>
          {row.summary ? (
            <div className="mt-0.5 line-clamp-1 text-xs text-muted-foreground">{row.summary}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'category',
      title: '分类',
      width: 110,
      render: (row) => (
        <Badge tone="neutral">{CATEGORY_LABELS[row.category || ''] || row.category || '-'}</Badge>
      ),
    },
    {
      key: 'submitter',
      title: '发布人 / 部门',
      width: 150,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.submitterName || '-'}</div>
          <div className="text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'publishTime',
      title: '发布时间',
      width: 155,
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">{row.publishTime || row.submitTime || '-'}</span>
      ),
    },
    {
      key: 'readCount',
      title: '阅读数',
      width: 84,
      align: 'right',
      render: (row) => <span className="text-xs tabular-nums text-muted-foreground">{row.readCount ?? 0}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 155,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="outline" onClick={() => openDocDetail(row)}>
            <IconEye className="size-3.5" stroke={1.75} />
            阅读
          </Button>
          {row.isRead === false ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                actionMutation.mutate(() => oaKnowledgeApi.markRead(row.documentId), {
                  onSuccess: () => toast.success('已标记为已读'),
                })
              }
            >
              <IconCheck className="size-3.5" stroke={1.75} />
              标已读
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  // 列定义：投稿与管理
  const manageColumns: DataTableColumn<KnowledgeDocVO>[] = [
    {
      key: 'title',
      title: '文档标题',
      render: (row) => (
        <div className="min-w-0">
          <div className="flex items-center gap-1.5">
            <span className="truncate font-medium text-foreground">{row.title}</span>
            {row.externalVisibleFlag === 1 ? <Badge tone="info">已发布门户</Badge> : null}
          </div>
          <div className="truncate text-xs text-muted-foreground">
            {CATEGORY_LABELS[row.category || ''] || row.category || '-'} · 范围：{SCOPE_LABELS[row.scopeType || ''] || row.scopeType || '全员'}
          </div>
        </div>
      ),
    },
    {
      key: 'submitter',
      title: '投稿人',
      width: 130,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.submitterName || '-'}</div>
          <div className="text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'time',
      title: '提交 / 发布时间',
      width: 155,
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">{row.publishTime || row.submitTime || '-'}</span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 230,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => openDocDetail(row)}>
            <IconEye className="size-3.5" stroke={1.75} />
          </Button>
          {canEditDoc(row.status) ? (
            <Button size="xs" variant="ghost" onClick={() => openDocEditor(row)}>
              <IconEdit className="size-3.5" stroke={1.75} />
            </Button>
          ) : null}
          {canSubmitDoc(row.status) ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() =>
                actionMutation.mutate(() => oaKnowledgeApi.submit(row.documentId), {
                  onSuccess: () => toast.success('文档已提交发布审批'),
                })
              }
            >
              <IconSend className="size-3.5" stroke={1.75} />
              提交
            </Button>
          ) : null}
          {canRecallDoc(row.status) ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() =>
                actionMutation.mutate(() => oaKnowledgeApi.recall(row.documentId), {
                  onSuccess: () => toast.success('已撤回文档投稿'),
                })
              }
            >
              <IconArrowBackUp className="size-3.5" stroke={1.75} />
              撤回
            </Button>
          ) : null}
          {canDeleteDoc(row.status) ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                actionMutation.mutate(() => oaKnowledgeApi.remove(row.documentId), {
                  onSuccess: () => toast.success('文档已删除'),
                })
              }
            >
              <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  // 列定义：文档模板
  const templateColumns: DataTableColumn<KnowledgeTemplateVO>[] = [
    {
      key: 'templateName',
      title: '模板名称 / 编码',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.templateName}</div>
          <div className="truncate text-xs text-muted-foreground">{row.templateCode || `TPL-${row.id}`}</div>
        </div>
      ),
    },
    {
      key: 'category',
      title: '分类',
      width: 110,
      render: (row) => (
        <Badge tone="neutral">{CATEGORY_LABELS[row.category || ''] || row.category || '-'}</Badge>
      ),
    },
    {
      key: 'summary',
      title: '用途说明',
      render: (row) => <span className="line-clamp-1 text-xs text-muted-foreground">{row.summary || '-'}</span>,
    },
    {
      key: 'usageCount',
      title: '使用次数',
      width: 96,
      align: 'right',
      render: (row) => <span className="text-xs tabular-nums text-muted-foreground">{row.usageCount ?? 0}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 200,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="outline" onClick={() => handleApplyTemplate(row)}>
            <IconFileText className="size-3.5" stroke={1.75} />
            套用新建
          </Button>
          <Button size="xs" variant="ghost" onClick={() => openTplEditor(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            size="xs"
            variant="ghost"
            onClick={() =>
              actionMutation.mutate(() => oaKnowledgeApi.deleteTemplate(row.id), {
                onSuccess: () => toast.success('文档模板已删除'),
              })
            }
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const activeDoc = detailQuery.data;
  const activeManageData = manageMode === 'submissions' ? submissionsQuery.data : manageListQuery.data;
  const activeManageLoading = manageMode === 'submissions' ? submissionsQuery.isLoading : manageListQuery.isLoading;

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-background">
      <PageHeader
        title="企业知识库"
        badge={
          <Badge tone={tab === 'reading' && unreadCount > 0 ? 'warning' : 'info'}>
            {tab === 'spaces'
              ? '现代协作知识空间'
              : tab === 'reading'
                ? `未读 ${unreadCount}`
                : '制度审批与模板库'}
          </Badge>
        }
        actions={
          tab === 'spaces' ? (
            <Button
              size="sm"
              variant="outline"
              onClick={() => void queryClient.invalidateQueries({ queryKey: ['oa-kb-spaces'] })}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新空间
            </Button>
          ) : (
            <>
              {tab === 'templates' ? (
                <Button size="sm" onClick={() => openTplEditor()}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新建模板
                </Button>
              ) : (
                <Button size="sm" onClick={() => openDocEditor()}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  撰写文档
                </Button>
              )}
              <Button size="sm" variant="outline" onClick={invalidateAll}>
                <IconRefresh className="size-3.5" stroke={1.75} />
                刷新
              </Button>
            </>
          )
        }
        filterBar={
          tab === 'spaces' ? undefined : (
          <div className="flex w-full flex-col gap-2 py-0.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="flex flex-wrap items-center gap-2">
                <div className="relative w-64">
                  <IconSearch
                    className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground"
                    stroke={1.75}
                  />
                  <Input
                    value={keyword}
                    onChange={(e) => {
                      setKeyword(e.target.value);
                      setPageNum(1);
                    }}
                    placeholder="搜索标题、摘要、模板名称…"
                    className="pl-8"
                  />
                </div>
                {tab === 'reading' ? (
                  <Button
                    size="sm"
                    variant={unreadOnly ? 'default' : 'outline'}
                    onClick={() => setUnreadOnly((prev) => !prev)}
                  >
                    仅看未读
                  </Button>
                ) : null}
                {tab === 'manage' ? (
                  <div className="flex items-center gap-1">
                    <Button
                      size="sm"
                      variant={manageMode === 'submissions' ? 'default' : 'outline'}
                      onClick={() => {
                        setManageMode('submissions');
                        setPageNum(1);
                      }}
                    >
                      我的投稿
                    </Button>
                    <Button
                      size="sm"
                      variant={manageMode === 'manage' ? 'default' : 'outline'}
                      onClick={() => {
                        setManageMode('manage');
                        setPageNum(1);
                      }}
                    >
                      知识管理库
                    </Button>
                  </div>
                ) : null}
              </div>
              <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
                <IconBook className="size-3.5" stroke={1.75} />
                <span>支持版本回滚、阅读追踪与对外门户发布</span>
              </div>
            </div>

            {/* 分类筛选 Chips */}
            <div className="flex flex-wrap items-center gap-1.5">
              {categoryOptions.map((opt) => {
                const active = category === opt.value;
                return (
                  <button
                    key={opt.value}
                    type="button"
                    onClick={() => {
                      setCategory(opt.value);
                      setPageNum(1);
                    }}
                    className={cn(
                      'inline-flex h-6 cursor-pointer items-center rounded-full border px-2.5 text-xs font-medium transition-colors',
                      active
                        ? 'border-primary bg-primary text-primary-foreground'
                        : 'border-border bg-card text-muted-foreground hover:bg-muted hover:text-foreground',
                    )}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>
          </div>
          )
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => {
          setTab(String(v) as MainTab);
          setPageNum(1);
        }}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="spaces">
            <IconFolderOpen className="size-3.5" stroke={1.75} />
            协作知识空间
          </TabsTrigger>
          <TabsTrigger value="reading">制度文档阅读</TabsTrigger>
          <TabsTrigger value="manage">制度审批与管理</TabsTrigger>
          <TabsTrigger value="templates">文档模板库</TabsTrigger>
        </TabsList>

        <TabsContent value="spaces" className="flex min-h-0 flex-1 flex-col overflow-hidden pt-0">
          <KnowledgeSpaceWorkspace
            initialSpaceId={initialSpaceId}
            initialPageId={initialPageId}
            legacyDocId={legacyDocId}
          />
        </TabsContent>

        <TabsContent value="reading" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={readingColumns}
            data={readingDocs}
            rowKey={(row) => row.documentId}
            loading={myListQuery.isLoading}
            onRowClick={openDocDetail}
            activeRowKey={activeDocId}
            emptyTitle="暂无可读知识文档"
            emptyDescription="切换分类或取消“仅看未读”筛选查看更多企业文档"
          />
        </TabsContent>

        <TabsContent value="manage" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={manageColumns}
            data={activeManageData?.items ?? []}
            rowKey={(row) => row.documentId}
            loading={activeManageLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={activeManageData?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={openDocDetail}
            activeRowKey={activeDocId}
            emptyTitle="暂无投稿或管理文档"
            emptyDescription="点击右上角撰写文档，或从文档模板套用新建"
          />
        </TabsContent>

        <TabsContent value="templates" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={templateColumns}
            data={templatesQuery.data?.items ?? []}
            rowKey={(row) => row.id}
            loading={templatesQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={templatesQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            emptyTitle="暂无文档模板"
            emptyDescription="沉淀标准制度、SOP、复盘报告模板以提升团队撰写效率"
          />
        </TabsContent>
      </Tabs>

      {/* 文档详情抽屉：正文预览 / 版本历史与回滚 / 对外门户发布 / 阅读统计 */}
      <DetailDrawer
        open={Boolean(activeDocId)}
        onOpenChange={(open) => {
          if (!open) setActiveDocId(null);
        }}
        size="xl"
        approvalInstanceId={(activeDoc as { instanceId?: string } | undefined)?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'knowledge'] })}
        title={activeDoc?.title || '知识文档详情'}
        description={
          activeDoc
            ? `${CATEGORY_LABELS[activeDoc.category || ''] || activeDoc.category || '-'} · ${activeDoc.submitterName || '-'} · ${activeDoc.publishTime || activeDoc.submitTime || '-'}`
            : '正在加载…'
        }
        headerExtra={
          activeDoc ? (
            <div className="flex items-center gap-1.5">
              {activeDoc.externalVisibleFlag === 1 ? <Badge tone="info">门户公开</Badge> : null}
              <Badge tone={toBadgeTone(getStatusMeta(activeDoc.status).tone)} dot>
                {getStatusMeta(activeDoc.status).label}
              </Badge>
            </div>
          ) : null
        }
        footer={
          activeDoc ? (
            <>
              <Button
                size="sm"
                variant="outline"
                onClick={() =>
                  actionMutation.mutate(() => oaKnowledgeApi.markRead(activeDoc.documentId), {
                    onSuccess: () => toast.success('已标记为已读'),
                  })
                }
              >
                <IconCheck className="size-3.5" stroke={1.75} />
                标记已读
              </Button>
              {canEditDoc(activeDoc.status) ? (
                <Button size="sm" variant="outline" onClick={() => openDocEditor(activeDoc)}>
                  <IconEdit className="size-3.5" stroke={1.75} />
                  编辑
                </Button>
              ) : null}
              {canSubmitDoc(activeDoc.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    actionMutation.mutate(() => oaKnowledgeApi.submit(activeDoc.documentId), {
                      onSuccess: () => toast.success('已提交发布审批'),
                    })
                  }
                >
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交发布
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {detailQuery.isLoading ? (
          <div className="py-8 text-center text-xs text-muted-foreground">正在加载文档详情…</div>
        ) : activeDoc ? (
          <Tabs
            value={drawerTab}
            onValueChange={(v) => setDrawerTab(String(v) as DrawerTab)}
            className="flex flex-col gap-3"
          >
            <TabsList variant="tray">
              <TabsTrigger value="content">
                <IconFileText className="size-3.5" stroke={1.75} />
                正文预览
              </TabsTrigger>
              <TabsTrigger value="versions">
                <IconHistory className="size-3.5" stroke={1.75} />
                版本历史
              </TabsTrigger>
              <TabsTrigger value="external">
                <IconWorld className="size-3.5" stroke={1.75} />
                门户发布
              </TabsTrigger>
              <TabsTrigger value="stats">
                <IconUsers className="size-3.5" stroke={1.75} />
                阅读统计
              </TabsTrigger>
            </TabsList>

            <TabsContent value="content" className="space-y-3">
              {activeDoc.summary ? (
                <div className="rounded-[6px] border border-border bg-muted/30 p-3 text-xs text-muted-foreground">
                  <div className="mb-1 font-medium text-foreground">摘要</div>
                  <p className="leading-relaxed">{activeDoc.summary}</p>
                </div>
              ) : null}
              <div className="rounded-[8px] border border-border bg-card p-4">
                <div className="whitespace-pre-wrap break-words text-[13px] leading-6 text-foreground">
                  {activeDoc.content || '（暂无正文内容）'}
                </div>
              </div>
              {activeDoc.attachmentUrl ? (
                <div className="flex items-center justify-between rounded-[6px] border border-border bg-muted/30 px-3 py-2 text-xs">
                  <span className="truncate text-muted-foreground">附件链接：{activeDoc.attachmentUrl}</span>
                  <a
                    href={activeDoc.attachmentUrl}
                    target="_blank"
                    rel="noreferrer"
                    className="shrink-0 font-medium text-primary hover:underline"
                  >
                    打开附件
                  </a>
                </div>
              ) : null}
            </TabsContent>

            <TabsContent value="versions" className="space-y-2">
              {versionsQuery.isLoading ? (
                <div className="py-6 text-center text-xs text-muted-foreground">加载版本历史中…</div>
              ) : (versionsQuery.data ?? []).length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">暂无历史版本记录</div>
              ) : (
                (versionsQuery.data ?? []).map((ver: KnowledgeVersionVO) => (
                  <Card key={ver.versionNo}>
                    <CardContent className="flex items-start justify-between gap-3 p-3">
                      <div className="min-w-0 space-y-1">
                        <div className="flex items-center gap-2">
                          <Badge tone="info">V{ver.versionNo}</Badge>
                          <span className="truncate text-xs font-medium text-foreground">
                            {ver.title || activeDoc.title}
                          </span>
                        </div>
                        <div className="text-xs text-muted-foreground">
                          {ver.changeNote || ver.summary || '常规修订'} · {ver.createBy || '-'} · {ver.createTime || '-'}
                        </div>
                      </div>
                      <Button
                        size="xs"
                        variant="outline"
                        disabled={actionMutation.isPending}
                        onClick={() =>
                          actionMutation.mutate(
                            () => oaKnowledgeApi.rollbackVersion(activeDoc.documentId, ver.versionNo),
                            {
                              onSuccess: () => toast.success(`已回滚至版本 V${ver.versionNo}`),
                            },
                          )
                        }
                      >
                        <IconArrowBackUp className="size-3.5" stroke={1.75} />
                        回滚此版
                      </Button>
                    </CardContent>
                  </Card>
                ))
              )}
            </TabsContent>

            <TabsContent value="external" className="space-y-3">
              <Card>
                <CardContent className="space-y-3 p-3.5">
                  <div className="flex items-center justify-between">
                    <div>
                      <div className="text-xs font-semibold text-foreground">对外知识门户状态</div>
                      <div className="text-xs text-muted-foreground">
                        控制当前文档是否在外部客户/访客门户展示
                      </div>
                    </div>
                    <Badge tone={activeDoc.externalVisibleFlag === 1 ? 'success' : 'neutral'} dot>
                      {activeDoc.externalVisibleFlag === 1 ? '已对外公开' : '仅内部可见'}
                    </Badge>
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-medium text-muted-foreground">发布 / 撤回说明</label>
                    <Textarea
                      value={externalRemark}
                      onChange={(e) => setExternalRemark(e.target.value)}
                      placeholder="填写对外发布说明或撤回原因（选填）"
                    />
                  </div>
                  <div className="flex flex-wrap items-center gap-2">
                    <Button
                      size="sm"
                      variant="outline"
                      onClick={() =>
                        actionMutation.mutate(
                          () => oaKnowledgeApi.externalPreview(activeDoc.documentId, activeDoc.externalVersionId),
                          {
                            onSuccess: (res) => {
                              setExternalPreviewData((res as Record<string, unknown>) ?? {});
                              toast.success('已获取门户预览内容');
                            },
                          },
                        )
                      }
                    >
                      门户预览
                    </Button>
                    <Button
                      size="sm"
                      disabled={actionMutation.isPending}
                      onClick={() =>
                        actionMutation.mutate(
                          () =>
                            oaKnowledgeApi.externalPublish(activeDoc.documentId, {
                              versionId: activeDoc.externalVersionId,
                              remark: externalRemark.trim() || undefined,
                            }),
                          {
                            onSuccess: () => toast.success('已发布至外部知识门户'),
                          },
                        )
                      }
                    >
                      <IconWorld className="size-3.5" stroke={1.75} />
                      发布到门户
                    </Button>
                    {activeDoc.externalVisibleFlag === 1 ? (
                      <Button
                        size="sm"
                        variant="destructive"
                        disabled={actionMutation.isPending}
                        onClick={() =>
                          actionMutation.mutate(
                            () =>
                              oaKnowledgeApi.externalWithdraw(activeDoc.documentId, {
                                reason: externalRemark.trim() || '主动撤回对外展示',
                              }),
                            {
                              onSuccess: () => toast.success('已从对外门户撤回'),
                            },
                          )
                        }
                      >
                        撤回公开
                      </Button>
                    ) : null}
                  </div>
                </CardContent>
              </Card>

              {externalPreviewData ? (
                <Card>
                  <CardContent className="space-y-1.5 p-3">
                    <div className="text-xs font-semibold text-foreground">门户预览结果</div>
                    <div className="space-y-1 text-xs text-muted-foreground">
                      {Object.entries(externalPreviewData)
                        .filter(([, v]) => v !== null && v !== undefined)
                        .slice(0, 8)
                        .map(([k, v]) => (
                          <div key={k} className="rounded bg-muted/40 px-2 py-1">
                            <span className="font-medium text-foreground">{k}：</span>
                            <span className="break-all">
                              {typeof v === 'object' ? JSON.stringify(v) : String(v)}
                            </span>
                          </div>
                        ))}
                    </div>
                  </CardContent>
                </Card>
              ) : null}
            </TabsContent>

            <TabsContent value="stats" className="space-y-3">
              {readStatsQuery.isLoading ? (
                <div className="py-6 text-center text-xs text-muted-foreground">加载阅读统计中…</div>
              ) : (
                <>
                  <div className="grid grid-cols-3 gap-2">
                    <Card>
                      <CardContent className="p-3 text-center">
                        <div className="text-xs text-muted-foreground">应读人数</div>
                        <div className="mt-1 text-lg font-semibold tabular-nums text-foreground">
                          {readStatsQuery.data?.expectedCount ?? 0}
                        </div>
                      </CardContent>
                    </Card>
                    <Card>
                      <CardContent className="p-3 text-center">
                        <div className="text-xs text-muted-foreground">已读人数</div>
                        <div className="mt-1 text-lg font-semibold tabular-nums text-primary">
                          {readStatsQuery.data?.readCount ?? 0}
                        </div>
                      </CardContent>
                    </Card>
                    <Card>
                      <CardContent className="p-3 text-center">
                        <div className="text-xs text-muted-foreground">未读人数</div>
                        <div className="mt-1 text-lg font-semibold tabular-nums text-destructive">
                          {readStatsQuery.data?.unreadCount ?? 0}
                        </div>
                      </CardContent>
                    </Card>
                  </div>

                  <div className="grid grid-cols-1 gap-3 md:grid-cols-2">
                    <Card>
                      <CardContent className="space-y-2 p-3">
                        <div className="text-xs font-semibold text-foreground">
                          已读人员 ({readStatsQuery.data?.readUsers?.length ?? 0})
                        </div>
                        <div className="max-h-52 space-y-1 overflow-y-auto">
                          {(readStatsQuery.data?.readUsers ?? []).length === 0 ? (
                            <div className="text-xs text-muted-foreground">暂无已读记录</div>
                          ) : (
                            (readStatsQuery.data?.readUsers ?? []).map((u) => (
                              <div
                                key={u.userId}
                                className="flex items-center justify-between rounded bg-muted/30 px-2 py-1 text-xs"
                              >
                                <span className="text-foreground">
                                  {u.nickName || u.userName || `#${u.userId}`}
                                  {u.deptName ? ` · ${u.deptName}` : ''}
                                </span>
                                <span className="tabular-nums text-muted-foreground">{u.readTime || ''}</span>
                              </div>
                            ))
                          )}
                        </div>
                      </CardContent>
                    </Card>

                    <Card>
                      <CardContent className="space-y-2 p-3">
                        <div className="text-xs font-semibold text-foreground">
                          未读人员 ({readStatsQuery.data?.unreadUsers?.length ?? 0})
                        </div>
                        <div className="max-h-52 space-y-1 overflow-y-auto">
                          {(readStatsQuery.data?.unreadUsers ?? []).length === 0 ? (
                            <div className="text-xs text-muted-foreground">全员均已阅读</div>
                          ) : (
                            (readStatsQuery.data?.unreadUsers ?? []).map((u) => (
                              <div
                                key={u.userId}
                                className="flex items-center justify-between rounded bg-muted/30 px-2 py-1 text-xs"
                              >
                                <span className="text-foreground">{u.nickName || u.userName || `#${u.userId}`}</span>
                                <span className="text-muted-foreground">{u.deptName || '-'}</span>
                              </div>
                            ))
                          )}
                        </div>
                      </CardContent>
                    </Card>
                  </div>
                </>
              )}
            </TabsContent>
          </Tabs>
        ) : null}
      </DetailDrawer>

      {/* 撰写/编辑知识文档弹窗 */}
      <Dialog open={docDialogOpen} onOpenChange={setDocDialogOpen}>
        <DialogContent className="w-[680px]">
          <DialogHeader>
            <DialogTitle>{editingDoc ? '编辑知识文档' : '撰写知识文档'}</DialogTitle>
            <DialogDescription>支持套用标准模板快速编写，保存后可提交审核发布</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            {!editingDoc && (activeTemplatesQuery.data ?? []).length > 0 ? (
              <div className="col-span-2 flex items-center gap-2 rounded-[6px] border border-border bg-muted/30 px-3 py-2">
                <IconTemplate className="size-4 shrink-0 text-muted-foreground" stroke={1.75} />
                <span className="shrink-0 text-xs text-muted-foreground">快速套用模板：</span>
                <div className="flex flex-wrap gap-1.5">
                  {(activeTemplatesQuery.data ?? []).slice(0, 5).map((tpl) => (
                    <Button
                      key={tpl.id}
                      type="button"
                      size="xs"
                      variant="outline"
                      onClick={() => handleApplyTemplate(tpl)}
                    >
                      {tpl.templateName}
                    </Button>
                  ))}
                </div>
              </div>
            ) : null}

            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">文档标题 *</label>
              <Input
                value={docForm.title}
                onChange={(e) => setDocForm((prev) => ({ ...prev, title: e.target.value }))}
                placeholder="请输入清晰明确的文档标题"
              />
            </div>

            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">分类</label>
              <Select
                value={docForm.category}
                onValueChange={(v) => setDocForm((prev) => ({ ...prev, category: String(v ?? 'POLICY') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择分类" />
                </SelectTrigger>
                <SelectContent>
                  {PRESET_CATEGORIES.filter((c) => c.value !== 'ALL').map((c) => (
                    <SelectItem key={c.value} value={c.value}>
                      {c.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">可见范围</label>
              <Select
                value={docForm.scopeType}
                onValueChange={(v) =>
                  setDocForm((prev) => ({
                    ...prev,
                    scopeType: String(v ?? 'ALL'),
                    scopeValue: '',
                  }))
                }
              >
                <SelectTrigger>
                  <SelectValue placeholder="可见范围" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全员可见</SelectItem>
                  <SelectItem value="DEPT">指定部门</SelectItem>
                  <SelectItem value="ROLE">指定角色</SelectItem>
                  <SelectItem value="USER">指定人员</SelectItem>
                </SelectContent>
              </Select>
            </div>

            {docForm.scopeType !== 'ALL' ? (
              <div className="col-span-2 space-y-1">
                <label className="text-xs font-medium text-muted-foreground">
                  {docForm.scopeType === 'DEPT'
                    ? '选择可见部门'
                    : docForm.scopeType === 'ROLE'
                      ? '选择可见角色'
                      : '选择可见人员'}
                </label>
                <UnifiedOrgPicker
                  mode={
                    docForm.scopeType === 'DEPT'
                      ? 'dept'
                      : docForm.scopeType === 'ROLE'
                        ? 'role'
                        : 'user'
                  }
                  multiple
                  placeholder={
                    docForm.scopeType === 'DEPT'
                      ? '搜索并选择可见部门…'
                      : docForm.scopeType === 'ROLE'
                        ? '搜索并选择可见角色…'
                        : '搜索并选择可见人员…'
                  }
                  value={docForm.scopeValue
                    .replace(/[\[\]]/g, '')
                    .split(/[,，\s]+/)
                    .map((s) => Number(s.trim()))
                    .filter((n) => Number.isFinite(n) && n > 0)}
                  onChange={(val) => {
                    const ids = Array.isArray(val) ? val : val ? [val] : [];
                    setDocForm((prev) => ({ ...prev, scopeValue: ids.join(',') }));
                  }}
                />
              </div>
            ) : null}

            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">摘要</label>
              <Input
                value={docForm.summary}
                onChange={(e) => setDocForm((prev) => ({ ...prev, summary: e.target.value }))}
                placeholder="一句话概述文档要点"
              />
            </div>

            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">正文内容 *</label>
              <Textarea
                className="min-h-44"
                value={docForm.content}
                onChange={(e) => setDocForm((prev) => ({ ...prev, content: e.target.value }))}
                placeholder="请输入正文内容…"
              />
            </div>

            <div className="col-span-2 space-y-1.5">
              <label className="text-xs font-medium text-muted-foreground">文档附件（选填）</label>
              <UnifiedFileUploader
                multiple={false}
                maxCount={1}
                bizType="PUBLIC"
                value={
                  docForm.attachmentUrl
                    ? [
                        {
                          fileId:
                            Number(/\/file\/(\d+)\/content/.exec(docForm.attachmentUrl)?.[1]) || 0,
                          fileName:
                            docForm.attachmentUrl.split('/').pop()?.split('?')[0] || '已上传文档附件',
                          url: docForm.attachmentUrl,
                        } satisfies UploadedFileItem,
                      ]
                    : []
                }
                onChange={(files) => {
                  const first = files[0];
                  const nextUrl = first
                    ? first.url || `/api/auth/system/file/${first.fileId}/content`
                    : '';
                  setDocForm((prev) => ({ ...prev, attachmentUrl: nextUrl }));
                }}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDocDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveDoc} disabled={actionMutation.isPending}>
              保存文档
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建/编辑文档模板弹窗 */}
      <Dialog open={tplDialogOpen} onOpenChange={setTplDialogOpen}>
        <DialogContent className="w-[620px]">
          <DialogHeader>
            <DialogTitle>{editingTpl ? '编辑文档模板' : '新建文档模板'}</DialogTitle>
            <DialogDescription>定义可复用的文档结构，便于团队一键套用</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">模板编码</label>
              <Input
                value={tplForm.templateCode}
                onChange={(e) => setTplForm((prev) => ({ ...prev, templateCode: e.target.value }))}
                placeholder="例如：TPL-SOP-01"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">模板名称 *</label>
              <Input
                value={tplForm.templateName}
                onChange={(e) => setTplForm((prev) => ({ ...prev, templateName: e.target.value }))}
                placeholder="例如：标准作业指导书(SOP)"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">分类</label>
              <Select
                value={tplForm.category}
                onValueChange={(v) => setTplForm((prev) => ({ ...prev, category: String(v ?? 'SOP') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择分类" />
                </SelectTrigger>
                <SelectContent>
                  {PRESET_CATEGORIES.filter((c) => c.value !== 'ALL').map((c) => (
                    <SelectItem key={c.value} value={c.value}>
                      {c.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">状态</label>
              <Select
                value={tplForm.status}
                onValueChange={(v) => setTplForm((prev) => ({ ...prev, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ACTIVE">启用</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">用途说明</label>
              <Input
                value={tplForm.summary}
                onChange={(e) => setTplForm((prev) => ({ ...prev, summary: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">模板正文</label>
              <Textarea
                className="min-h-40"
                value={tplForm.content}
                onChange={(e) => setTplForm((prev) => ({ ...prev, content: e.target.value }))}
                placeholder="输入章节框架与填写提示…"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setTplDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveTpl} disabled={actionMutation.isPending}>
              保存模板
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

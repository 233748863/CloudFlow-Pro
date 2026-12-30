import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCheck,
  IconEdit,
  IconPlugConnected,
  IconPlus,
  IconRefresh,
  IconUnlink,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Card } from '@/components/ui/card';
import { Switch } from '@/components/ui/switch';
import { toast } from '@/components/ui/toast';
import { useRouteTab } from '@/hooks/useRouteTab';
import {
  applyImSyncRun,
  executeAdminImBindingAction,
  getAdminImManageIdentityStatus,
  getImBindingPage,
  getImConfigOverview,
  getImSyncList,
  getImSyncReport,
  saveImConfig,
  testImConfig,
  triggerImSyncPreview,
  verifyAdminImManageIdentity,
  type ImBindingEntryVO,
  type ImConfigVO,
  type ImSyncReportVO,
  type ImSyncRunVO,
} from '@/services/system/integration';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

interface ImConfigFormState {
  configId?: number;
  version?: number;
  imType: string;
  corpId: string;
  agentId: string;
  appKey: string;
  appSecret: string;
  token: string;
  aesKey: string;
  callbackUrl: string;
  syncEnabled: boolean;
  syncCron: string;
  loginEnabled: boolean;
  messageEnabled: boolean;
  todoEnabled: boolean;
  status: string;
}

const IM_PLATFORM_LABELS: Record<string, string> = {
  WECOM: '企业微信',
  DINGTALK: '钉钉',
  FEISHU: '飞书',
};

const IM_PLATFORM_FIELD_META: Record<string, {
  corpLabel: string;
  corpPlaceholder: string;
  agentLabel: string;
  agentPlaceholder: string;
  appKeyLabel: string;
  appKeyRequired: boolean;
  appSecretLabel: string;
}> = {
  WECOM: {
    corpLabel: '企业 CorpId *',
    corpPlaceholder: '例如 ww1234567890abcdef',
    agentLabel: '应用 AgentId *',
    agentPlaceholder: '纯数字，如 1000002',
    appKeyLabel: 'AppKey（可选，编辑留空保持不变）',
    appKeyRequired: false,
    appSecretLabel: '应用 Secret *（编辑留空保持不变）',
  },
  DINGTALK: {
    corpLabel: '企业 CorpId *',
    corpPlaceholder: '例如 ding1234567890abcdef',
    agentLabel: '应用 AgentId *',
    agentPlaceholder: '纯数字，如 280000001',
    appKeyLabel: '应用 AppKey *（编辑留空保持不变）',
    appKeyRequired: true,
    appSecretLabel: '应用 AppSecret *（编辑留空保持不变）',
  },
  FEISHU: {
    corpLabel: '企业标识 Tenant Key *',
    corpPlaceholder: '例如 tenant_xxx 或企业标识',
    agentLabel: '应用标识 App ID *',
    agentPlaceholder: '例如 cli_a1b2c3d4e5f6',
    appKeyLabel: '应用 App ID *（编辑留空保持不变）',
    appKeyRequired: true,
    appSecretLabel: '应用 App Secret *（编辑留空保持不变）',
  },
};

const DEFAULT_IM_FORM: ImConfigFormState = {
  imType: 'WECOM',
  corpId: '',
  agentId: '',
  appKey: '',
  appSecret: '',
  token: '',
  aesKey: '',
  callbackUrl: '',
  syncEnabled: false,
  syncCron: '0 0 2 * * ?',
  loginEnabled: false,
  messageEnabled: true,
  todoEnabled: false,
  status: 'DISABLED',
};

export default function ImIntegrationPage({ defaultTab = 'config' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const normalizedDefault = defaultTab === 'configs' ? 'config' : defaultTab === 'syncs' ? 'sync' : defaultTab;
  const [activeTab, setActiveTab] = useRouteTab(normalizedDefault, ['config', 'sync', 'bindings']);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [selectedConfigId, setSelectedConfigId] = React.useState<number | null>(null);

  const [configDialogOpen, setConfigDialogOpen] = React.useState(false);
  const [isEditConfig, setIsEditConfig] = React.useState(false);
  const [configForm, setConfigForm] = React.useState<ImConfigFormState>(DEFAULT_IM_FORM);

  const [syncReport, setSyncReport] = React.useState<ImSyncReportVO | null>(null);

  const [bindingActionTarget, setBindingActionTarget] = React.useState<{
    row: ImBindingEntryVO;
    action: 'unbind' | 'resume';
  } | null>(null);
  const [adminPassword, setAdminPassword] = React.useState('');
  const [adminTotp, setAdminTotp] = React.useState('');

  const configsQuery = useQuery({
    queryKey: ['im', 'configs', pageNum, pageSize],
    queryFn: () => getImConfigOverview({ pageNum, pageSize }),
  });

  const configRows = configsQuery.data?.page?.items ?? configsQuery.data?.items ?? configsQuery.data?.records ?? [];
  const activeConfigId = selectedConfigId ?? configRows[0]?.configId ?? null;

  const syncQuery = useQuery({
    queryKey: ['im', 'syncs', activeConfigId, pageNum, pageSize],
    queryFn: () => getImSyncList({ configId: activeConfigId!, pageNum, pageSize }),
    enabled: activeTab === 'sync' && Boolean(activeConfigId),
  });

  const bindingsQuery = useQuery({
    queryKey: ['im', 'bindings', pageNum, pageSize],
    queryFn: () => getImBindingPage({ pageNum, pageSize }),
    enabled: activeTab === 'bindings',
  });

  const currentFieldMeta = IM_PLATFORM_FIELD_META[configForm.imType] ?? IM_PLATFORM_FIELD_META.WECOM;

  const saveConfigMutation = useMutation({
    mutationFn: () => {
      if (!configForm.corpId.trim() || !configForm.agentId.trim()) {
        throw new Error(`请填写${currentFieldMeta.corpLabel.replace(' *', '')}与${currentFieldMeta.agentLabel.replace(' *', '')}`);
      }
      const effectiveAppKey = configForm.imType === 'FEISHU' && !configForm.appKey.trim() && !isEditConfig
        ? configForm.agentId.trim()
        : configForm.appKey.trim();
      if (!isEditConfig && currentFieldMeta.appKeyRequired && !effectiveAppKey) {
        throw new Error('请填写应用 AppKey / App ID');
      }
      if (!isEditConfig && !configForm.appSecret.trim()) {
        throw new Error('新建配置必须填写应用密钥 AppSecret');
      }
      const makeSecret = (val: string) =>
        val.trim()
          ? { action: 'REPLACE' as const, value: val.trim() }
          : { action: (isEditConfig ? 'KEEP' : 'CLEAR') as 'KEEP' | 'CLEAR' };
      return saveImConfig(
        {
          configId: isEditConfig ? configForm.configId : undefined,
          version: isEditConfig ? (configForm.version ?? 0) : undefined,
          imType: configForm.imType,
          corpId: configForm.corpId.trim(),
          agentId: configForm.agentId.trim(),
          appKey: makeSecret(effectiveAppKey),
          appSecret: makeSecret(configForm.appSecret),
          token: makeSecret(configForm.token),
          aesKey: makeSecret(configForm.aesKey),
          callbackUrl: isEditConfig ? (configForm.callbackUrl.trim() || undefined) : undefined,
          syncEnabled: configForm.syncEnabled,
          syncCron: configForm.syncEnabled ? (configForm.syncCron.trim() || undefined) : undefined,
          loginEnabled: isEditConfig ? configForm.loginEnabled : false,
          messageEnabled: configForm.messageEnabled,
          todoEnabled: isEditConfig ? configForm.todoEnabled : false,
          status: isEditConfig ? configForm.status : 'DISABLED',
        },
        isEditConfig,
      );
    },
    onSuccess: async () => {
      toast.success(isEditConfig ? 'IM 配置已更新' : 'IM 配置已创建');
      setConfigDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['im'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存 IM 配置失败')),
  });

  const testMutation = useMutation({
    mutationFn: (row: ImConfigVO) => testImConfig(row.configId, row.version ?? 0),
    onSuccess: (res) => {
      if (res.successful === false || res.success === false) {
        toast.error(res.message || '连接检测未通过');
      } else {
        toast.success(res.message || '企业通信连接检测通过');
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '连接测试失败')),
  });

  const syncPreviewMutation = useMutation({
    mutationFn: (row: ImConfigVO) => triggerImSyncPreview(row.configId, row.version ?? 0),
    onSuccess: async (report) => {
      toast.success('已生成组织架构同步预览');
      setSyncReport(report);
      await queryClient.invalidateQueries({ queryKey: ['im', 'syncs'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '生成同步预览失败')),
  });

  const viewReportMutation = useMutation({
    mutationFn: (syncRunId: number) => getImSyncReport(syncRunId, 1, 50),
    onSuccess: (report) => setSyncReport(report),
    onError: (err) => toast.error(getErrorMessage(err, '加载同步预览报告失败')),
  });

  const applySyncMutation = useMutation({
    mutationFn: (report: ImSyncReportVO) => {
      if (!report.hash) throw new Error('同步快照校验摘要缺失');
      return applyImSyncRun(report.header.syncRunId, {
        version: report.header.configVersion ?? 0,
        hash: report.hash,
      });
    },
    onSuccess: async () => {
      toast.success('组织架构同步已正式执行');
      setSyncReport(null);
      await queryClient.invalidateQueries({ queryKey: ['im'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '执行组织同步失败')),
  });

  const adminBindingMutation = useMutation({
    mutationFn: async () => {
      if (!bindingActionTarget) throw new Error('未选择绑定记录');
      const mappingId = bindingActionTarget.row.mappingId ?? bindingActionTarget.row.bindingId;
      if (!mappingId) throw new Error('绑定记录编号缺失');
      const state = await getAdminImManageIdentityStatus(bindingActionTarget.action);
      if (!state.verified) {
        if (!adminPassword.trim()) throw new Error('请输入当前管理员密码完成敏感操作核验');
        await verifyAdminImManageIdentity(bindingActionTarget.action, {
          password: adminPassword,
          totpCode: adminTotp.trim() || undefined,
        });
      }
      await executeAdminImBindingAction(bindingActionTarget.action, {
        mappingId,
        version: bindingActionTarget.row.version ?? 0,
      });
    },
    onSuccess: async () => {
      toast.success(bindingActionTarget?.action === 'resume' ? '已恢复该用户绑定' : '已解除/停用该用户绑定');
      setBindingActionTarget(null);
      setAdminPassword('');
      setAdminTotp('');
      await queryClient.invalidateQueries({ queryKey: ['im', 'bindings'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '执行绑定管理操作失败')),
  });

  const openCreateConfig = () => {
    setIsEditConfig(false);
    setConfigForm(DEFAULT_IM_FORM);
    setConfigDialogOpen(true);
  };

  const openEditConfig = (row: ImConfigVO) => {
    setIsEditConfig(true);
    setConfigForm({
      configId: row.configId,
      version: row.version ?? 0,
      imType: row.imType || row.platform || 'WECOM',
      corpId: row.corpId || '',
      agentId: row.agentId || '',
      appKey: '',
      appSecret: '',
      token: '',
      aesKey: '',
      callbackUrl: row.callbackUrl || row.expectedCallbackUrl || '',
      syncEnabled: Boolean(row.syncEnabled),
      syncCron: row.syncCron || '0 0 2 * * ?',
      loginEnabled: row.loginEnabled ?? true,
      messageEnabled: row.messageEnabled ?? true,
      todoEnabled: Boolean(row.todoEnabled),
      status: row.status || 'ENABLED',
    });
    setConfigDialogOpen(true);
  };

  const configColumns: DataTableColumn<ImConfigVO>[] = [
    {
      key: 'platform',
      title: '平台',
      width: 110,
      render: (row) => {
        const code = row.imType || row.platform || 'WECOM';
        return <Badge tone="info">{labelOf(code, IM_PLATFORM_LABELS)}</Badge>;
      },
    },
    { key: 'corpId', title: '企业标识 / 应用标识', render: (row) => <span className="font-mono text-xs">{row.corpId || '-'} / {row.agentId || '-'}</span> },
    {
      key: 'features',
      title: '已开启能力',
      width: 190,
      render: (row) => (
        <div className="flex flex-wrap gap-1">
          {row.loginEnabled ? <Badge tone="neutral">SSO登录</Badge> : null}
          {row.messageEnabled ? <Badge tone="neutral">消息推送</Badge> : null}
          {row.syncEnabled ? <Badge tone="neutral">组织同步</Badge> : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => <Badge tone={row.status === 'ENABLED' ? 'success' : 'neutral'}>{row.status === 'ENABLED' ? '启用' : '停用'}</Badge>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 245,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => testMutation.mutate(row)}>
            <IconPlugConnected className="size-3.5" />
            测试
          </Button>
          <Button size="xs" variant="outline" onClick={() => syncPreviewMutation.mutate(row)}>
            同步预览
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑配置" onClick={() => openEditConfig(row)}>
            <IconEdit className="size-3.5" />
          </Button>
        </div>
      ),
    },
  ];

const SYNC_MODE_LABELS: Record<string, string> = {
  PREVIEW: '预览模式',
  DRY_RUN: '预览模式',
  APPLY: '正式同步',
  FULL: '全量同步',
  INCREMENTAL: '增量同步',
  MANUAL: '手动触发',
  SCHEDULED: '定时同步',
};

const BIND_TYPE_LABELS: Record<string, string> = {
  AUTO: '自动匹配',
  MANUAL: '人工绑定',
  OAUTH: '授权绑定',
  MOBILE: '手机号匹配',
  EMAIL: '邮箱匹配',
};

const SYNC_ENTRY_KIND_LABELS: Record<string, string> = {
  USER: '用户',
  DEPT: '部门',
  DEPARTMENT: '部门',
  GROUP: '组织',
};

const SYNC_ENTRY_ACTION_LABELS: Record<string, string> = {
  CREATE: '新增',
  UPDATE: '更新',
  DELETE: '移除',
  SKIP: '跳过',
  DISABLE: '停用',
  LINK: '关联',
};

  const syncColumns: DataTableColumn<ImSyncRunVO>[] = [
    { key: 'syncRunId', title: '批次号', width: 95, render: (row) => <span className="font-mono text-xs">#{row.syncRunId}</span> },
    { key: 'mode', title: '模式', width: 110, render: (row) => <Badge tone="neutral">{labelOf(row.mode || row.triggerType || 'PREVIEW', SYNC_MODE_LABELS)}</Badge> },
    { key: 'status', title: '状态', width: 110, render: (row) => <Badge tone={row.status === 'APPLIED' || row.status === 'SUCCESS' ? 'success' : 'info'}>{labelOf(row.status, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'createdAt', title: '发起时间', render: (row) => <span className="text-muted-foreground">{row.createdAt || row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 120,
      align: 'right',
      render: (row) => (
        <Button size="xs" variant="outline" onClick={() => viewReportMutation.mutate(row.syncRunId)}>
          查看/应用
        </Button>
      ),
    },
  ];

  const bindingColumns: DataTableColumn<ImBindingEntryVO>[] = [
    { key: 'user', title: '系统用户', render: (row) => <span className="font-medium">{row.name || row.nickName || row.account || row.userName || `#${row.userId}`}</span> },
    { key: 'external', title: '外部 IM 账号', render: (row) => <span className="font-mono text-xs">{row.externalAccount || row.externalUserId || '-'}</span> },
    { key: 'bindType', title: '绑定方式', width: 115, render: (row) => <Badge tone="info">{labelOf(row.bindType, BIND_TYPE_LABELS, '-')}</Badge> },
    { key: 'status', title: '状态', width: 95, render: (row) => <Badge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{labelOf(row.status, COMMON_STATUS_LABELS)}</Badge> },
    { key: 'bindTime', title: '绑定时间', width: 160, render: (row) => <span className="text-muted-foreground">{row.bindTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 120,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          {row.canUnbind ? (
            <Button size="xs" variant="outline" onClick={() => setBindingActionTarget({ row, action: 'unbind' })}>
              <IconUnlink className="size-3.5" />
              解绑
            </Button>
          ) : null}
          {row.canResume ? (
            <Button size="xs" variant="outline" onClick={() => setBindingActionTarget({ row, action: 'resume' })}>
              <IconCheck className="size-3.5" />
              恢复
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="企业 IM 集成中心"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['im'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={openCreateConfig}>
              <IconPlus className="size-3.5" />
              新建 IM 配置
            </Button>
          </>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        {configsQuery.data?.reason || (configsQuery.data?.providers && configsQuery.data.providers.length > 0) ? (
          <Card className="flex flex-wrap items-center justify-between gap-2 px-3 py-2 text-xs text-muted-foreground">
            <span>{configsQuery.data?.reason ? `集成状态说明：${configsQuery.data.reason}` : '支持多平台企业通信接入'}</span>
            {configsQuery.data?.providers && configsQuery.data.providers.length > 0 ? (
              <div className="flex flex-wrap items-center gap-1.5">
                {configsQuery.data.providers.map((provider) => (
                  <Badge key={provider.type} tone={provider.implemented ? 'success' : 'neutral'}>
                    {provider.name}：{provider.implemented ? '已支持' : '未启用'}
                  </Badge>
                ))}
              </div>
            ) : null}
          </Card>
        ) : null}

        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="config">应用配置</TabsTrigger>
            <TabsTrigger value="sync">组织同步记录</TabsTrigger>
            <TabsTrigger value="bindings">员工账号绑定</TabsTrigger>
          </TabsList>

          <TabsContent value="config" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={configColumns}
              data={configRows}
              rowKey={(row) => row.configId}
              loading={configsQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="sync" className="flex min-h-0 flex-1 flex-col gap-2">
            {configRows.length > 1 ? (
              <Select value={activeConfigId ? String(activeConfigId) : ''} onValueChange={(v) => setSelectedConfigId(Number(v))}>
                <SelectTrigger className="w-64"><SelectValue placeholder="选择配置" /></SelectTrigger>
                <SelectContent>
                  {configRows.map((c) => (
                    <SelectItem key={c.configId} value={String(c.configId)}>{c.corpId} ({c.agentId})</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            ) : null}
            <DataTablePro
              className="min-h-0 flex-1"
              columns={syncColumns}
              data={syncQuery.data?.items ?? []}
              rowKey={(row) => row.syncRunId}
              loading={syncQuery.isLoading}
            />
          </TabsContent>

          <TabsContent value="bindings" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={bindingColumns}
              data={bindingsQuery.data?.items ?? []}
              rowKey={(row) => row.mappingId ?? row.bindingId ?? row.userId}
              loading={bindingsQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={bindingsQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>

      <Dialog open={configDialogOpen} onOpenChange={setConfigDialogOpen}>
        <DialogContent className="max-w-xl">
          <DialogHeader><DialogTitle>{isEditConfig ? '编辑企业 IM 配置' : '新建企业 IM 配置'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">平台类型</label>
              <Select
                disabled={isEditConfig}
                value={configForm.imType}
                onValueChange={(v) => setConfigForm((p) => ({ ...p, imType: String(v ?? 'WECOM') }))}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="WECOM">企业微信 (WECOM)</SelectItem>
                  <SelectItem value="DINGTALK">钉钉 (DINGTALK)</SelectItem>
                  <SelectItem value="FEISHU">飞书 (FEISHU)</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">状态</label>
              <Select
                disabled={!isEditConfig}
                value={configForm.status}
                onValueChange={(v) => setConfigForm((p) => ({ ...p, status: String(v ?? 'DISABLED') }))}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ENABLED">启用</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {!isEditConfig ? (
              <div className="col-span-2 rounded border border-border bg-muted/30 px-2.5 py-1.5 text-muted-foreground">
                安全策略要求新建配置先以「停用」状态保存，点击「测试」校验凭据通过后再编辑启用并开启登录/待办回调。
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">{currentFieldMeta.corpLabel}</label>
              <Input
                placeholder={currentFieldMeta.corpPlaceholder}
                value={configForm.corpId}
                onChange={(e) => setConfigForm((p) => ({ ...p, corpId: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">{currentFieldMeta.agentLabel}</label>
              <Input
                placeholder={currentFieldMeta.agentPlaceholder}
                value={configForm.agentId}
                onChange={(e) => setConfigForm((p) => ({ ...p, agentId: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">{currentFieldMeta.appKeyLabel}</label>
              <Input value={configForm.appKey} onChange={(e) => setConfigForm((p) => ({ ...p, appKey: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">{currentFieldMeta.appSecretLabel}</label>
              <Input type="password" value={configForm.appSecret} onChange={(e) => setConfigForm((p) => ({ ...p, appSecret: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">回调 Token</label>
              <Input value={configForm.token} onChange={(e) => setConfigForm((p) => ({ ...p, token: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">回调 EncodingAESKey / Encrypt Key</label>
              <Input value={configForm.aesKey} onChange={(e) => setConfigForm((p) => ({ ...p, aesKey: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-muted-foreground">回调地址 URL（编辑启用回调时填写）</label>
              <Input disabled={!isEditConfig} value={configForm.callbackUrl} onChange={(e) => setConfigForm((p) => ({ ...p, callbackUrl: e.target.value }))} />
            </div>
            <div className="col-span-2 grid grid-cols-2 gap-2 rounded border border-border p-2.5">
              <label className="flex items-center justify-between">
                <span>启用 SSO 登录</span>
                <Switch disabled={!isEditConfig} checked={configForm.loginEnabled} onCheckedChange={(v) => setConfigForm((p) => ({ ...p, loginEnabled: v }))} />
              </label>
              <label className="flex items-center justify-between">
                <span>启用消息推送</span>
                <Switch checked={configForm.messageEnabled} onCheckedChange={(v) => setConfigForm((p) => ({ ...p, messageEnabled: v }))} />
              </label>
              <label className="flex items-center justify-between">
                <span>启用组织同步</span>
                <Switch checked={configForm.syncEnabled} onCheckedChange={(v) => setConfigForm((p) => ({ ...p, syncEnabled: v }))} />
              </label>
              <label className="flex items-center justify-between">
                <span>启用待办卡片</span>
                <Switch disabled={!isEditConfig} checked={configForm.todoEnabled} onCheckedChange={(v) => setConfigForm((p) => ({ ...p, todoEnabled: v }))} />
              </label>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setConfigDialogOpen(false)}>取消</Button>
            <Button disabled={saveConfigMutation.isPending} onClick={() => saveConfigMutation.mutate()}>保存配置</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(syncReport)} onOpenChange={(open) => { if (!open) setSyncReport(null); }}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>组织同步预览报告 #{syncReport?.header.syncRunId}</DialogTitle>
            <DialogDescription>核对变更明细后点击「确认执行同步」正式落地</DialogDescription>
          </DialogHeader>
          <div className="max-h-[52vh] space-y-2 overflow-y-auto py-2 text-xs">
            <div className="flex items-center justify-between rounded border border-border bg-muted/20 p-2.5">
              <span>状态：<Badge tone="info">{labelOf(syncReport?.header.status, COMMON_STATUS_LABELS)}</Badge></span>
              <span className="font-mono text-muted-foreground">快照摘要：{syncReport?.hash?.slice(0, 16) || '-'}…</span>
            </div>
            {(syncReport?.entries?.items ?? []).length === 0 ? (
              <div className="py-6 text-center text-muted-foreground">本次预览暂无组织或人员差异</div>
            ) : (
              <div className="space-y-1">
                {(syncReport?.entries?.items ?? []).map((entry, idx) => (
                  <div key={idx} className="flex items-center justify-between rounded border border-border px-2.5 py-1.5">
                    <span><Badge tone="neutral">{labelOf(entry.kind, SYNC_ENTRY_KIND_LABELS)}</Badge> {entry.externalId}</span>
                    <Badge tone="info">{labelOf(entry.action, SYNC_ENTRY_ACTION_LABELS)}</Badge>
                  </div>
                ))}
              </div>
            )}
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSyncReport(null)}>关闭</Button>
            {syncReport && syncReport.header.status !== 'APPLIED' && syncReport.hash ? (
              <Button disabled={applySyncMutation.isPending} onClick={() => applySyncMutation.mutate(syncReport)}>
                确认执行同步
              </Button>
            ) : null}
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(bindingActionTarget)} onOpenChange={(open) => { if (!open) setBindingActionTarget(null); }}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{bindingActionTarget?.action === 'resume' ? '恢复员工 IM 绑定' : '解绑/停用员工 IM 绑定'}</DialogTitle>
            <DialogDescription>
              该操作属于高风险安全管理，请输入当前管理员密码完成身份核验。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">管理员密码 *</label>
              <Input type="password" value={adminPassword} onChange={(e) => setAdminPassword(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">动态验证码 TOTP（如已开启两步验证）</label>
              <Input value={adminTotp} onChange={(e) => setAdminTotp(e.target.value)} placeholder="6 位动态码" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setBindingActionTarget(null)}>取消</Button>
            <Button disabled={adminBindingMutation.isPending} onClick={() => adminBindingMutation.mutate()}>确认执行</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

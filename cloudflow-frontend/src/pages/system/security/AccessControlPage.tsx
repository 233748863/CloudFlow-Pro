import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconLogout, IconPlus, IconRefresh, IconTrash } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  banUser,
  deleteApiRatelimit,
  deleteIpAcl,
  deleteUserBlacklist,
  forceLogoutSessions,
  getApiRatelimitPage,
  getIpAclPage,
  getOnlineUserPage,
  getUserBlacklistPage,
  saveApiRatelimit,
  saveIpAcl,
  toggleApiRatelimit,
  toggleIpAcl,
  unbanUser,
  type OnlineUserVO,
  type SysApiRatelimitRuleVO,
  type SysIpAclVO,
  type SysUserBlacklistVO,
} from '@/services/system/security';
import { getErrorMessage } from '@/utils/errorMessage';
import { IP_ACL_RULE_LABELS, labelOf } from '@/lib/enum-labels';

export default function AccessControlPage({ defaultTab = 'online' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['online', 'ip', 'ratelimit', 'blacklist']);
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');

  const [ipDialogOpen, setIpDialogOpen] = React.useState(false);
  const [ipForm, setIpForm] = React.useState({ ruleCode: '', ruleName: '', ipPattern: '', ruleType: 'DENY', priority: 100, reason: '' });

  const [rateDialogOpen, setRateDialogOpen] = React.useState(false);
  const [rateForm, setRateForm] = React.useState({ ruleCode: '', ruleName: '', pathPattern: '/auth/**', dimension: 'IP', rps: 20, burst: 40, status: '0' });

  const [banDialogOpen, setBanDialogOpen] = React.useState(false);
  const [banForm, setBanForm] = React.useState({ userId: '', reason: '' });
  const [deleteTarget, setDeleteTarget] = React.useState<
    | { kind: 'ip'; row: SysIpAclVO }
    | { kind: 'rate'; row: SysApiRatelimitRuleVO }
    | { kind: 'ban'; row: SysUserBlacklistVO }
    | null
  >(null);

  const onlineQuery = useQuery({
    queryKey: ['security', 'online', pageNum, pageSize, keyword],
    queryFn: () => getOnlineUserPage({ pageNum, pageSize, username: keyword.trim() || undefined }),
    enabled: activeTab === 'online',
  });

  const ipQuery = useQuery({
    queryKey: ['security', 'ip-acl', pageNum, pageSize, keyword],
    queryFn: () => getIpAclPage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: activeTab === 'ip',
  });

  const rateQuery = useQuery({
    queryKey: ['security', 'ratelimit', pageNum, pageSize, keyword],
    queryFn: () => getApiRatelimitPage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: activeTab === 'ratelimit',
  });

  const blacklistQuery = useQuery({
    queryKey: ['security', 'blacklist', pageNum, pageSize, keyword],
    queryFn: () => getUserBlacklistPage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: activeTab === 'blacklist',
  });

  const kickMutation = useMutation({
    mutationFn: (sessionId: string) => forceLogoutSessions([sessionId]),
    onSuccess: async () => {
      toast.success('会话已强制下线');
      await queryClient.invalidateQueries({ queryKey: ['security', 'online'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '强退会话失败')),
  });

  const saveIpMutation = useMutation({
    mutationFn: () => saveIpAcl({ ...ipForm, status: '0' }, false),
    onSuccess: async () => {
      toast.success('IP 规则已保存并同步至网关');
      setIpDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['security', 'ip-acl'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存 IP 规则失败')),
  });

  const toggleIpMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => toggleIpAcl(id, status),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['security', 'ip-acl'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '切换规则状态失败')),
  });

  const deleteIpMutation = useMutation({
    mutationFn: (id: number) => deleteIpAcl(id),
    onSuccess: async () => {
      toast.success('IP 规则已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['security', 'ip-acl'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const saveRateMutation = useMutation({
    mutationFn: () => saveApiRatelimit(rateForm, false),
    onSuccess: async () => {
      toast.success('限流规则已保存并同步至网关');
      setRateDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['security', 'ratelimit'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存限流规则失败')),
  });

  const toggleRateMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => toggleApiRatelimit(id, status),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['security', 'ratelimit'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '切换状态失败')),
  });

  const deleteRateMutation = useMutation({
    mutationFn: (id: number) => deleteApiRatelimit(id),
    onSuccess: async () => {
      toast.success('限流规则已删除');
      await queryClient.invalidateQueries({ queryKey: ['security', 'ratelimit'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const banMutation = useMutation({
    mutationFn: () => banUser({ userId: Number(banForm.userId), reason: banForm.reason }),
    onSuccess: async () => {
      toast.success('用户已加入封禁黑名单');
      setBanDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['security', 'blacklist'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '封禁失败')),
  });

  const unbanMutation = useMutation({
    mutationFn: (id: number) => unbanUser(id),
    onSuccess: async () => {
      toast.success('已解除用户封禁');
      await queryClient.invalidateQueries({ queryKey: ['security', 'blacklist'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '解封失败')),
  });

  const deleteBanMutation = useMutation({
    mutationFn: (id: number) => deleteUserBlacklist(id),
    onSuccess: async () => {
      toast.success('黑名单记录已删除');
      await queryClient.invalidateQueries({ queryKey: ['security', 'blacklist'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const onlineColumns: DataTableColumn<OnlineUserVO>[] = [
    {
      key: 'username',
      title: '在线用户',
      render: (row) => (
        <div className="flex items-center gap-2">
          <div>
            <div className="font-medium">{row.nickName || row.username}</div>
            <div className="text-xs text-muted-foreground">{row.username} · {row.deptName || '未分配部门'}</div>
          </div>
          {row.currentLogin ? <Badge tone="info">当前会话</Badge> : null}
        </div>
      ),
    },
    { key: 'tokenMask', title: '令牌指纹（脱敏）', render: (row) => <span className="font-mono text-xs">{row.tokenMask}</span> },
    { key: 'remainingSeconds', title: '剩余有效期', width: 120, render: (row) => <span className="tabular-nums text-xs">{Math.max(0, Math.round((row.remainingSeconds ?? 0) / 60))} 分钟</span> },
    {
      key: 'actions',
      title: '操作',
      width: 100,
      align: 'right',
      render: (row) => (
        <Button
          size="xs"
          variant="destructive"
          disabled={Boolean(row.currentLogin) || kickMutation.isPending}
          onClick={() => kickMutation.mutate(row.sessionId)}
        >
          <IconLogout className="size-3.5" />
          强退
        </Button>
      ),
    },
  ];

  const ipColumns: DataTableColumn<SysIpAclVO>[] = [
    { key: 'ruleName', title: '规则名称', render: (row) => <span className="font-medium">{row.ruleName}</span> },
    { key: 'ipPattern', title: 'IP / CIDR', render: (row) => <span className="font-mono text-xs">{row.ipPattern}</span> },
    {
      key: 'ruleType',
      title: '策略',
      width: 90,
      render: (row) => (
        <Badge tone={row.ruleType === 'DENY' ? 'danger' : 'success'}>
          {labelOf(row.ruleType, IP_ACL_RULE_LABELS)}
        </Badge>
      ),
    },
    {
      key: 'status',
      title: '启用',
      width: 80,
      render: (row) => (
        <Switch
          checked={row.status === '0'}
          onCheckedChange={(checked) => toggleIpMutation.mutate({ id: row.id, status: checked ? '0' : '1' })}
        />
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 70,
      align: 'right',
      render: (row) => (
        <Button size="icon-xs" variant="ghost" title="删除规则" onClick={() => setDeleteTarget({ kind: 'ip', row })}>
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  const rateColumns: DataTableColumn<SysApiRatelimitRuleVO>[] = [
    { key: 'ruleName', title: '规则名称', render: (row) => <span className="font-medium">{row.ruleName}</span> },
    { key: 'pathPattern', title: '路径匹配', render: (row) => <span className="font-mono text-xs">{row.pathPattern}</span> },
    { key: 'dimension', title: '维度', width: 90, render: (row) => <Badge tone="info">{row.dimension}</Badge> },
    { key: 'quota', title: 'RPS / 突发', width: 110, render: (row) => <span className="tabular-nums text-xs">{row.rps} / {row.burst}</span> },
    {
      key: 'status',
      title: '启用',
      width: 80,
      render: (row) => (
        <Switch
          checked={row.status === '0'}
          onCheckedChange={(checked) => toggleRateMutation.mutate({ id: row.id, status: checked ? '0' : '1' })}
        />
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 70,
      align: 'right',
      render: (row) => (
        <Button size="icon-xs" variant="ghost" title="删除规则" onClick={() => setDeleteTarget({ kind: 'rate', row })}>
          <IconTrash className="size-3.5 text-destructive" />
        </Button>
      ),
    },
  ];

  const blacklistColumns: DataTableColumn<SysUserBlacklistVO>[] = [
    { key: 'userName', title: '受限用户', render: (row) => <span className="font-medium">{row.userName || `用户 #${row.userId}`}</span> },
    { key: 'reason', title: '封禁原因', render: (row) => <span className="text-muted-foreground">{row.reason || '-'}</span> },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => <Badge tone={row.status === '0' ? 'danger' : 'neutral'}>{row.status === '0' ? '封禁中' : '已解除'}</Badge>,
    },
    { key: 'createTime', title: '操作时间', width: 165, render: (row) => <span className="text-muted-foreground">{row.createTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 130,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          {row.status === '0' ? (
            <Button size="xs" variant="outline" onClick={() => unbanMutation.mutate(row.id)}>解封</Button>
          ) : null}
          <Button size="icon-xs" variant="ghost" title="删除记录" onClick={() => setDeleteTarget({ kind: 'ban', row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="安全访问控制中心"
        subtitle="实时管理在线登录会话、网关 IP 黑白名单、接口限流阈值与异常账号封禁策略"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['security'] })}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            {activeTab === 'ip' ? (
              <Button size="sm" onClick={() => setIpDialogOpen(true)}>
                <IconPlus className="size-3.5" />
                新增 IP 规则
              </Button>
            ) : activeTab === 'ratelimit' ? (
              <Button size="sm" onClick={() => setRateDialogOpen(true)}>
                <IconPlus className="size-3.5" />
                新增限流规则
              </Button>
            ) : activeTab === 'blacklist' ? (
              <Button size="sm" onClick={() => setBanDialogOpen(true)}>
                <IconPlus className="size-3.5" />
                封禁账号
              </Button>
            ) : null}
          </>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
            placeholder="输入关键字搜索…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <Tabs value={activeTab} onValueChange={(v) => { setActiveTab(String(v)); setPageNum(1); setKeyword(''); }} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="online">在线会话</TabsTrigger>
            <TabsTrigger value="ip">IP 访问控制</TabsTrigger>
            <TabsTrigger value="ratelimit">API 动态限流</TabsTrigger>
            <TabsTrigger value="blacklist">用户黑名单</TabsTrigger>
          </TabsList>

          <TabsContent value="online" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={onlineColumns}
              data={onlineQuery.data?.items ?? []}
              rowKey={(row) => row.sessionId}
              loading={onlineQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={onlineQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="ip" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={ipColumns}
              data={ipQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={ipQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={ipQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="ratelimit" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={rateColumns}
              data={rateQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={rateQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={rateQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>

          <TabsContent value="blacklist" className="flex min-h-0 flex-1 flex-col">
            <DataTablePro
              className="min-h-0 flex-1"
              columns={blacklistColumns}
              data={blacklistQuery.data?.items ?? []}
              rowKey={(row) => row.id}
              loading={blacklistQuery.isLoading}
              pageNum={pageNum}
              pageSize={pageSize}
              total={blacklistQuery.data?.total ?? 0}
              onPageChange={setPageNum}
              onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>

      <Dialog open={ipDialogOpen} onOpenChange={setIpDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增 IP 访问控制规则</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规则编码</label>
              <Input value={ipForm.ruleCode} onChange={(e) => setIpForm((p) => ({ ...p, ruleCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规则名称</label>
              <Input value={ipForm.ruleName} onChange={(e) => setIpForm((p) => ({ ...p, ruleName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">IP / CIDR</label>
              <Input value={ipForm.ipPattern} onChange={(e) => setIpForm((p) => ({ ...p, ipPattern: e.target.value }))} placeholder="10.0.0.0/8" />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">策略</label>
              <Select value={ipForm.ruleType} onValueChange={(v) => setIpForm((p) => ({ ...p, ruleType: v || 'DENY' }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="DENY">拦截 (DENY)</SelectItem>
                  <SelectItem value="ALLOW">放行 (ALLOW)</SelectItem>
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setIpDialogOpen(false)}>取消</Button>
            <Button disabled={saveIpMutation.isPending} onClick={() => saveIpMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={rateDialogOpen} onOpenChange={setRateDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增 API 限流规则</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规则编码</label>
              <Input value={rateForm.ruleCode} onChange={(e) => setRateForm((p) => ({ ...p, ruleCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">规则名称</label>
              <Input value={rateForm.ruleName} onChange={(e) => setRateForm((p) => ({ ...p, ruleName: e.target.value }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">接口路径模式</label>
              <Input value={rateForm.pathPattern} onChange={(e) => setRateForm((p) => ({ ...p, pathPattern: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">每秒速率 (RPS)</label>
              <Input type="number" value={rateForm.rps} onChange={(e) => setRateForm((p) => ({ ...p, rps: Number(e.target.value) }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">突发上限 (Burst)</label>
              <Input type="number" value={rateForm.burst} onChange={(e) => setRateForm((p) => ({ ...p, burst: Number(e.target.value) }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRateDialogOpen(false)}>取消</Button>
            <Button disabled={saveRateMutation.isPending} onClick={() => saveRateMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={banDialogOpen} onOpenChange={setBanDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>添加封禁用户</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">封禁账号 *</label>
              <UnifiedOrgPicker
                mode="user"
                value={banForm.userId ? Number(banForm.userId) : undefined}
                onChange={(val) =>
                  setBanForm((p) => ({ ...p, userId: typeof val === 'number' ? String(val) : '' }))
                }
                placeholder="搜索并选择要封禁的用户"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">封禁原因</label>
              <Input value={banForm.reason} onChange={(e) => setBanForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setBanDialogOpen(false)}>取消</Button>
            <Button disabled={!banForm.userId || banMutation.isPending} onClick={() => banMutation.mutate()}>确认封禁</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title={
          deleteTarget?.kind === 'ip'
            ? '删除 IP 访问规则'
            : deleteTarget?.kind === 'rate'
              ? '删除接口限流规则'
              : '删除封禁记录'
        }
        description={
          deleteTarget?.kind === 'ip'
            ? `确定删除 IP 规则「${deleteTarget.row.ruleName}（${deleteTarget.row.ipPattern}）」吗？`
            : deleteTarget?.kind === 'rate'
              ? `确定删除限流规则「${deleteTarget.row.ruleName}（${deleteTarget.row.pathPattern}）」吗？`
              : `确定删除用户「${deleteTarget?.row.userName || `#${deleteTarget?.row.userId ?? ''}`}」的黑名单记录吗？`
        }
        destructive
        confirmLabel="确认删除"
        loading={deleteIpMutation.isPending || deleteRateMutation.isPending || deleteBanMutation.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          if (deleteTarget.kind === 'ip') {
            deleteIpMutation.mutate(deleteTarget.row.id);
          } else if (deleteTarget.kind === 'rate') {
            deleteRateMutation.mutate(deleteTarget.row.id, { onSuccess: () => setDeleteTarget(null) });
          } else {
            deleteBanMutation.mutate(deleteTarget.row.id, { onSuccess: () => setDeleteTarget(null) });
          }
        }}
      />
    </div>
  );
}

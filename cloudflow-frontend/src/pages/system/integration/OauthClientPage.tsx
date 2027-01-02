import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconBook2, IconChartBar, IconCopy, IconKey, IconPlus, IconRefresh, IconShieldOff } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { PlatformAccessGate, usePlatformAccess } from '@/components/patterns/platform-access/PlatformAccessGate';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import { copyToClipboard } from '@/utils/clipboard';
import {
  createOAuthClient,
  disableOAuthClient,
  getOAuthClientOverview,
  getOAuthClientUsage,
  getOpenApiCatalog,
  rotateOAuthClientSecret,
  type OAuthClientVO,
} from '@/services/system/integration';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

export default function OauthClientPage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [createOpen, setCreateOpen] = React.useState(false);
  const [disableTarget, setDisableTarget] = React.useState<OAuthClientVO | null>(null);
  const [oneTimeSecret, setOneTimeSecret] = React.useState<{ clientName: string; clientKey: string; clientSecret: string } | null>(null);
  const [catalogOpen, setCatalogOpen] = React.useState(false);
  const [usageClient, setUsageClient] = React.useState<OAuthClientVO | null>(null);
  const [form, setForm] = React.useState({
    clientName: '',
    redirectUri: '',
    scopesText: 'profile,crm.customer.read,oa.contract.read',
  });

  const platformAccess = usePlatformAccess();

  const query = useQuery({
    queryKey: ['integration', 'oauth-clients', pageNum, pageSize, keyword],
    queryFn: () => getOAuthClientOverview({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
    enabled: platformAccess.isVerified,
  });

  const catalogQuery = useQuery({
    queryKey: ['integration', 'openapi-catalog'],
    queryFn: getOpenApiCatalog,
    enabled: platformAccess.isVerified && catalogOpen,
  });

  const usageQuery = useQuery({
    queryKey: ['integration', 'oauth-usage', usageClient?.clientId],
    queryFn: () => getOAuthClientUsage(usageClient!.clientId, 14),
    enabled: platformAccess.isVerified && Boolean(usageClient),
  });

  const clients = query.data?.page?.items ?? query.data?.items ?? query.data?.records ?? [];
  const total = query.data?.page?.total ?? query.data?.total ?? clients.length;
  const activeClientsCount = React.useMemo(
    () => clients.filter((row) => row.status === 'ACTIVE' || row.status === '0').length,
    [clients],
  );
  const uniqueScopeCount = React.useMemo(
    () => new Set(clients.flatMap((row) => row.scopes ?? [])).size,
    [clients],
  );

  const createMutation = useMutation({
    mutationFn: () =>
      createOAuthClient({
        clientName: form.clientName.trim(),
        redirectUris: form.redirectUri.split(',').map((s) => s.trim()).filter(Boolean),
        scopes: form.scopesText.split(',').map((s) => s.trim()).filter(Boolean),
        grantTypes: ['authorization_code', 'refresh_token'],
      }),
    onSuccess: async (created) => {
      setCreateOpen(false);
      setOneTimeSecret({
        clientName: created.client.clientName,
        clientKey: created.client.clientKey,
        clientSecret: created.clientSecret,
      });
      await queryClient.invalidateQueries({ queryKey: ['integration', 'oauth-clients'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建 OAuth2 客户端失败')),
  });

  const rotateMutation = useMutation({
    mutationFn: (row: OAuthClientVO) => rotateOAuthClientSecret(row.clientId, row.version),
    onSuccess: async (rotated) => {
      toast.success('密钥已在服务端安全轮换，旧令牌已自动失效');
      setOneTimeSecret({
        clientName: rotated.client.clientName,
        clientKey: rotated.client.clientKey,
        clientSecret: rotated.clientSecret,
      });
      await queryClient.invalidateQueries({ queryKey: ['integration', 'oauth-clients'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '轮换密钥失败')),
  });

  const disableMutation = useMutation({
    mutationFn: (row: OAuthClientVO) => disableOAuthClient(row.clientId, row.version),
    onSuccess: async () => {
      toast.success('客户端已禁用');
      setDisableTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['integration', 'oauth-clients'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '禁用客户端失败')),
  });

  const columns: DataTableColumn<OAuthClientVO>[] = [
    {
      key: 'clientName',
      title: '应用名称 / Client ID',
      render: (row) => (
        <div>
          <div className="font-medium">{row.clientName}</div>
          <div className="font-mono text-xs text-muted-foreground">{row.clientKey}</div>
        </div>
      ),
    },
    {
      key: 'scopes',
      title: '授权范围',
      render: (row) => (
        <div className="flex flex-wrap gap-1">
          {(row.scopes ?? []).map((s) => <Badge key={s} tone="info">{s}</Badge>)}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => (
        <Badge tone={row.status === 'ACTIVE' || row.status === '0' ? 'success' : 'neutral'}>
          {labelOf(row.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 240,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="outline" onClick={() => setUsageClient(row)}>
            <IconChartBar className="size-3.5" />
            调用计量
          </Button>
          <Button size="xs" variant="outline" disabled={rotateMutation.isPending} onClick={() => rotateMutation.mutate(row)}>
            <IconKey className="size-3.5" />
            轮换密钥
          </Button>
          <Button size="icon-xs" variant="ghost" title="禁用" onClick={() => setDisableTarget(row)}>
            <IconShieldOff className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="OAuth2 开放应用管理"
        subtitle="注册第三方接入应用、管理跨模块读写授权 Scope、查看开发者接口目录与客户端调用计量"
        actions={
          platformAccess.isVerified ? (
            <>
              <Button size="sm" variant="outline" onClick={() => setCatalogOpen(true)}>
                <IconBook2 className="size-3.5" />
                开放接口目录
              </Button>
              <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
                <IconRefresh className="size-3.5" />
                刷新
              </Button>
              <Button size="sm" onClick={() => { setForm({ clientName: '', redirectUri: '', scopesText: 'profile,crm.customer.read,oa.contract.read' }); setCreateOpen(true); }}>
                <IconPlus className="size-3.5" />
                注册应用
              </Button>
            </>
          ) : undefined
        }
        filterBar={
          platformAccess.isVerified ? (
            <Input
              value={keyword}
              onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
              placeholder="搜索应用名称或 Client Key…"
              className="w-64"
            />
          ) : undefined
        }
      />

      <PlatformAccessGate
        title="OAuth2 开放应用管理"
        state={platformAccess.state}
        loading={platformAccess.isLoading}
        error={platformAccess.error}
        onVerified={() => void queryClient.invalidateQueries({ queryKey: ['integration', 'oauth-clients'] })}
      >
        <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <KpiBoard
            items={[
              { id: 'total', label: '已注册开放应用', value: total, tone: 'info' },
              { id: 'active', label: '启用中应用', value: activeClientsCount, tone: 'success' },
              { id: 'disabled', label: '已禁用应用', value: Math.max(0, clients.length - activeClientsCount), tone: 'default' },
              { id: 'scopes', label: '覆盖授权 Scope', value: uniqueScopeCount, tone: 'warning' },
            ]}
          />
          <DataTablePro
            className="min-h-0 flex-1"
            columns={columns}
            data={clients}
            rowKey={(row) => row.clientId}
            loading={query.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={total}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
          />
        </div>
      </PlatformAccessGate>

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>注册 OAuth2 应用</DialogTitle>
            <DialogDescription>Client Secret 将由服务端安全随机生成并在创建后一次性展示</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">应用名称</label>
              <Input value={form.clientName} onChange={(e) => setForm((p) => ({ ...p, clientName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">回调地址 (Redirect URI)</label>
              <Input value={form.redirectUri} onChange={(e) => setForm((p) => ({ ...p, redirectUri: e.target.value }))} placeholder="https://app.example.com/callback" />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">Scope（逗号分隔，支持跨模块读写）</label>
              <Input value={form.scopesText} onChange={(e) => setForm((p) => ({ ...p, scopesText: e.target.value }))} />
              <div className="text-[11px] text-muted-foreground">
                可选：profile, system.tenant.read, crm.customer.read, crm.customer.write, crm.lead.write, workflow.instance.read, oa.contract.read, oa.expense.write, hr.employee.read
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button disabled={createMutation.isPending} onClick={() => createMutation.mutate()}>创建</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(oneTimeSecret)} onOpenChange={(open) => { if (!open) setOneTimeSecret(null); }}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>请立即保存客户端密钥</DialogTitle>
            <DialogDescription>关闭窗口后服务端不再明文返回该密钥，如需再次获取请执行密钥轮换</DialogDescription>
          </DialogHeader>
          <div className="space-y-2 py-2 font-mono text-xs">
            <div className="rounded-[6px] border border-border bg-muted/50 p-2.5">
              <div className="text-muted-foreground">Client ID</div>
              <div className="mt-0.5 break-all text-foreground">{oneTimeSecret?.clientKey}</div>
            </div>
            <div className="rounded-[6px] border border-amber-200 bg-amber-50/70 p-2.5">
              <div className="text-amber-700">Client Secret（仅展示一次）</div>
              <div className="mt-0.5 break-all font-semibold text-amber-950">{oneTimeSecret?.clientSecret}</div>
            </div>
          </div>
          <DialogFooter>
            <Button
              variant="outline"
              onClick={async () => {
                if (oneTimeSecret) {
                  const ok = await copyToClipboard(oneTimeSecret.clientSecret);
                  if (ok) {
                    toast.success('已复制 Client Secret');
                  } else {
                    toast.error('复制密钥失败');
                  }
                }
              }}
            >
              <IconCopy className="size-3.5" />
              复制密钥
            </Button>
            <Button onClick={() => setOneTimeSecret(null)}>我已妥善保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={catalogOpen} onOpenChange={setCatalogOpen}>
        <DialogContent className="max-w-4xl">
          <DialogHeader>
            <DialogTitle>CloudFlow Pro 开放平台接口目录（9 项跨模块读写能力）</DialogTitle>
            <DialogDescription>外部应用凭 OAuth2 Bearer Token 调用以下接口，所有写入接口受平台灰度开关 v2.openapi.write 与租户限流保护。</DialogDescription>
          </DialogHeader>
          <div className="max-h-[420px] space-y-2 overflow-y-auto pr-1">
            {(catalogQuery.data ?? []).map((spec) => (
              <div key={`${spec.method}-${spec.path}`} className="rounded-md border border-border bg-card p-3 text-xs">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Badge tone={spec.method === 'POST' ? 'warning' : 'success'}>{spec.method}</Badge>
                    <span className="font-mono font-medium text-foreground">{spec.path}</span>
                    <Badge tone="info">{spec.scope}</Badge>
                  </div>
                  <span className="text-muted-foreground">{spec.module} · 限流 {spec.rateLimitPerMin}/分钟</span>
                </div>
                <div className="mt-1 text-muted-foreground">{spec.description}</div>
                {spec.samplePayload && (
                  <pre className="mt-1.5 overflow-x-auto rounded bg-muted/60 p-2 font-mono text-[11px]">{spec.samplePayload}</pre>
                )}
              </div>
            ))}
          </div>
          <DialogFooter>
            <Button onClick={() => setCatalogOpen(false)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(usageClient)} onOpenChange={(open) => { if (!open) setUsageClient(null); }}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>客户端调用计量 — {usageClient?.clientName}</DialogTitle>
            <DialogDescription>近 {usageQuery.data?.windowDays ?? 14} 天按 Scope 与请求方法统计的调用量及错误数</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="grid grid-cols-2 gap-3">
              <div className="rounded-md border border-border bg-muted/40 p-3">
                <div className="text-muted-foreground">累计调用次数</div>
                <div className="mt-1 text-xl font-semibold tabular-nums">{(usageQuery.data?.totalCalls ?? 0).toLocaleString()}</div>
              </div>
              <div className="rounded-md border border-border bg-muted/40 p-3">
                <div className="text-muted-foreground">累计失败次数</div>
                <div className="mt-1 text-xl font-semibold tabular-nums text-destructive">{(usageQuery.data?.totalErrors ?? 0).toLocaleString()}</div>
              </div>
            </div>
            <div className="max-h-64 overflow-y-auto rounded-md border border-border">
              {(usageQuery.data?.dailyBreakdown?.length ?? 0) === 0 ? (
                <div className="p-4 text-center text-muted-foreground">暂无该客户端的开放接口调用记录</div>
              ) : (
                <div className="divide-y divide-border">
                  {(usageQuery.data?.dailyBreakdown ?? []).map((row, idx) => (
                    <div key={`${row.statDate}-${row.scopeCode}-${row.httpMethod}-${idx}`} className="flex items-center justify-between px-3 py-2">
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-muted-foreground">{row.statDate}</span>
                        <Badge tone={row.httpMethod === 'POST' ? 'warning' : 'success'}>{row.httpMethod}</Badge>
                        <span className="font-mono">{row.scopeCode}</span>
                      </div>
                      <span className="tabular-nums">调用 {row.callCount} · 失败 {row.errorCount}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
          <DialogFooter>
            <Button onClick={() => setUsageClient(null)}>关闭</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(disableTarget)}
        onOpenChange={(open) => { if (!open) setDisableTarget(null); }}
        title="禁用 OAuth2 应用"
        description={`确定禁用应用「${disableTarget?.clientName ?? ''}（${disableTarget?.clientKey ?? ''}）」吗？禁用后新授权请求将被拦截。`}
        destructive
        confirmLabel="确认禁用"
        loading={disableMutation.isPending}
        onConfirm={() => {
          if (disableTarget) disableMutation.mutate(disableTarget);
        }}
      />
    </div>
  );
}

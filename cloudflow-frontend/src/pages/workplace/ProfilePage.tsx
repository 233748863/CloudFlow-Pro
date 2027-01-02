import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBrandWechat,
  IconKey,
  IconLock,
  IconRefresh,
  IconShieldCheck,
  IconUser,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import { useRouteTab } from '@/hooks/useRouteTab';
import {
  changeMyPassword,
  getProfileWorkspace,
  updateMyProfile,
} from '@/services/auth/session';
import {
  beginMyImBindAuthorization,
  confirmMyImBinding,
  executeMyImUnbind,
  getMyImBindIdentityStatus,
  getMyImBindingOverview,
  getMyImPendingBinding,
  getMyImUnbindIdentityStatus,
  getMyOAuthGrants,
  revokeMyOAuthGrant,
  verifyMyImBindIdentity,
  verifyMyImUnbindIdentity,
  type OAuthGrantVO,
} from '@/services/system/integration';
import { getErrorMessage } from '@/utils/errorMessage';
import { DesktopSettingsPanel } from '@/components/desktop';
import { isWindowsDesktopRuntime } from '@/services/desktop/desktopBridge';

export default function ProfilePage({ defaultTab = 'profile' }: { defaultTab?: string } = {}) {
  const { refreshUser } = useAuth();
  const queryClient = useQueryClient();
  const isDesktopClient = isWindowsDesktopRuntime();
  const allowedTabs = React.useMemo(
    () => (isDesktopClient ? ['profile', 'security', 'im', 'oauth', 'desktop'] : ['profile', 'security', 'im', 'oauth']),
    [isDesktopClient],
  );
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, allowedTabs);

  const workspaceQuery = useQuery({
    queryKey: ['profile', 'workspace'],
    queryFn: getProfileWorkspace,
  });

  const grantsQuery = useQuery({
    queryKey: ['profile', 'oauth-grants'],
    queryFn: () => getMyOAuthGrants({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'oauth',
  });

  const imOverviewQuery = useQuery({
    queryKey: ['profile', 'im-binding'],
    queryFn: getMyImBindingOverview,
    enabled: activeTab === 'im',
  });

  const imPendingQuery = useQuery({
    queryKey: ['profile', 'im-pending'],
    queryFn: getMyImPendingBinding,
    enabled: activeTab === 'im',
  });

  const [imAuthDialog, setImAuthDialog] = React.useState<'bind' | 'unbind' | null>(null);
  const [imPassword, setImPassword] = React.useState('');
  const [imTotpCode, setImTotpCode] = React.useState('');

  const imBindMutation = useMutation({
    mutationFn: async () => {
      const status = await getMyImBindIdentityStatus();
      if (!status.verified) {
        if (!imPassword.trim()) throw new Error('请输入登录密码以验证身份');
        await verifyMyImBindIdentity({ password: imPassword, totpCode: imTotpCode.trim() || undefined });
      }
      const grant = await beginMyImBindAuthorization();
      return grant.authorizeUrl || grant.url || '';
    },
    onSuccess: (url) => {
      setImAuthDialog(null);
      setImPassword('');
      setImTotpCode('');
      if (url) {
        window.location.href = url;
      } else {
        toast.info('绑定授权已发起，请按企业微信提示完成扫码');
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '发起企微绑定失败')),
  });

  const imConfirmMutation = useMutation({
    mutationFn: confirmMyImBinding,
    onSuccess: async () => {
      toast.success('企业微信账号绑定成功');
      await queryClient.invalidateQueries({ queryKey: ['profile'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '确认绑定失败')),
  });

  const imUnbindMutation = useMutation({
    mutationFn: async () => {
      const binding = imOverviewQuery.data?.binding;
      if (!binding) throw new Error('当前无有效绑定记录');
      const status = await getMyImUnbindIdentityStatus();
      if (!status.verified) {
        if (!imPassword.trim()) throw new Error('请输入登录密码以验证身份');
        await verifyMyImUnbindIdentity({ password: imPassword, totpCode: imTotpCode.trim() || undefined });
      }
      await executeMyImUnbind({ mappingId: binding.mappingId, version: binding.version });
    },
    onSuccess: async () => {
      toast.success('已解除企业微信绑定');
      setImAuthDialog(null);
      setImPassword('');
      setImTotpCode('');
      await queryClient.invalidateQueries({ queryKey: ['profile'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '解除绑定失败')),
  });

  const profile = workspaceQuery.data?.profile;
  const [nickName, setNickName] = React.useState('');
  const [email, setEmail] = React.useState('');
  const [phone, setPhone] = React.useState('');

  React.useEffect(() => {
    if (profile) {
      setNickName(profile.nickName || '');
      setEmail(profile.email || '');
      setPhone(profile.phone || '');
    }
  }, [profile]);

  const [oldPassword, setOldPassword] = React.useState('');
  const [newPassword, setNewPassword] = React.useState('');
  const [confirmPassword, setConfirmPassword] = React.useState('');

  const saveProfileMutation = useMutation({
    mutationFn: () => updateMyProfile({ nickName, email, phone }),
    onSuccess: async () => {
      toast.success('个人资料已更新');
      await queryClient.invalidateQueries({ queryKey: ['profile', 'workspace'] });
      await refreshUser();
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新个人资料失败')),
  });

  const changePasswordMutation = useMutation({
    mutationFn: () => changeMyPassword({ oldPassword, newPassword }),
    onSuccess: () => {
      toast.success('密码修改成功');
      setOldPassword('');
      setNewPassword('');
      setConfirmPassword('');
    },
    onError: (err) => toast.error(getErrorMessage(err, '修改密码失败')),
  });

  const revokeGrantMutation = useMutation({
    mutationFn: (grant: OAuthGrantVO) => revokeMyOAuthGrant(grant.approveId, grant.version),
    onSuccess: async () => {
      toast.success('已撤销应用授权');
      await queryClient.invalidateQueries({ queryKey: ['profile', 'oauth-grants'] });
      await queryClient.invalidateQueries({ queryKey: ['profile', 'workspace'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '撤销授权失败')),
  });

  const handlePasswordSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    if (!oldPassword || !newPassword) {
      toast.warning('请完整填写原密码与新密码');
      return;
    }
    if (newPassword !== confirmPassword) {
      toast.warning('两次输入的新密码不一致');
      return;
    }
    changePasswordMutation.mutate();
  };

  const grantColumns: DataTableColumn<OAuthGrantVO>[] = [
    {
      key: 'clientName',
      title: '应用名称',
      render: (row) => (
        <div className="font-medium text-foreground">{row.clientName || row.clientKey || '-'}</div>
      ),
    },
    {
      key: 'scopes',
      title: '授权范围',
      render: (row) => (
        <div className="flex flex-wrap gap-1">
          {(row.scopes ?? []).map((scope) => (
            <Badge key={scope} tone="info">{scope}</Badge>
          ))}
        </div>
      ),
    },
    {
      key: 'approvedAt',
      title: '授权时间',
      render: (row) => <span className="text-muted-foreground">{row.approvedAt || '-'}</span>,
    },
    {
      key: 'expiresAt',
      title: '有效期至',
      render: (row) => <span className="text-muted-foreground">{row.expiresAt || '长期有效'}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      render: (row) => (
        <Button
          size="xs"
          variant="destructive"
          disabled={revokeGrantMutation.isPending}
          onClick={() => revokeGrantMutation.mutate(row)}
        >
          撤销授权
        </Button>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="个人中心与安全设置"
        subtitle="管理个人基础资料、登录密码、企业微信账号绑定、第三方 OAuth2 授权与桌面客户端偏好"
        badge={profile?.tenantName ? <Badge tone="info">{profile.tenantName}</Badge> : undefined}
        actions={
          <Button
            variant="outline"
            size="sm"
            onClick={() => void workspaceQuery.refetch()}
          >
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
        }
      />

      <div className="flex-1 space-y-4 overflow-y-auto p-4">
        <div className="grid grid-cols-1 gap-3 md:grid-cols-4">
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">登录账号</div>
                <div className="mt-0.5 text-sm font-semibold">{profile?.userName || '-'}</div>
              </div>
              <IconUser className="size-5 text-primary" stroke={1.75} />
            </CardContent>
          </Card>
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">两步验证 (TOTP)</div>
                <div className="mt-1">
                  <Badge tone={workspaceQuery.data?.totp?.enabled ? 'success' : 'warning'} dot>
                    {workspaceQuery.data?.totp?.enabled ? '已开启' : '未开启'}
                  </Badge>
                </div>
              </div>
              <IconShieldCheck className="size-5 text-emerald-600" stroke={1.75} />
            </CardContent>
          </Card>
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">企业 IM 账号</div>
                <div className="mt-1">
                  <Badge tone={workspaceQuery.data?.imBound ? 'success' : 'neutral'} dot>
                    {workspaceQuery.data?.imBound
                      ? workspaceQuery.data.imDisplayName || workspaceQuery.data.imExternalUserId || '已绑定'
                      : workspaceQuery.data?.imConfigured ? '未绑定' : '租户未接入'}
                  </Badge>
                </div>
              </div>
              <IconBrandWechat className="size-5 text-sky-600" stroke={1.75} />
            </CardContent>
          </Card>
          <Card>
            <CardContent className="flex items-center justify-between py-3">
              <div>
                <div className="text-xs text-muted-foreground">有效 OAuth2 授权</div>
                <div className="mt-0.5 text-lg font-semibold tabular-nums">
                  {workspaceQuery.data?.activeOauthGrantCount ?? 0}
                </div>
              </div>
              <IconKey className="size-5 text-violet-600" stroke={1.75} />
            </CardContent>
          </Card>
        </div>

        <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))}>
          <TabsList variant="tray">
            <TabsTrigger value="profile">个人资料</TabsTrigger>
            <TabsTrigger value="security">密码与安全</TabsTrigger>
            <TabsTrigger value="im">IM 绑定状态</TabsTrigger>
            <TabsTrigger value="oauth">第三方 OAuth2 授权</TabsTrigger>
            {isDesktopClient ? <TabsTrigger value="desktop">桌面客户端设置</TabsTrigger> : null}
          </TabsList>

          <TabsContent value="profile">
            <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
              <Card className="xl:col-span-8">
                <CardHeader>
                  <CardTitle>基础档案</CardTitle>
                  <CardDescription>修改后的昵称与联系方式将同步展示于审批单据和站内消息</CardDescription>
                </CardHeader>
                <CardContent className="space-y-3">
                  <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                    <div className="space-y-1">
                      <label className="text-xs font-medium text-muted-foreground">账号名</label>
                      <Input value={profile?.userName || ''} disabled />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs font-medium text-muted-foreground">所属部门</label>
                      <Input value={profile?.deptName || '未分配部门'} disabled />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs font-medium text-muted-foreground">姓名 / 昵称</label>
                      <Input value={nickName} onChange={(e) => setNickName(e.target.value)} placeholder="请输入昵称" />
                    </div>
                    <div className="space-y-1">
                      <label className="text-xs font-medium text-muted-foreground">联系电话</label>
                      <Input value={phone} onChange={(e) => setPhone(e.target.value)} placeholder="请输入手机号" />
                    </div>
                    <div className="space-y-1 sm:col-span-2">
                      <label className="text-xs font-medium text-muted-foreground">电子邮箱</label>
                      <Input value={email} onChange={(e) => setEmail(e.target.value)} placeholder="name@company.com" />
                    </div>
                  </div>
                  <div className="pt-2">
                    <Button
                      disabled={saveProfileMutation.isPending}
                      onClick={() => saveProfileMutation.mutate()}
                    >
                      保存个人资料
                    </Button>
                  </div>
                </CardContent>
              </Card>

              <Card className="xl:col-span-4">
                <CardHeader>
                  <CardTitle>账号归属与同步说明</CardTitle>
                  <CardDescription>当前登录态关联的租户与安全配置概览</CardDescription>
                </CardHeader>
                <CardContent className="space-y-2.5 text-xs">
                  <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2">
                    <span className="text-muted-foreground">所属企业租户</span>
                    <span className="font-medium text-foreground">{profile?.tenantName || '-'}</span>
                  </div>
                  <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2">
                    <span className="text-muted-foreground">所属组织部门</span>
                    <span className="font-medium text-foreground">{profile?.deptName || '未分配部门'}</span>
                  </div>
                  <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2">
                    <span className="text-muted-foreground">企业微信状态</span>
                    <Badge tone={workspaceQuery.data?.imBound ? 'success' : 'neutral'} dot>
                      {workspaceQuery.data?.imBound ? '已绑定' : '未绑定'}
                    </Badge>
                  </div>
                  <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2">
                    <span className="text-muted-foreground">两步验证 (TOTP)</span>
                    <Badge tone={workspaceQuery.data?.totp?.enabled ? 'success' : 'warning'} dot>
                      {workspaceQuery.data?.totp?.enabled ? '已开启' : '未开启'}
                    </Badge>
                  </div>
                </CardContent>
              </Card>
            </div>
          </TabsContent>

          <TabsContent value="security">
            <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
              <Card className="xl:col-span-7">
                <CardHeader>
                  <CardTitle>修改登录密码</CardTitle>
                  <CardDescription>建议定期更换高强度密码，避免与其他外部平台共用口令</CardDescription>
                </CardHeader>
                <CardContent>
                  <form onSubmit={handlePasswordSubmit} className="space-y-3">
                    <div className="space-y-1">
                      <label className="text-xs font-medium text-muted-foreground">当前密码</label>
                      <Input
                        type="password"
                        value={oldPassword}
                        onChange={(e) => setOldPassword(e.target.value)}
                        placeholder="请输入当前登录密码"
                      />
                    </div>
                    <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                      <div className="space-y-1">
                        <label className="text-xs font-medium text-muted-foreground">新密码</label>
                        <Input
                          type="password"
                          value={newPassword}
                          onChange={(e) => setNewPassword(e.target.value)}
                          placeholder="请输入新密码"
                        />
                      </div>
                      <div className="space-y-1">
                        <label className="text-xs font-medium text-muted-foreground">确认新密码</label>
                        <Input
                          type="password"
                          value={confirmPassword}
                          onChange={(e) => setConfirmPassword(e.target.value)}
                          placeholder="请再次输入新密码"
                        />
                      </div>
                    </div>
                    <div className="pt-2">
                      <Button type="submit" disabled={changePasswordMutation.isPending}>
                        <IconLock className="size-3.5" stroke={1.75} />
                        更新密码
                      </Button>
                    </div>
                  </form>
                </CardContent>
              </Card>

              <Card className="xl:col-span-5">
                <CardHeader>
                  <CardTitle>账号安全基线</CardTitle>
                  <CardDescription>当前账号多因素认证与外部授权状态</CardDescription>
                </CardHeader>
                <CardContent className="space-y-2.5 text-xs">
                  <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2.5">
                    <div>
                      <div className="font-medium text-foreground">两步验证（TOTP 动态码）</div>
                      <div className="mt-0.5 text-muted-foreground">登录及敏感核验时启用动态口令二次保护</div>
                    </div>
                    <Badge tone={workspaceQuery.data?.totp?.enabled ? 'success' : 'warning'} dot>
                      {workspaceQuery.data?.totp?.enabled ? '已开启' : '未开启'}
                    </Badge>
                  </div>
                  <div className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2.5">
                    <div>
                      <div className="font-medium text-foreground">已授权第三方应用</div>
                      <div className="mt-0.5 text-muted-foreground">可随时在「第三方 OAuth2 授权」标签页撤销</div>
                    </div>
                    <Badge tone="info">{workspaceQuery.data?.activeOauthGrantCount ?? 0} 个</Badge>
                  </div>
                  <div className="rounded-[6px] border border-border bg-muted/30 px-3 py-2.5 leading-relaxed text-muted-foreground">
                    密码修改成功后，当前会话及关联终端凭据会按企业安全策略刷新，建议使用包含大小写字母与数字的组合口令。
                  </div>
                </CardContent>
              </Card>
            </div>
          </TabsContent>

          <TabsContent value="im">
            <div className="grid grid-cols-1 gap-4 xl:grid-cols-12">
              <Card className="xl:col-span-8">
                <CardHeader>
                  <CardTitle>企业即时通讯绑定</CardTitle>
                  <CardDescription>绑定企业微信后可接收审批卡片消息并支持单点登录</CardDescription>
                </CardHeader>
                <CardContent className="space-y-3 text-[13px]">
                  <div className="flex flex-wrap items-center justify-between gap-3 rounded-[6px] border border-border px-3.5 py-3">
                    <div>
                      <div className="font-medium text-foreground">企业微信 (WeCom)</div>
                      <div className="mt-0.5 text-xs text-muted-foreground">
                        {imOverviewQuery.data?.binding
                          ? `已绑定外部账号：${imOverviewQuery.data.binding.externalAccount}（方式：${imOverviewQuery.data.binding.bindType}）`
                          : imOverviewQuery.data?.canBind
                            ? '当前账号尚未绑定企业微信，点击右侧按钮完成身份验证并扫码绑定'
                            : imOverviewQuery.data?.message || (workspaceQuery.data?.imConfigured ? '当前暂不支持自助绑定' : '当前租户尚未启用企业微信集成配置')}
                      </div>
                    </div>
                    <div className="flex items-center gap-2">
                      <Badge tone={imOverviewQuery.data?.binding || workspaceQuery.data?.imBound ? 'success' : 'neutral'}>
                        {imOverviewQuery.data?.binding || workspaceQuery.data?.imBound ? '已绑定' : '未绑定'}
                      </Badge>
                      {imOverviewQuery.data?.canBind ? (
                        <Button size="xs" onClick={() => setImAuthDialog('bind')}>
                          立即扫码绑定
                        </Button>
                      ) : null}
                      {imOverviewQuery.data?.canUnbind ? (
                        <Button size="xs" variant="destructive" onClick={() => setImAuthDialog('unbind')}>
                          解除绑定
                        </Button>
                      ) : null}
                    </div>
                  </div>
                  {imPendingQuery.data ? (
                    <div className="flex items-center justify-between rounded-[6px] border border-primary/40 bg-primary/5 px-3.5 py-2.5 text-xs">
                      <span>检测到待确认的企业微信身份：{imPendingQuery.data.name || imPendingQuery.data.externalAccount || '已扫码成员'}</span>
                      <Button size="xs" disabled={imConfirmMutation.isPending} onClick={() => imConfirmMutation.mutate()}>
                        确认绑定此账号
                      </Button>
                    </div>
                  ) : null}
                  {imOverviewQuery.data?.unbindMessage ? (
                    <div className="text-xs text-muted-foreground">{imOverviewQuery.data.unbindMessage}</div>
                  ) : null}
                </CardContent>
              </Card>

              <Card className="xl:col-span-4">
                <CardHeader>
                  <CardTitle>集成能力说明</CardTitle>
                  <CardDescription>绑定外部企业通信账号后的联动范围</CardDescription>
                </CardHeader>
                <CardContent className="space-y-2 text-xs text-muted-foreground">
                  <div className="rounded-[6px] border border-border px-3 py-2">
                    <div className="font-medium text-foreground">审批与待办卡片推送</div>
                    <div className="mt-0.5">流程待办、催办与公告变更实时触达企业微信工作通知</div>
                  </div>
                  <div className="rounded-[6px] border border-border px-3 py-2">
                    <div className="font-medium text-foreground">单点登录与身份核验</div>
                    <div className="mt-0.5">支持扫码免密快捷登录，绑定与解绑均须通过密码或动态码二次校验</div>
                  </div>
                </CardContent>
              </Card>
            </div>
          </TabsContent>

          <TabsContent value="oauth">
            <DataTablePro
              columns={grantColumns}
              data={grantsQuery.data?.items ?? []}
              rowKey={(row) => row.approveId}
              loading={grantsQuery.isLoading}
              emptyTitle="暂无已授权的第三方应用"
              emptyDescription="通过 OAuth2 授权登录外部应用后将在此列出，支持随时撤销"
            />
          </TabsContent>

          {isDesktopClient ? (
            <TabsContent value="desktop">
              <DesktopSettingsPanel />
            </TabsContent>
          ) : null}
        </Tabs>
      </div>

      <Dialog open={Boolean(imAuthDialog)} onOpenChange={(open) => { if (!open) setImAuthDialog(null); }}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>{imAuthDialog === 'bind' ? '企业微信绑定身份核验' : '解除企业微信绑定身份核验'}</DialogTitle>
            <DialogDescription>
              为保障账号安全，{imAuthDialog === 'bind' ? '发起企业微信扫码绑定' : '解除现有企业微信绑定'}前请先验证当前登录密码。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">当前登录密码 *</label>
              <Input type="password" value={imPassword} onChange={(e) => setImPassword(e.target.value)} />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">两步验证码 TOTP（如已开启）</label>
              <Input value={imTotpCode} onChange={(e) => setImTotpCode(e.target.value)} placeholder="6 位动态码" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setImAuthDialog(null)}>取消</Button>
            <Button
              disabled={imBindMutation.isPending || imUnbindMutation.isPending}
              onClick={() => (imAuthDialog === 'bind' ? imBindMutation.mutate() : imUnbindMutation.mutate())}
            >
              {imAuthDialog === 'bind' ? '验证并前往授权' : '验证并解除绑定'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

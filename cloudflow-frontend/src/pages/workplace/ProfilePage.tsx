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
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  changeMyPassword,
  getProfileWorkspace,
  updateMyProfile,
} from '@/services/auth/session';
import {
  getMyOAuthGrants,
  revokeMyOAuthGrant,
  type OAuthGrantVO,
} from '@/services/system/integration';
import { getErrorMessage } from '@/utils/errorMessage';

export default function ProfilePage() {
  const { refreshUser } = useAuth();
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = React.useState('profile');

  const workspaceQuery = useQuery({
    queryKey: ['profile', 'workspace'],
    queryFn: getProfileWorkspace,
  });

  const grantsQuery = useQuery({
    queryKey: ['profile', 'oauth-grants'],
    queryFn: () => getMyOAuthGrants({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'oauth',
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
          <TabsList>
            <TabsTrigger value="profile">个人资料</TabsTrigger>
            <TabsTrigger value="security">密码与安全</TabsTrigger>
            <TabsTrigger value="im">IM 绑定状态</TabsTrigger>
            <TabsTrigger value="oauth">第三方 OAuth2 授权</TabsTrigger>
          </TabsList>

          <TabsContent value="profile">
            <Card className="max-w-2xl">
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
          </TabsContent>

          <TabsContent value="security">
            <Card className="max-w-xl">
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
                  <div className="pt-2">
                    <Button type="submit" disabled={changePasswordMutation.isPending}>
                      <IconLock className="size-3.5" stroke={1.75} />
                      更新密码
                    </Button>
                  </div>
                </form>
              </CardContent>
            </Card>
          </TabsContent>

          <TabsContent value="im">
            <Card className="max-w-2xl">
              <CardHeader>
                <CardTitle>企业即时通讯绑定</CardTitle>
                <CardDescription>绑定企业微信后可接收审批卡片消息并支持单点登录</CardDescription>
              </CardHeader>
              <CardContent className="space-y-2 text-[13px]">
                <div className="flex items-center justify-between rounded-[6px] border border-border px-3.5 py-2.5">
                  <div>
                    <div className="font-medium text-foreground">企业微信 (WeCom)</div>
                    <div className="text-xs text-muted-foreground">
                      {workspaceQuery.data?.imBound
                        ? `已绑定外部账号：${workspaceQuery.data.imExternalUserId || '-'}`
                        : workspaceQuery.data?.imConfigured
                          ? '当前账号尚未完成企微绑定，请联系管理员在 IM 集成中心同步或扫码绑定'
                          : '当前租户尚未启用企业微信集成配置'}
                    </div>
                  </div>
                  <Badge tone={workspaceQuery.data?.imBound ? 'success' : 'neutral'}>
                    {workspaceQuery.data?.imBound ? '已绑定' : '未绑定'}
                  </Badge>
                </div>
              </CardContent>
            </Card>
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
        </Tabs>
      </div>
    </div>
  );
}

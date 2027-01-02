import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAlertTriangle,
  IconKey,
  IconMailForward,
  IconPlus,
  IconRefresh,
  IconUserOff,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  disablePortalUser,
  getPortalReadiness,
  getPortalUserPage,
  invitePortalUser,
  resendPortalUserInvite,
  resetPortalUserPassword,
  type PortalUserVO,
} from '@/services/system/integration';
import { getErrorMessage } from '@/utils/errorMessage';
import { COMMON_STATUS_LABELS, labelOf } from '@/lib/enum-labels';

export default function PortalAccountPage() {
  const queryClient = useQueryClient();
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);
  const [keyword, setKeyword] = React.useState('');
  const [inviteOpen, setInviteOpen] = React.useState(false);
  const [disableTarget, setDisableTarget] = React.useState<PortalUserVO | null>(null);
  const [contactId, setContactId] = React.useState<number | undefined>(undefined);
  const [contactLabel, setContactLabel] = React.useState('');
  const [loginAccount, setLoginAccount] = React.useState('');

  const readinessQuery = useQuery({
    queryKey: ['integration', 'portal-users', 'readiness'],
    queryFn: () => getPortalReadiness(),
    staleTime: 60_000,
  });

  const query = useQuery({
    queryKey: ['integration', 'portal-users', pageNum, pageSize, keyword],
    queryFn: () => getPortalUserPage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
  });

  const inviteMutation = useMutation({
    mutationFn: () => {
      if (!contactId || contactId <= 0) {
        return Promise.reject(new Error('请先选择 CRM 客户联系人'));
      }
      return invitePortalUser({
        contactId,
        loginAccount: loginAccount.trim(),
      });
    },
    onSuccess: async () => {
      toast.success('已向客户联系人发送门户激活邀请');
      setInviteOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['integration', 'portal-users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发送邀请失败')),
  });

  const resendMutation = useMutation({
    mutationFn: (row: PortalUserVO) => resendPortalUserInvite(row.portalUserId, row.version),
    onSuccess: async () => {
      toast.success('激活邮件已重发');
      await queryClient.invalidateQueries({ queryKey: ['integration', 'portal-users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '重发失败')),
  });

  const resetPwdMutation = useMutation({
    mutationFn: (row: PortalUserVO) => resetPortalUserPassword(row.portalUserId, row.version),
    onSuccess: async () => {
      toast.success('已触发密码重置并重新发送激活邀请');
      await queryClient.invalidateQueries({ queryKey: ['integration', 'portal-users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '重置密码失败')),
  });

  const disableMutation = useMutation({
    mutationFn: (row: PortalUserVO) => disablePortalUser(row.portalUserId, row.version),
    onSuccess: async () => {
      toast.success('门户账号已禁用');
      setDisableTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['integration', 'portal-users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '禁用失败')),
  });

  const portalRows = query.data?.items ?? [];
  const activePortalCount = React.useMemo(
    () => portalRows.filter((row) => row.status === 'ACTIVE').length,
    [portalRows],
  );
  const pendingPortalCount = React.useMemo(
    () => portalRows.filter((row) => row.status === 'PENDING').length,
    [portalRows],
  );
  const failedDeliveryCount = React.useMemo(
    () => portalRows.filter((row) => row.deliveryStatus === 'FAILED').length,
    [portalRows],
  );

  const columns: DataTableColumn<PortalUserVO>[] = [
    {
      key: 'loginAccount',
      title: '门户账号 / 脱敏邮箱',
      render: (row) => (
        <div>
          <div className="font-medium">{row.loginAccount}</div>
          <div className="text-xs text-muted-foreground">{row.emailMask || '-'}</div>
        </div>
      ),
    },
    {
      key: 'deliveryStatus',
      title: '邀请投递状态',
      render: (row) => (
        <div className="space-y-0.5">
          <Badge tone={row.deliveryStatus === 'SUCCESS' ? 'success' : row.deliveryStatus === 'FAILED' ? 'danger' : 'info'}>
            {row.deliveryStatus || '-'}
          </Badge>
          {row.pendingReason ? (
            <div className="max-w-[260px] truncate text-[11px] text-muted-foreground" title={row.pendingReason}>
              {row.pendingReason}
            </div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => (
        <Badge tone={row.status === 'ACTIVE' ? 'success' : row.status === 'PENDING' ? 'info' : 'neutral'} dot>
          {labelOf(row.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    {
      key: 'lastLoginTime',
      title: '最近登录',
      width: 165,
      render: (row) => <span className="text-muted-foreground">{row.lastLoginTime || '-'}</span>,
    },
    {
      key: 'actions',
      title: '操作',
      width: 150,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button
            size="icon-xs"
            variant="ghost"
            title="重发邀请"
            disabled={row.status !== 'PENDING'}
            onClick={() => resendMutation.mutate(row)}
          >
            <IconMailForward className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="重设密码并重新邀请" onClick={() => resetPwdMutation.mutate(row)}>
            <IconKey className="size-3.5" />
          </Button>
          <Button
            size="icon-xs"
            variant="ghost"
            title="禁用账号"
            disabled={row.status === 'DISABLED'}
            onClick={() => setDisableTarget(row)}
          >
            <IconUserOff className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const readinessUnavailable = readinessQuery.data && !readinessQuery.data.available;

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="客户门户账号管理"
        subtitle="向外部客户联系人发放自助门户激活邀请、追踪邮件投递状态并管控外部访问生命周期"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button
              size="sm"
              onClick={() => {
                setContactId(undefined);
                setContactLabel('');
                setLoginAccount('');
                setInviteOpen(true);
              }}
            >
              <IconPlus className="size-3.5" />
              邀请门户账号
            </Button>
          </>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => {
              setKeyword(e.target.value);
              setPageNum(1);
            }}
            placeholder="搜索登录账号或邮箱…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        {readinessUnavailable ? (
          <div className="flex items-center gap-2 rounded-[8px] border border-amber-500/30 bg-amber-500/10 px-3.5 py-2.5 text-xs text-amber-800 dark:text-amber-300">
            <IconAlertTriangle className="size-4 shrink-0" />
            <span>
              邮件投递通道未就绪：{readinessQuery.data?.reason || '请先在消息治理中配置可用邮件通道，否则激活邀请无法自动发出。'}
            </span>
          </div>
        ) : null}

        <KpiBoard
          items={[
            { id: 'total', label: '门户账号总数', value: query.data?.total ?? portalRows.length, tone: 'info' },
            { id: 'active', label: '已激活可用', value: activePortalCount, tone: 'success' },
            { id: 'pending', label: '待客户激活', value: pendingPortalCount, tone: 'warning' },
            { id: 'failed', label: '邀请投递异常', value: failedDeliveryCount, tone: failedDeliveryCount > 0 ? 'danger' : 'default' },
          ]}
        />

        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={portalRows}
          rowKey={(row) => row.portalUserId}
          loading={query.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={query.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => {
            setPageSize(size);
            setPageNum(1);
          }}
        />
      </div>

      <Dialog open={inviteOpen} onOpenChange={setInviteOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>邀请客户门户账号</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">选择 CRM 客户联系人 *</label>
              <BusinessEntityPicker
                entityType="contact"
                placeholder="搜索客户名称或联系人姓名…"
                value={contactId}
                selectedLabel={contactLabel}
                onChange={(id, opt) => {
                  setContactId(id);
                  setContactLabel(opt?.label ?? '');
                }}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">门户登录账号 *</label>
              <Input
                value={loginAccount}
                onChange={(e) => setLoginAccount(e.target.value)}
                placeholder="例如：customer.zhang 或联系人邮箱"
                maxLength={100}
              />
              <p className="text-[11px] text-muted-foreground">
                激活链接将发送至所选 CRM 联系人的备案邮箱，客户设置密码后即可登录门户。
              </p>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setInviteOpen(false)}>
              取消
            </Button>
            <Button
              disabled={!contactId || !loginAccount.trim() || inviteMutation.isPending}
              onClick={() => inviteMutation.mutate()}
            >
              发送邀请
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(disableTarget)}
        onOpenChange={(open) => { if (!open) setDisableTarget(null); }}
        title="禁用客户门户账号"
        description={`确定禁用门户账号「${disableTarget?.loginAccount ?? ''}」吗？禁用后客户将无法登录外部自助门户。`}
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

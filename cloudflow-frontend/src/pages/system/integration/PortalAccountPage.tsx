import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconKey, IconMailForward, IconPlus, IconRefresh, IconUserOff } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  disablePortalUser,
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
  const [email, setEmail] = React.useState('');
  const [displayName, setDisplayName] = React.useState('');

  const query = useQuery({
    queryKey: ['integration', 'portal-users', pageNum, pageSize, keyword],
    queryFn: () => getPortalUserPage({ pageNum, pageSize, keyword: keyword.trim() || undefined }),
  });

  const inviteMutation = useMutation({
    mutationFn: () => invitePortalUser({ email: email.trim(), displayName: displayName.trim() || undefined }),
    onSuccess: async () => {
      toast.success('已向客户发送门户激活邀请');
      setInviteOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['integration', 'portal-users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发送邀请失败')),
  });

  const resendMutation = useMutation({
    mutationFn: (row: PortalUserVO) => resendPortalUserInvite(row.id, row.version),
    onSuccess: () => toast.success('激活邮件已重发'),
    onError: (err) => toast.error(getErrorMessage(err, '重发失败')),
  });

  const resetPwdMutation = useMutation({
    mutationFn: (row: PortalUserVO) => resetPortalUserPassword(row.id, row.version),
    onSuccess: () => toast.success('已触发密码重置通知'),
    onError: (err) => toast.error(getErrorMessage(err, '重置密码失败')),
  });

  const disableMutation = useMutation({
    mutationFn: (row: PortalUserVO) => disablePortalUser(row.id, row.version),
    onSuccess: async () => {
      toast.success('门户账号已禁用');
      await queryClient.invalidateQueries({ queryKey: ['integration', 'portal-users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '禁用失败')),
  });

  const columns: DataTableColumn<PortalUserVO>[] = [
    {
      key: 'email',
      title: '登录邮箱 / 联系人',
      render: (row) => (
        <div>
          <div className="font-medium">{row.email}</div>
          <div className="text-xs text-muted-foreground">{row.contactName || row.customerName || '-'}</div>
        </div>
      ),
    },
    { key: 'customerName', title: '归属客户', render: (row) => <span>{row.customerName || '-'}</span> },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => (
        <Badge tone={row.status === 'ACTIVE' ? 'success' : row.status === 'INVITED' ? 'info' : 'neutral'} dot>
          {labelOf(row.status, COMMON_STATUS_LABELS)}
        </Badge>
      ),
    },
    { key: 'lastLoginTime', title: '最近登录', width: 165, render: (row) => <span className="text-muted-foreground">{row.lastLoginTime || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 150,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="重发邀请" onClick={() => resendMutation.mutate(row)}>
            <IconMailForward className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="重置密码" onClick={() => resetPwdMutation.mutate(row)}>
            <IconKey className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="禁用账号" onClick={() => disableMutation.mutate(row)}>
            <IconUserOff className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="客户门户账号管理"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void query.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => { setEmail(''); setDisplayName(''); setInviteOpen(true); }}>
              <IconPlus className="size-3.5" />
              邀请门户账号
            </Button>
          </>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => { setKeyword(e.target.value); setPageNum(1); }}
            placeholder="搜索邮箱、联系人或客户名…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={query.data?.items ?? []}
          rowKey={(row) => row.id}
          loading={query.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={query.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
        />
      </div>

      <Dialog open={inviteOpen} onOpenChange={setInviteOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>邀请客户门户账号</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">客户邮箱</label>
              <Input value={email} onChange={(e) => setEmail(e.target.value)} placeholder="contact@customer.com" />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">显示姓名（选填）</label>
              <Input value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setInviteOpen(false)}>取消</Button>
            <Button disabled={!email.trim() || inviteMutation.isPending} onClick={() => inviteMutation.mutate()}>发送邀请</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBuilding,
  IconChevronDown,
  IconChevronRight,
  IconEdit,
  IconEye,
  IconKey,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { OrgChart, type OrgChartNode } from '@/components/ui/org-chart';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { SensitiveRevealText } from '@/components/ui/sensitive-reveal';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import { cn } from '@/lib/utils';
import { ROLE_NAME_LABELS, labelOf } from '@/lib/enum-labels';
import {
  changeUserStatus,
  createDept,
  createPost,
  createUser,
  deleteDept,
  deletePosts,
  deleteUsers,
  getDeptTree,
  getPostOptions,
  getPostPage,
  getUserPage,
  getUserSensitive,
  resetUserPassword,
  updateDept,
  updatePost,
  updateUser,
  type SysDeptTreeVO,
  type SysPostVO,
  type SysUserVO,
} from '@/services/system/organization';
import { getRoleOptions } from '@/services/system/access';
import { getErrorMessage } from '@/utils/errorMessage';

function flattenDepts(nodes: SysDeptTreeVO[], level = 0): Array<{ dept: SysDeptTreeVO; level: number }> {
  const out: Array<{ dept: SysDeptTreeVO; level: number }> = [];
  for (const node of nodes) {
    out.push({ dept: node, level });
    if (node.children?.length) {
      out.push(...flattenDepts(node.children, level + 1));
    }
  }
  return out;
}

export default function OrganizationUsersPage({ defaultTab = 'users' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuth();
  const canRevealUserContact = hasPermission('system:user:query');
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['users', 'orgchart', 'posts']);
  const [loadingPlaintextForEdit, setLoadingPlaintextForEdit] = React.useState(false);

  // 部门树状态
  const [selectedDeptId, setSelectedDeptId] = React.useState<number | undefined>(undefined);
  const [collapsedDepts, setCollapsedDepts] = React.useState<Record<number, boolean>>({});
  const [deptDialogOpen, setDeptDialogOpen] = React.useState(false);
  const [editingDept, setEditingDept] = React.useState<SysDeptTreeVO | null>(null);
  const [deptForm, setDeptForm] = React.useState({ parentId: 0, deptName: '', orderNum: 0, phone: '', email: '', status: '0' });

  // 用户列表状态
  const [userPageNum, setUserPageNum] = React.useState(1);
  const [userPageSize, setUserPageSize] = React.useState(20);
  const [userKeyword, setUserKeyword] = React.useState('');
  const [userStatus, setUserStatus] = React.useState('ALL');
  const [userDialogOpen, setUserDialogOpen] = React.useState(false);
  const [editingUser, setEditingUser] = React.useState<SysUserVO | null>(null);
  const [userForm, setUserForm] = React.useState({
    userName: '',
    nickName: '',
    password: '',
    deptId: '' as string,
    phonenumber: '',
    email: '',
    status: '0',
    roleIds: [] as number[],
    postIds: [] as number[],
  });

  // 重置密码弹窗
  const [pwdUser, setPwdUser] = React.useState<SysUserVO | null>(null);
  const [newPwd, setNewPwd] = React.useState('');

  // 岗位列表状态
  const [postPageNum, setPostPageNum] = React.useState(1);
  const [postPageSize, setPostPageSize] = React.useState(20);
  const [postKeyword, setPostKeyword] = React.useState('');
  const [postDialogOpen, setPostDialogOpen] = React.useState(false);
  const [editingPost, setEditingPost] = React.useState<SysPostVO | null>(null);
  const [postForm, setPostForm] = React.useState({ postCode: '', postName: '', postSort: 0, status: '0', remark: '' });

  // 二次确认删除状态
  const [deleteTarget, setDeleteTarget] = React.useState<
    | { kind: 'dept'; dept: SysDeptTreeVO }
    | { kind: 'user'; user: SysUserVO }
    | { kind: 'post'; post: SysPostVO }
    | null
  >(null);

  const deptTreeQuery = useQuery({ queryKey: ['org', 'dept-tree'], queryFn: () => getDeptTree() });
  const roleOptionsQuery = useQuery({ queryKey: ['org', 'role-options'], queryFn: getRoleOptions });
  const postOptionsQuery = useQuery({ queryKey: ['org', 'post-options'], queryFn: getPostOptions });

  const userPageQuery = useQuery({
    queryKey: ['org', 'users', userPageNum, userPageSize, selectedDeptId, userKeyword, userStatus],
    queryFn: () =>
      getUserPage({
        pageNum: userPageNum,
        pageSize: userPageSize,
        deptId: selectedDeptId,
        userName: userKeyword.trim() || undefined,
        status: userStatus === 'ALL' ? undefined : userStatus,
      }),
  });

  const postPageQuery = useQuery({
    queryKey: ['org', 'posts', postPageNum, postPageSize, postKeyword],
    queryFn: () =>
      getPostPage({
        pageNum: postPageNum,
        pageSize: postPageSize,
        postName: postKeyword.trim() || undefined,
      }),
    enabled: activeTab === 'posts',
  });

  const flatDepts = React.useMemo(() => flattenDepts(deptTreeQuery.data ?? []), [deptTreeQuery.data]);
  const selectedDept = React.useMemo(
    () => flatDepts.find((item) => item.dept.deptId === selectedDeptId)?.dept ?? null,
    [flatDepts, selectedDeptId],
  );

  const saveDeptMutation = useMutation({
    mutationFn: async () => {
      if (editingDept) {
        await updateDept({ ...deptForm, deptId: editingDept.deptId, version: editingDept.version });
      } else {
        await createDept(deptForm);
      }
    },
    onSuccess: async () => {
      toast.success(editingDept ? '部门已更新' : '部门已创建');
      setDeptDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['org', 'dept-tree'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存部门失败')),
  });

  const deleteDeptMutation = useMutation({
    mutationFn: (deptId: number) => deleteDept(deptId),
    onSuccess: async () => {
      toast.success('部门已删除');
      setDeleteTarget(null);
      if (selectedDeptId) setSelectedDeptId(undefined);
      await queryClient.invalidateQueries({ queryKey: ['org', 'dept-tree'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除部门失败')),
  });

  const saveUserMutation = useMutation({
    mutationFn: async () => {
      const payload = {
        userId: editingUser?.userId,
        userName: userForm.userName.trim(),
        nickName: userForm.nickName.trim(),
        password: editingUser ? undefined : userForm.password,
        deptId: userForm.deptId ? Number(userForm.deptId) : undefined,
        phonenumber: userForm.phonenumber.trim() || undefined,
        email: userForm.email.trim() || undefined,
        status: userForm.status,
        roleIds: userForm.roleIds,
        postIds: userForm.postIds,
        version: editingUser?.version,
      };
      if (editingUser) {
        await updateUser(payload);
      } else {
        await createUser(payload);
      }
    },
    onSuccess: async () => {
      toast.success(editingUser ? '用户已更新' : '用户已创建');
      setUserDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['org', 'users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存用户失败')),
  });

  const toggleUserStatusMutation = useMutation({
    mutationFn: ({ user, status }: { user: SysUserVO; status: string }) => changeUserStatus(user, status),
    onSuccess: async () => {
      toast.success('账号状态已更新');
      await queryClient.invalidateQueries({ queryKey: ['org', 'users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新状态失败')),
  });

  const deleteUserMutation = useMutation({
    mutationFn: (userId: number) => deleteUsers([userId]),
    onSuccess: async () => {
      toast.success('用户已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['org', 'users'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除用户失败')),
  });

  const resetPwdMutation = useMutation({
    mutationFn: () => resetUserPassword(pwdUser!.userId, newPwd),
    onSuccess: () => {
      toast.success('密码重置成功');
      setPwdUser(null);
      setNewPwd('');
    },
    onError: (err) => toast.error(getErrorMessage(err, '重置密码失败')),
  });

  const savePostMutation = useMutation({
    mutationFn: async () => {
      if (editingPost) {
        await updatePost({ ...postForm, postId: editingPost.postId, version: editingPost.version });
      } else {
        await createPost(postForm);
      }
    },
    onSuccess: async () => {
      toast.success(editingPost ? '岗位已更新' : '岗位已创建');
      setPostDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['org', 'posts'] });
      await queryClient.invalidateQueries({ queryKey: ['org', 'post-options'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存岗位失败')),
  });

  const deletePostMutation = useMutation({
    mutationFn: (postId: number) => deletePosts([postId]),
    onSuccess: async () => {
      toast.success('岗位已删除');
      setDeleteTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['org', 'posts'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除岗位失败')),
  });

  const openCreateUser = () => {
    setEditingUser(null);
    setUserForm({
      userName: '',
      nickName: '',
      password: '',
      deptId: selectedDeptId ? String(selectedDeptId) : '',
      phonenumber: '',
      email: '',
      status: '0',
      roleIds: [],
      postIds: [],
    });
    setUserDialogOpen(true);
  };

  const openEditUser = (row: SysUserVO) => {
    setEditingUser(row);
    setUserForm({
      userName: row.userName,
      nickName: row.nickName,
      password: '',
      deptId: row.deptId ? String(row.deptId) : '',
      phonenumber: row.phonenumber || '',
      email: row.email || '',
      status: row.status || '0',
      roleIds: row.roleIds ?? [],
      postIds: row.postIds ?? [],
    });
    setUserDialogOpen(true);
  };

  const handleLoadEditPlaintext = async () => {
    if (!editingUser) return;
    setLoadingPlaintextForEdit(true);
    try {
      const sensitive = await getUserSensitive(editingUser.userId);
      setUserForm((prev) => ({
        ...prev,
        phonenumber: sensitive.phonenumber ?? prev.phonenumber,
        email: sensitive.email ?? prev.email,
      }));
      toast.info('已加载用户联系方式明文，本次查看已记入审计日志');
    } catch (err) {
      toast.error(getErrorMessage(err, '加载联系方式明文失败'));
    } finally {
      setLoadingPlaintextForEdit(false);
    }
  };

  const renderDeptNodes = (nodes: SysDeptTreeVO[], depth = 0): React.ReactNode =>
    nodes.map((node) => {
      const hasChildren = Boolean(node.children?.length);
      const isCollapsed = collapsedDepts[node.deptId] ?? false;
      const active = selectedDeptId === node.deptId;
      return (
        <div key={node.deptId}>
          <div
            style={{ paddingLeft: `${depth * 14 + 8}px` }}
            className={cn(
              'group flex h-8 items-center justify-between gap-1 rounded-[6px] pr-1.5 text-xs transition-colors',
              active
                ? 'bg-primary/10 font-medium text-primary ring-1 ring-primary/20'
                : 'text-foreground hover:bg-muted/80',
            )}
          >
            <button
              type="button"
              onClick={() => { setSelectedDeptId(node.deptId); setUserPageNum(1); }}
              className="flex min-w-0 flex-1 cursor-pointer items-center gap-1.5 text-left"
            >
              {hasChildren ? (
                <span
                  onClick={(e) => {
                    e.stopPropagation();
                    setCollapsedDepts((prev) => ({ ...prev, [node.deptId]: !isCollapsed }));
                  }}
                  className="text-slate-400 hover:text-foreground"
                >
                  {isCollapsed ? <IconChevronRight className="size-3.5" /> : <IconChevronDown className="size-3.5" />}
                </span>
              ) : (
                <span className="size-3.5 shrink-0" />
              )}
              <IconBuilding className="size-3.5 shrink-0 text-slate-400" stroke={1.75} />
              <span className="truncate">{node.deptName}</span>
              {typeof node.memberCount === 'number' ? (
                <span className="text-[11px] text-slate-400 tabular-nums">({node.memberCount})</span>
              ) : null}
            </button>
            <div className="hidden shrink-0 items-center gap-0.5 group-hover:flex">
              <Button
                size="icon-xs"
                variant="ghost"
                title="编辑部门"
                onClick={() => {
                  setEditingDept(node);
                  setDeptForm({
                    parentId: node.parentId ?? 0,
                    deptName: node.deptName,
                    orderNum: node.orderNum ?? 0,
                    phone: node.phone || '',
                    email: node.email || '',
                    status: node.status || '0',
                  });
                  setDeptDialogOpen(true);
                }}
              >
                <IconEdit className="size-3" />
              </Button>
              <Button
                size="icon-xs"
                variant="ghost"
                title="删除部门"
                onClick={() => setDeleteTarget({ kind: 'dept', dept: node })}
              >
                <IconTrash className="size-3 text-destructive" />
              </Button>
            </div>
          </div>
          {hasChildren && !isCollapsed ? renderDeptNodes(node.children!, depth + 1) : null}
        </div>
      );
    });

  const userColumns: DataTableColumn<SysUserVO>[] = [
    {
      key: 'userName',
      title: '账号 / 姓名',
      render: (row) => (
        <div>
          <div className="font-medium text-foreground">{row.nickName}</div>
          <div className="text-xs text-muted-foreground">{row.userName}</div>
        </div>
      ),
    },
    {
      key: 'deptName',
      title: '部门',
      render: (row) => <span>{row.deptName || '-'}</span>,
    },
    {
      key: 'roles',
      title: '角色',
      render: (row) => (
        <div className="flex flex-wrap gap-1">
          {(row.roleNames ?? []).length > 0
            ? row.roleNames!.map((r) => <Badge key={r} tone="info">{labelOf(r, ROLE_NAME_LABELS, r)}</Badge>)
            : <span className="text-xs text-muted-foreground">-</span>}
        </div>
      ),
    },
    {
      key: 'contact',
      title: '联系方式',
      render: (row) => (
        <div className="space-y-0.5 text-xs">
          <div>
            {row.phonenumber ? (
              <SensitiveRevealText
                masked={row.phonenumber}
                canReveal={canRevealUserContact}
                onReveal={async () => {
                  const res = await getUserSensitive(row.userId);
                  return res.phonenumber;
                }}
              />
            ) : (
              '-'
            )}
          </div>
          {row.email ? (
            <div className="text-muted-foreground">
              <SensitiveRevealText
                masked={row.email}
                canReveal={canRevealUserContact}
                onReveal={async () => {
                  const res = await getUserSensitive(row.userId);
                  return res.email;
                }}
              />
            </div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => (
        <Switch
          checked={row.status === '0'}
          onCheckedChange={(checked) =>
            toggleUserStatusMutation.mutate({ user: row, status: checked ? '0' : '1' })
          }
        />
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 150,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openEditUser(row)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="重置密码" onClick={() => { setPwdUser(row); setNewPwd(''); }}>
            <IconKey className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => setDeleteTarget({ kind: 'user', user: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  const postColumns: DataTableColumn<SysPostVO>[] = [
    { key: 'postCode', title: '岗位编码', render: (row) => <span className="font-mono text-xs">{row.postCode}</span> },
    { key: 'postName', title: '岗位名称', render: (row) => <span className="font-medium">{row.postName}</span> },
    { key: 'postSort', title: '排序', width: 80, render: (row) => <span className="tabular-nums">{row.postSort ?? 0}</span> },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => <Badge tone={row.status === '0' ? 'success' : 'neutral'}>{row.status === '0' ? '正常' : '停用'}</Badge>,
    },
    { key: 'remark', title: '备注', render: (row) => <span className="text-muted-foreground">{row.remark || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button
            size="icon-xs"
            variant="ghost"
            onClick={() => {
              setEditingPost(row);
              setPostForm({
                postCode: row.postCode,
                postName: row.postName,
                postSort: row.postSort ?? 0,
                status: row.status || '0',
                remark: row.remark || '',
              });
              setPostDialogOpen(true);
            }}
          >
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除岗位" onClick={() => setDeleteTarget({ kind: 'post', post: row })}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="组织与用户管理"
        subtitle="维护多级部门树、企业成员账号、角色岗位映射与可视化组织架构图"
        actions={
          activeTab === 'users' ? (
            <>
              <Button
                size="sm"
                variant="outline"
                onClick={() => {
                  setEditingDept(null);
                  setDeptForm({ parentId: selectedDeptId ?? 0, deptName: '', orderNum: 0, phone: '', email: '', status: '0' });
                  setDeptDialogOpen(true);
                }}
              >
                <IconPlus className="size-3.5" stroke={1.75} />
                新建部门
              </Button>
              <Button size="sm" onClick={openCreateUser}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建用户
              </Button>
            </>
          ) : (
            <Button
              size="sm"
              onClick={() => {
                setEditingPost(null);
                setPostForm({ postCode: '', postName: '', postSort: 0, status: '0', remark: '' });
                setPostDialogOpen(true);
              }}
            >
              <IconPlus className="size-3.5" stroke={1.75} />
              新建岗位
            </Button>
          )
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="flex min-h-0 flex-1 flex-col">
          <TabsList className="w-fit">
            <TabsTrigger value="users">部门与用户</TabsTrigger>
            <TabsTrigger value="orgchart">组织架构图</TabsTrigger>
            <TabsTrigger value="posts">岗位管理</TabsTrigger>
          </TabsList>

          <TabsContent value="orgchart" className="min-h-0 flex-1 overflow-y-auto pt-3">
            <OrgChart
              title="企业组织汇报层级图"
              selectedId={selectedDeptId ? String(selectedDeptId) : null}
              nodes={flatDepts.map<OrgChartNode>(({ dept }) => ({
                id: String(dept.deptId),
                parentId: dept.parentId ? String(dept.parentId) : null,
                name: dept.deptName,
                subtitle: dept.leaderName ? `负责人：${dept.leaderName}` : dept.phone || '组织部门',
                badgeText: dept.memberCount !== undefined ? `${dept.memberCount} 人` : dept.status === '0' ? '正常' : '停用',
                status: dept.status === '0' ? 'active' : 'inactive',
                payload: dept,
              }))}
              onSelect={(node) => {
                const dept = node.payload as SysDeptTreeVO | undefined;
                if (!dept) return;
                setSelectedDeptId(dept.deptId);
                setUserPageNum(1);
                setActiveTab('users');
                toast.success(`已按部门「${dept.deptName}」筛选成员`);
              }}
              onAddChild={(node) => {
                const dept = node.payload as SysDeptTreeVO | undefined;
                if (!dept) return;
                setEditingDept(null);
                setDeptForm({ parentId: dept.deptId, deptName: '', orderNum: 0, phone: '', email: '', status: '0' });
                setDeptDialogOpen(true);
              }}
              onEdit={(node) => {
                const dept = node.payload as SysDeptTreeVO | undefined;
                if (!dept) return;
                setEditingDept(dept);
                setDeptForm({
                  parentId: dept.parentId ?? 0,
                  deptName: dept.deptName,
                  orderNum: dept.orderNum ?? 0,
                  phone: dept.phone || '',
                  email: dept.email || '',
                  status: dept.status || '0',
                });
                setDeptDialogOpen(true);
              }}
            />
          </TabsContent>

          <TabsContent value="users" className="min-h-0 flex-1">
            <div className="grid h-full min-h-0 grid-cols-1 gap-3 lg:grid-cols-[260px_minmax(0,1fr)]">
              <div className="flex min-h-0 flex-col rounded-[8px] border border-border bg-card">
                <div className="flex items-center justify-between border-b border-border px-3 py-2">
                  <span className="text-xs font-semibold text-foreground">组织架构</span>
                  <button
                    type="button"
                    onClick={() => { setSelectedDeptId(undefined); setUserPageNum(1); }}
                    className="cursor-pointer text-xs text-primary hover:underline"
                  >
                    全部部门
                  </button>
                </div>
                <div className="min-h-0 flex-1 space-y-0.5 overflow-y-auto p-2">
                  {renderDeptNodes(deptTreeQuery.data ?? [])}
                </div>
              </div>

              <div className="flex min-h-0 flex-col overflow-hidden rounded-[8px] border border-border bg-card">
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border px-4 py-2.5">
                  <div className="flex min-w-0 items-center gap-2">
                    <IconBuilding className="size-4 shrink-0 text-primary" stroke={1.75} />
                    <span className="truncate text-sm font-semibold text-foreground">
                      {selectedDept ? selectedDept.deptName : '全部部门成员'}
                    </span>
                    <Badge tone="neutral">{userPageQuery.data?.total ?? 0} 人</Badge>
                    {selectedDept?.leaderName ? (
                      <span className="hidden text-xs text-muted-foreground sm:inline">
                        负责人：{selectedDept.leaderName}
                      </span>
                    ) : null}
                  </div>
                  {selectedDept ? (
                    <Button
                      size="xs"
                      variant="ghost"
                      onClick={() => { setSelectedDeptId(undefined); setUserPageNum(1); }}
                    >
                      查看全部部门
                    </Button>
                  ) : null}
                </div>

                <div className="flex flex-wrap items-center gap-2 border-b border-border/80 bg-muted/20 px-4 py-2.5">
                  <div className="relative w-60">
                    <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" stroke={1.75} />
                    <Input
                      value={userKeyword}
                      onChange={(e) => { setUserKeyword(e.target.value); setUserPageNum(1); }}
                      placeholder="搜索账号名…"
                      className="h-8 pl-8 text-xs"
                    />
                  </div>
                  <Select value={userStatus} onValueChange={(v) => { setUserStatus(v || 'ALL'); setUserPageNum(1); }}>
                    <SelectTrigger className="h-8 w-28 text-xs"><SelectValue placeholder="账号状态" /></SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALL">全部状态</SelectItem>
                      <SelectItem value="0">正常</SelectItem>
                      <SelectItem value="1">停用</SelectItem>
                    </SelectContent>
                  </Select>
                  <Button size="sm" variant="outline" onClick={() => void userPageQuery.refetch()}>
                    <IconRefresh className="size-3.5" />
                    刷新
                  </Button>
                </div>

                <div className="flex min-h-0 flex-1 flex-col p-3">
                  <DataTablePro
                    className="min-h-0 flex-1"
                    columns={userColumns}
                    data={userPageQuery.data?.items ?? []}
                    rowKey={(row) => row.userId}
                    loading={userPageQuery.isLoading}
                    pageNum={userPageNum}
                    pageSize={userPageSize}
                    total={userPageQuery.data?.total ?? 0}
                    onPageChange={setUserPageNum}
                    onPageSizeChange={(size) => { setUserPageSize(size); setUserPageNum(1); }}
                  />
                </div>
              </div>
            </div>
          </TabsContent>

          <TabsContent value="posts" className="flex min-h-0 flex-1 flex-col gap-2.5">
            <div className="flex items-center gap-2">
              <Input
                value={postKeyword}
                onChange={(e) => { setPostKeyword(e.target.value); setPostPageNum(1); }}
                placeholder="搜索岗位名称…"
                className="w-60"
              />
              <Button size="sm" variant="outline" onClick={() => void postPageQuery.refetch()}>
                <IconRefresh className="size-3.5" />
                刷新
              </Button>
            </div>
            <DataTablePro
              className="min-h-0 flex-1"
              columns={postColumns}
              data={postPageQuery.data?.items ?? []}
              rowKey={(row) => row.postId}
              loading={postPageQuery.isLoading}
              pageNum={postPageNum}
              pageSize={postPageSize}
              total={postPageQuery.data?.total ?? 0}
              onPageChange={setPostPageNum}
              onPageSizeChange={(size) => { setPostPageSize(size); setPostPageNum(1); }}
            />
          </TabsContent>
        </Tabs>
      </div>

      {/* 部门弹窗 */}
      <Dialog open={deptDialogOpen} onOpenChange={setDeptDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingDept ? '编辑部门' : '新建部门'}</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">上级部门</label>
              <Select value={String(deptForm.parentId)} onValueChange={(v) => setDeptForm((p) => ({ ...p, parentId: Number(v || 0) }))}>
                <SelectTrigger><SelectValue placeholder="顶级部门" /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="0">顶级部门</SelectItem>
                  {flatDepts.map(({ dept, level }) => (
                    <SelectItem key={dept.deptId} value={String(dept.deptId)}>
                      {'　'.repeat(level)}{dept.deptName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">部门名称</label>
              <Input value={deptForm.deptName} onChange={(e) => setDeptForm((p) => ({ ...p, deptName: e.target.value }))} />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">排序</label>
                <Input type="number" value={deptForm.orderNum} onChange={(e) => setDeptForm((p) => ({ ...p, orderNum: Number(e.target.value) }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">联系电话</label>
                <Input value={deptForm.phone} onChange={(e) => setDeptForm((p) => ({ ...p, phone: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDeptDialogOpen(false)}>取消</Button>
            <Button disabled={saveDeptMutation.isPending} onClick={() => saveDeptMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 用户弹窗 */}
      <Dialog open={userDialogOpen} onOpenChange={setUserDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>{editingUser ? '编辑用户' : '新建用户'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">登录账号</label>
              <Input value={userForm.userName} disabled={Boolean(editingUser)} onChange={(e) => setUserForm((p) => ({ ...p, userName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">姓名 / 昵称</label>
              <Input value={userForm.nickName} onChange={(e) => setUserForm((p) => ({ ...p, nickName: e.target.value }))} />
            </div>
            {!editingUser ? (
              <div className="space-y-1 col-span-2">
                <label className="text-xs font-medium text-muted-foreground">初始密码</label>
                <Input type="password" value={userForm.password} onChange={(e) => setUserForm((p) => ({ ...p, password: e.target.value }))} />
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">所属部门</label>
              <Select value={userForm.deptId || 'NONE'} onValueChange={(v) => setUserForm((p) => ({ ...p, deptId: v === 'NONE' ? '' : (v || '') }))}>
                <SelectTrigger><SelectValue placeholder="选择部门" /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="NONE">未分配</SelectItem>
                  {flatDepts.map(({ dept, level }) => (
                    <SelectItem key={dept.deptId} value={String(dept.deptId)}>
                      {'　'.repeat(level)}{dept.deptName}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <div className="flex items-center justify-between">
                <label className="text-xs font-medium text-muted-foreground">手机号</label>
                {editingUser && canRevealUserContact ? (
                  <button
                    type="button"
                    disabled={loadingPlaintextForEdit}
                    onClick={() => void handleLoadEditPlaintext()}
                    className="inline-flex cursor-pointer items-center gap-1 text-[11px] text-primary hover:underline disabled:opacity-50"
                  >
                    <IconEye className="size-3" />
                    {loadingPlaintextForEdit ? '加载中…' : '查看明文'}
                  </button>
                ) : null}
              </div>
              <Input value={userForm.phonenumber} onChange={(e) => setUserForm((p) => ({ ...p, phonenumber: e.target.value }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">邮箱</label>
              <Input value={userForm.email} onChange={(e) => setUserForm((p) => ({ ...p, email: e.target.value }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">分配角色</label>
              <div className="flex flex-wrap gap-1.5 rounded-[6px] border border-border p-2">
                {(roleOptionsQuery.data ?? []).map((role) => {
                  const checked = userForm.roleIds.includes(role.roleId);
                  return (
                    <button
                      key={role.roleId}
                      type="button"
                      onClick={() =>
                        setUserForm((p) => ({
                          ...p,
                          roleIds: checked ? p.roleIds.filter((id) => id !== role.roleId) : [...p.roleIds, role.roleId],
                        }))
                      }
                      className={cn(
                        'cursor-pointer rounded-[5px] border px-2 py-0.5 text-xs transition-colors',
                        checked ? 'border-primary bg-primary/10 font-medium text-primary' : 'border-border text-muted-foreground hover:bg-muted',
                      )}
                    >
                      {labelOf(role.roleName, ROLE_NAME_LABELS, role.roleName)}
                    </button>
                  );
                })}
              </div>
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">分配岗位</label>
              <div className="flex flex-wrap gap-1.5 rounded-[6px] border border-border p-2">
                {(postOptionsQuery.data ?? []).map((post) => {
                  const checked = userForm.postIds.includes(post.postId);
                  return (
                    <button
                      key={post.postId}
                      type="button"
                      onClick={() =>
                        setUserForm((p) => ({
                          ...p,
                          postIds: checked ? p.postIds.filter((id) => id !== post.postId) : [...p.postIds, post.postId],
                        }))
                      }
                      className={cn(
                        'cursor-pointer rounded-[5px] border px-2 py-0.5 text-xs transition-colors',
                        checked ? 'border-primary bg-primary/10 font-medium text-primary' : 'border-border text-muted-foreground hover:bg-muted',
                      )}
                    >
                      {post.postName}
                    </button>
                  );
                })}
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setUserDialogOpen(false)}>取消</Button>
            <Button disabled={saveUserMutation.isPending} onClick={() => saveUserMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 重置密码弹窗 */}
      <Dialog open={Boolean(pwdUser)} onOpenChange={(open) => { if (!open) setPwdUser(null); }}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>重置用户密码 - {pwdUser?.nickName}</DialogTitle>
          </DialogHeader>
          <div className="py-2">
            <Input type="password" value={newPwd} onChange={(e) => setNewPwd(e.target.value)} placeholder="请输入新密码" />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setPwdUser(null)}>取消</Button>
            <Button disabled={resetPwdMutation.isPending || !newPwd} onClick={() => resetPwdMutation.mutate()}>确认重置</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 岗位弹窗 */}
      <Dialog open={postDialogOpen} onOpenChange={setPostDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingPost ? '编辑岗位' : '新建岗位'}</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">岗位编码</label>
              <Input value={postForm.postCode} onChange={(e) => setPostForm((p) => ({ ...p, postCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">岗位名称</label>
              <Input value={postForm.postName} onChange={(e) => setPostForm((p) => ({ ...p, postName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">排序</label>
              <Input type="number" value={postForm.postSort} onChange={(e) => setPostForm((p) => ({ ...p, postSort: Number(e.target.value) }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Input value={postForm.remark} onChange={(e) => setPostForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setPostDialogOpen(false)}>取消</Button>
            <Button disabled={savePostMutation.isPending} onClick={() => savePostMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => { if (!open) setDeleteTarget(null); }}
        title={
          deleteTarget?.kind === 'dept'
            ? '删除部门'
            : deleteTarget?.kind === 'user'
              ? '删除用户账号'
              : '删除岗位'
        }
        description={
          deleteTarget?.kind === 'dept'
            ? `确定删除部门「${deleteTarget.dept.deptName}」吗？若存在下级部门或成员请先调整归属。`
            : deleteTarget?.kind === 'user'
              ? `确定删除用户「${deleteTarget.user.nickName}（${deleteTarget.user.userName}）」吗？删除后该账号将无法登录。`
              : `确定删除岗位「${deleteTarget?.post.postName ?? ''}」吗？`
        }
        destructive
        confirmLabel="确认删除"
        loading={deleteDeptMutation.isPending || deleteUserMutation.isPending || deletePostMutation.isPending}
        onConfirm={() => {
          if (!deleteTarget) return;
          if (deleteTarget.kind === 'dept') deleteDeptMutation.mutate(deleteTarget.dept.deptId);
          else if (deleteTarget.kind === 'user') deleteUserMutation.mutate(deleteTarget.user.userId);
          else deletePostMutation.mutate(deleteTarget.post.postId);
        }}
      />
    </div>
  );
}

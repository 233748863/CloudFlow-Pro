import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconPlus,
  IconRefresh,
  IconShieldLock,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Checkbox } from '@/components/ui/checkbox';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import {
  createRole,
  createRoleMutex,
  deleteRoleMutex,
  deleteRoles,
  getRolePage,
  getRoleWorkspace,
  updateRole,
  type SysMenuTreeVO,
} from '@/services/system/access';
import { getErrorMessage } from '@/utils/errorMessage';

const DATA_SCOPE_OPTIONS = [
  { value: '1', label: '全部数据权限' },
  { value: '2', label: '自定义部门数据权限' },
  { value: '3', label: '本部门数据权限' },
  { value: '4', label: '本部门及以下数据权限' },
  { value: '5', label: '仅本人数据权限' },
];

export default function RolePermissionPage() {
  const queryClient = useQueryClient();
  const [selectedRoleId, setSelectedRoleId] = React.useState<number | null>(null);
  const [checkedMenuIds, setCheckedMenuIds] = React.useState<number[]>([]);
  const [dsType, setDsType] = React.useState<number>(1);
  const [roleName, setRoleName] = React.useState('');
  const [roleKey, setRoleKey] = React.useState('');
  const [mutexTargetId, setMutexTargetId] = React.useState('');
  const [createOpen, setCreateOpen] = React.useState(false);
  const [createForm, setCreateForm] = React.useState({ roleName: '', roleKey: '', roleSort: 1, dsType: 1 });

  const rolesQuery = useQuery({
    queryKey: ['access', 'roles'],
    queryFn: () => getRolePage({ pageNum: 1, pageSize: 100 }),
  });

  const roles = rolesQuery.data?.items ?? [];

  React.useEffect(() => {
    if (!selectedRoleId && roles.length > 0) {
      setSelectedRoleId(roles[0].roleId);
    }
  }, [roles, selectedRoleId]);

  const workspaceQuery = useQuery({
    queryKey: ['access', 'role-workspace', selectedRoleId],
    queryFn: () => getRoleWorkspace(selectedRoleId!),
    enabled: Boolean(selectedRoleId),
  });

  React.useEffect(() => {
    const ws = workspaceQuery.data;
    if (ws) {
      setRoleName(ws.role.roleName);
      setRoleKey(ws.role.roleKey);
      setDsType(ws.role.dsType ?? 1);
      setCheckedMenuIds(ws.checkedMenuIds ?? []);
    }
  }, [workspaceQuery.data]);

  const createRoleMutation = useMutation({
    mutationFn: () => createRole({ ...createForm, status: '0', menuIds: [] }),
    onSuccess: async () => {
      toast.success('角色已创建');
      setCreateOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['access', 'roles'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建角色失败')),
  });

  const saveWorkspaceMutation = useMutation({
    mutationFn: () =>
      updateRole({
        roleId: selectedRoleId!,
        roleName,
        roleKey,
        dsType,
        status: workspaceQuery.data?.role.status ?? '0',
        version: workspaceQuery.data?.role.version,
        menuIds: checkedMenuIds,
      }),
    onSuccess: async () => {
      toast.success('角色配置与菜单权限已保存');
      await queryClient.invalidateQueries({ queryKey: ['access'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存角色失败')),
  });

  const deleteRoleMutation = useMutation({
    mutationFn: (roleId: number) => deleteRoles([roleId]),
    onSuccess: async () => {
      toast.success('角色已删除');
      setSelectedRoleId(null);
      await queryClient.invalidateQueries({ queryKey: ['access', 'roles'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除角色失败')),
  });

  const addMutexMutation = useMutation({
    mutationFn: () => createRoleMutex(selectedRoleId!, Number(mutexTargetId)),
    onSuccess: async () => {
      toast.success('互斥规则已添加');
      setMutexTargetId('');
      await queryClient.invalidateQueries({ queryKey: ['access', 'role-workspace', selectedRoleId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '添加互斥规则失败')),
  });

  const deleteMutexMutation = useMutation({
    mutationFn: (id: number) => deleteRoleMutex(id),
    onSuccess: async () => {
      toast.success('互斥规则已移除');
      await queryClient.invalidateQueries({ queryKey: ['access', 'role-workspace', selectedRoleId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '移除互斥规则失败')),
  });

  const toggleMenuId = (menuId: number, checked: boolean) => {
    setCheckedMenuIds((prev) =>
      checked ? Array.from(new Set([...prev, menuId])) : prev.filter((id) => id !== menuId),
    );
  };

  const renderMenuTree = (nodes: SysMenuTreeVO[], depth = 0): React.ReactNode =>
    nodes.map((node) => {
      const checked = checkedMenuIds.includes(node.menuId);
      return (
        <div key={node.menuId}>
          <label
            style={{ paddingLeft: `${depth * 18 + 8}px` }}
            className="flex h-8 cursor-pointer items-center gap-2 rounded-[6px] pr-2 text-xs hover:bg-muted/70"
          >
            <Checkbox checked={checked} onCheckedChange={(v) => toggleMenuId(node.menuId, Boolean(v))} />
            <span className="font-medium text-foreground">{node.menuName}</span>
            <Badge tone={node.menuType === 'F' ? 'neutral' : node.menuType === 'C' ? 'info' : 'purple'}>
              {node.menuType === 'M' ? '目录' : node.menuType === 'C' ? '菜单' : '按钮'}
            </Badge>
            {node.perms ? <span className="truncate font-mono text-[11px] text-muted-foreground">{node.perms}</span> : null}
          </label>
          {node.children?.length ? renderMenuTree(node.children, depth + 1) : null}
        </div>
      );
    });

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="角色与权限治理"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void rolesQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => { setCreateForm({ roleName: '', roleKey: '', roleSort: 1, dsType: 1 }); setCreateOpen(true); }}>
              <IconPlus className="size-3.5" />
              新建角色
            </Button>
          </>
        }
      />

      <div className="grid min-h-0 flex-1 grid-cols-1 gap-3 p-4 lg:grid-cols-[280px_minmax(0,1fr)]">
        <div className="flex min-h-0 flex-col rounded-[8px] border border-border bg-card">
          <div className="border-b border-border px-3 py-2 text-xs font-semibold">角色列表 ({roles.length})</div>
          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto p-2">
            {roles.map((role) => {
              const active = role.roleId === selectedRoleId;
              return (
                <div
                  key={role.roleId}
                  onClick={() => setSelectedRoleId(role.roleId)}
                  className={cn(
                    'flex cursor-pointer items-center justify-between gap-2 rounded-[6px] px-2.5 py-2 transition-colors',
                    active ? 'bg-[#EFF6FF] text-[#1D4ED8]' : 'hover:bg-muted/80',
                  )}
                >
                  <div className="min-w-0">
                    <div className="truncate text-[13px] font-medium">{role.roleName}</div>
                    <div className="truncate font-mono text-[11px] text-muted-foreground">{role.roleKey}</div>
                  </div>
                  <Button
                    size="icon-xs"
                    variant="ghost"
                    onClick={(e) => {
                      e.stopPropagation();
                      deleteRoleMutation.mutate(role.roleId);
                    }}
                  >
                    <IconTrash className="size-3.5 text-destructive" />
                  </Button>
                </div>
              );
            })}
          </div>
        </div>

        <Card className="min-h-0 flex-1 overflow-hidden">
          <CardHeader>
            <div className="flex items-center gap-2">
              <IconShieldLock className="size-4 text-primary" stroke={1.75} />
              <CardTitle>{workspaceQuery.data?.role.roleName || '请选择左侧角色'}</CardTitle>
            </div>
            {selectedRoleId ? (
              <Button size="sm" disabled={saveWorkspaceMutation.isPending} onClick={() => saveWorkspaceMutation.mutate()}>
                保存当前角色配置
              </Button>
            ) : null}
          </CardHeader>
          <CardContent className="min-h-0 flex-1 overflow-y-auto">
            {workspaceQuery.data ? (
              <Tabs defaultValue="menus">
                <TabsList variant="tray">
                  <TabsTrigger value="menus">功能与菜单权限 ({checkedMenuIds.length})</TabsTrigger>
                  <TabsTrigger value="scope">基础信息与数据范围</TabsTrigger>
                  <TabsTrigger value="mutex">角色互斥规则 ({workspaceQuery.data.mutexRules?.length ?? 0})</TabsTrigger>
                </TabsList>

                <TabsContent value="menus" className="max-h-[56vh] overflow-y-auto rounded-[6px] border border-border p-2">
                  {renderMenuTree(workspaceQuery.data.menuTree ?? [])}
                </TabsContent>

                <TabsContent value="scope" className="max-w-lg space-y-3 pt-2">
                  <div className="space-y-1">
                    <label className="text-xs font-medium text-muted-foreground">角色名称</label>
                    <Input value={roleName} onChange={(e) => setRoleName(e.target.value)} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-medium text-muted-foreground">权限标识</label>
                    <Input value={roleKey} onChange={(e) => setRoleKey(e.target.value)} />
                  </div>
                  <div className="space-y-1">
                    <label className="text-xs font-medium text-muted-foreground">数据权限范围</label>
                    <Select value={String(dsType)} onValueChange={(v) => setDsType(Number(v || 1))}>
                      <SelectTrigger><SelectValue /></SelectTrigger>
                      <SelectContent>
                        {DATA_SCOPE_OPTIONS.map((opt) => (
                          <SelectItem key={opt.value} value={opt.value}>{opt.label}</SelectItem>
                        ))}
                      </SelectContent>
                    </Select>
                  </div>
                </TabsContent>

                <TabsContent value="mutex" className="space-y-3 pt-2">
                  <div className="flex items-center gap-2">
                    <Select value={mutexTargetId} onValueChange={(v) => setMutexTargetId(v || '')}>
                      <SelectTrigger className="w-60"><SelectValue placeholder="选择互斥目标角色" /></SelectTrigger>
                      <SelectContent>
                        {roles
                          .filter((r) => r.roleId !== selectedRoleId)
                          .map((r) => (
                            <SelectItem key={r.roleId} value={String(r.roleId)}>{r.roleName}</SelectItem>
                          ))}
                      </SelectContent>
                    </Select>
                    <Button
                      size="sm"
                      disabled={!mutexTargetId || addMutexMutation.isPending}
                      onClick={() => addMutexMutation.mutate()}
                    >
                      添加互斥约束
                    </Button>
                  </div>

                  <div className="space-y-1.5">
                    {(workspaceQuery.data.mutexRules ?? []).map((rule) => (
                      <div key={rule.id} className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2 text-xs">
                        <span>
                          <span className="font-medium">{rule.roleName1 || rule.roleId1}</span>
                          {' 互斥 '}
                          <span className="font-medium">{rule.roleName2 || rule.roleId2}</span>
                        </span>
                        <Button size="icon-xs" variant="ghost" onClick={() => deleteMutexMutation.mutate(rule.id)}>
                          <IconTrash className="size-3.5 text-destructive" />
                        </Button>
                      </div>
                    ))}
                  </div>
                </TabsContent>
              </Tabs>
            ) : (
              <div className="py-12 text-center text-xs text-muted-foreground">请从左侧选择一个角色查看权限工作区</div>
            )}
          </CardContent>
        </Card>
      </div>

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建角色</DialogTitle></DialogHeader>
          <div className="space-y-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">角色名称</label>
              <Input value={createForm.roleName} onChange={(e) => setCreateForm((p) => ({ ...p, roleName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">权限标识</label>
              <Input value={createForm.roleKey} onChange={(e) => setCreateForm((p) => ({ ...p, roleKey: e.target.value }))} placeholder="如 finance_auditor" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button disabled={createRoleMutation.isPending} onClick={() => createRoleMutation.mutate()}>创建</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

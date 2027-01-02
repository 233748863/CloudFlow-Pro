import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCheck,
  IconChecklist,
  IconDeviceFloppy,
  IconFilter,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconShieldCheck,
  IconShieldLock,
  IconTrash,
  IconX,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Checkbox } from '@/components/ui/checkbox';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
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
  type SysRoleVO,
} from '@/services/system/access';
import type { SysDeptTreeVO } from '@/services/system/organization';
import { getErrorMessage } from '@/utils/errorMessage';

const DATA_SCOPE_OPTIONS = [
  {
    value: '1',
    label: '全部数据权限',
    shortLabel: '全部数据',
    desc: '可查看并操作当前企业租户内的全部业务单据与台账数据。',
  },
  {
    value: '2',
    label: '自定义部门数据权限',
    shortLabel: '自定义部门',
    desc: '仅可访问下方显式勾选的指定部门及其业务范围数据。',
  },
  {
    value: '3',
    label: '本部门数据权限',
    shortLabel: '本部门',
    desc: '仅可访问当前登录员工所属一级直属部门的数据，不含下级子部门。',
  },
  {
    value: '4',
    label: '本部门及以下数据权限',
    shortLabel: '本部门及以下',
    desc: '可访问当前所属部门及全部下属子部门数据，适合部门主管角色。',
  },
  {
    value: '5',
    label: '仅本人数据权限',
    shortLabel: '仅本人',
    desc: '仅可查看本人创建或本人负责的数据，适合普通一线岗位角色。',
  },
] as const;

interface PermissionPageRow {
  pageNode: SysMenuTreeVO;
  groupTrail: string[];
  actions: SysMenuTreeVO[];
}

interface PermissionModuleSection {
  moduleNode: SysMenuTreeVO;
  allIds: number[];
  rows: PermissionPageRow[];
}

function collectSubtreeIds(node: SysMenuTreeVO): number[] {
  const ids: number[] = [node.menuId];
  if (node.children?.length) {
    for (const child of node.children) {
      ids.push(...collectSubtreeIds(child));
    }
  }
  return ids;
}

function collectTreeAllIds(nodes: SysMenuTreeVO[]): number[] {
  const ids: number[] = [];
  for (const node of nodes) {
    ids.push(...collectSubtreeIds(node));
  }
  return ids;
}

function buildAncestorMap(nodes: SysMenuTreeVO[]): Map<number, number[]> {
  const map = new Map<number, number[]>();
  const walk = (list: SysMenuTreeVO[], ancestors: number[]) => {
    for (const node of list) {
      map.set(node.menuId, ancestors);
      if (node.children?.length) {
        walk(node.children, [...ancestors, node.menuId]);
      }
    }
  };
  walk(nodes, []);
  return map;
}

function collectLeafActions(node: SysMenuTreeVO): SysMenuTreeVO[] {
  const result: SysMenuTreeVO[] = [];
  const walk = (list: SysMenuTreeVO[]) => {
    for (const child of list) {
      result.push(child);
      if (child.children?.length) {
        walk(child.children);
      }
    }
  };
  if (node.children?.length) {
    walk(node.children);
  }
  return result;
}

function extractModuleSections(menuTree: SysMenuTreeVO[]): PermissionModuleSection[] {
  return menuTree.map((topNode) => {
    const rows: PermissionPageRow[] = [];

    const visit = (node: SysMenuTreeVO, trail: string[]) => {
      const children = node.children ?? [];
      if (node.menuType === 'C' || children.length === 0) {
        rows.push({
          pageNode: node,
          groupTrail: trail,
          actions: collectLeafActions(node),
        });
        return;
      }

      const directButtons = children.filter((c) => c.menuType === 'F');
      const subContainers = children.filter((c) => c.menuType !== 'F');

      if (directButtons.length > 0 || subContainers.length === 0) {
        rows.push({
          pageNode: node,
          groupTrail: trail,
          actions: directButtons,
        });
      }

      for (const sub of subContainers) {
        const nextTrail = node.menuId === topNode.menuId ? trail : [...trail, node.menuName];
        visit(sub, nextTrail);
      }
    };

    const topChildren = topNode.children ?? [];
    if (topChildren.length === 0) {
      rows.push({
        pageNode: topNode,
        groupTrail: [],
        actions: [],
      });
    } else {
      const directTopButtons = topChildren.filter((c) => c.menuType === 'F');
      if (directTopButtons.length > 0) {
        rows.push({
          pageNode: topNode,
          groupTrail: [],
          actions: directTopButtons,
        });
      }
      for (const child of topChildren.filter((c) => c.menuType !== 'F')) {
        visit(child, []);
      }
    }

    return {
      moduleNode: topNode,
      allIds: collectSubtreeIds(topNode),
      rows,
    };
  });
}

function flattenDeptTree(nodes: SysDeptTreeVO[], depth = 0): Array<{ deptId: number; deptName: string; depth: number }> {
  const result: Array<{ deptId: number; deptName: string; depth: number }> = [];
  for (const node of nodes) {
    result.push({ deptId: node.deptId, deptName: node.deptName, depth });
    if (node.children?.length) {
      result.push(...flattenDeptTree(node.children, depth + 1));
    }
  }
  return result;
}

export default function RolePermissionPage() {
  const queryClient = useQueryClient();

  const [roleKeyword, setRoleKeyword] = React.useState('');
  const [selectedRoleId, setSelectedRoleId] = React.useState<number | null>(null);
  const [activeTab, setActiveTab] = React.useState<string>('menus');

  const [checkedMenuIds, setCheckedMenuIds] = React.useState<number[]>([]);
  const [dsType, setDsType] = React.useState<number>(1);
  const [checkedDeptIds, setCheckedDeptIds] = React.useState<number[]>([]);
  const [roleName, setRoleName] = React.useState('');
  const [roleKey, setRoleKey] = React.useState('');

  const [activeModuleId, setActiveModuleId] = React.useState<string>('ALL');
  const [permKeyword, setPermKeyword] = React.useState('');
  const [onlyCheckedPerms, setOnlyCheckedPerms] = React.useState(false);

  const [mutexTargetId, setMutexTargetId] = React.useState('');
  const [mutexKeyword, setMutexKeyword] = React.useState('');

  const [createOpen, setCreateOpen] = React.useState(false);
  const [createForm, setCreateForm] = React.useState({ roleName: '', roleKey: '', roleSort: 1, dsType: 1 });
  const [deleteTarget, setDeleteTarget] = React.useState<SysRoleVO | null>(null);

  const rolesQuery = useQuery({
    queryKey: ['access', 'roles'],
    queryFn: () => getRolePage({ pageNum: 1, pageSize: 200 }),
  });

  const roles = rolesQuery.data?.items ?? [];

  const filteredRoles = React.useMemo(() => {
    const q = roleKeyword.trim().toLowerCase();
    if (!q) return roles;
    return roles.filter(
      (r) => r.roleName.toLowerCase().includes(q) || r.roleKey.toLowerCase().includes(q),
    );
  }, [roles, roleKeyword]);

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
      setCheckedDeptIds(ws.checkedDeptIds ?? []);
    }
  }, [workspaceQuery.data]);

  const menuTree = workspaceQuery.data?.menuTree ?? [];
  const allMenuIds = React.useMemo(() => collectTreeAllIds(menuTree), [menuTree]);
  const ancestorMap = React.useMemo(() => buildAncestorMap(menuTree), [menuTree]);
  const moduleSections = React.useMemo(() => extractModuleSections(menuTree), [menuTree]);
  const checkedSet = React.useMemo(() => new Set<number>(checkedMenuIds), [checkedMenuIds]);

  const flatDepts = React.useMemo(
    () => flattenDeptTree(workspaceQuery.data?.deptTree ?? []),
    [workspaceQuery.data?.deptTree],
  );

  const hasUnsavedChanges = React.useMemo(() => {
    const ws = workspaceQuery.data;
    if (!ws) return false;
    if (roleName !== ws.role.roleName || roleKey !== ws.role.roleKey || dsType !== (ws.role.dsType ?? 1)) {
      return true;
    }
    const orig = ws.checkedMenuIds ?? [];
    if (orig.length !== checkedMenuIds.length) return true;
    const origSet = new Set(orig);
    for (const id of checkedMenuIds) {
      if (!origSet.has(id)) return true;
    }
    if (dsType === 2) {
      const origDepts = ws.checkedDeptIds ?? [];
      if (origDepts.length !== checkedDeptIds.length) return true;
      const origDeptSet = new Set(origDepts);
      for (const id of checkedDeptIds) {
        if (!origDeptSet.has(id)) return true;
      }
    }
    return false;
  }, [workspaceQuery.data, roleName, roleKey, dsType, checkedMenuIds, checkedDeptIds]);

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
        roleName: roleName.trim(),
        roleKey: roleKey.trim(),
        dsType,
        dsScope: dsType === 2 ? checkedDeptIds.join(',') : undefined,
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
      setDeleteTarget(null);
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

  /** 父子级联动勾选：勾选任意节点自动补齐祖先及子树，取消节点自动取消其子树 */
  const toggleNodeWithCascade = React.useCallback(
    (node: SysMenuTreeVO, checked: boolean) => {
      const subtree = collectSubtreeIds(node);
      const ancestors = ancestorMap.get(node.menuId) ?? [];
      setCheckedMenuIds((prev) => {
        const next = new Set<number>(prev);
        if (checked) {
          for (const id of ancestors) next.add(id);
          for (const id of subtree) next.add(id);
        } else {
          for (const id of subtree) next.delete(id);
        }
        return Array.from(next);
      });
    },
    [ancestorMap],
  );

  /** 批量设置某个范围内（整个模块或当前筛选视图）的权限勾选态 */
  const applyBatchIds = React.useCallback(
    (targetIds: number[], checked: boolean) => {
      setCheckedMenuIds((prev) => {
        const next = new Set<number>(prev);
        if (checked) {
          for (const id of targetIds) {
            next.add(id);
            for (const anc of ancestorMap.get(id) ?? []) {
              next.add(anc);
            }
          }
        } else {
          for (const id of targetIds) {
            next.delete(id);
          }
        }
        return Array.from(next);
      });
    },
    [ancestorMap],
  );

  const visibleSections = React.useMemo(() => {
    const q = permKeyword.trim().toLowerCase();
    return moduleSections
      .filter((sec) => activeModuleId === 'ALL' || String(sec.moduleNode.menuId) === activeModuleId)
      .map((sec) => {
        const rows = sec.rows
          .map((row) => {
            const pageMatch =
              !q ||
              row.pageNode.menuName.toLowerCase().includes(q) ||
              (row.pageNode.perms || '').toLowerCase().includes(q) ||
              row.groupTrail.some((g) => g.toLowerCase().includes(q));

            let actions = row.actions;
            if (q && !pageMatch) {
              actions = actions.filter(
                (a) =>
                  a.menuName.toLowerCase().includes(q) ||
                  (a.perms || '').toLowerCase().includes(q),
              );
            }
            if (onlyCheckedPerms) {
              actions = actions.filter((a) => checkedSet.has(a.menuId));
            }

            const pageChecked = checkedSet.has(row.pageNode.menuId);
            if (onlyCheckedPerms && !pageChecked && actions.length === 0) {
              return null;
            }
            if (q && !pageMatch && actions.length === 0) {
              return null;
            }
            return { ...row, actions };
          })
          .filter((item): item is PermissionPageRow => item !== null);

        return { ...sec, rows };
      })
      .filter((sec) => sec.rows.length > 0);
  }, [moduleSections, activeModuleId, permKeyword, onlyCheckedPerms, checkedSet]);

  const currentViewIds = React.useMemo(() => {
    const ids = new Set<number>();
    for (const sec of visibleSections) {
      ids.add(sec.moduleNode.menuId);
      for (const row of sec.rows) {
        ids.add(row.pageNode.menuId);
        for (const act of row.actions) {
          ids.add(act.menuId);
        }
      }
    }
    return Array.from(ids);
  }, [visibleSections]);

  const currentDataScopeMeta =
    DATA_SCOPE_OPTIONS.find((item) => Number(item.value) === dsType) ?? DATA_SCOPE_OPTIONS[0];

  const filteredMutexRules = React.useMemo(() => {
    const rules = workspaceQuery.data?.mutexRules ?? [];
    const q = mutexKeyword.trim().toLowerCase();
    if (!q) return rules;
    return rules.filter(
      (r) =>
        (r.roleName1 || '').toLowerCase().includes(q) ||
        (r.roleName2 || '').toLowerCase().includes(q),
    );
  }, [workspaceQuery.data?.mutexRules, mutexKeyword]);

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="角色与权限治理"
        badge={
          <Badge tone="neutral" className="tabular-nums">
            共 {roles.length} 个角色
          </Badge>
        }
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void rolesQuery.refetch()}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button
              size="sm"
              onClick={() => {
                setCreateForm({ roleName: '', roleKey: '', roleSort: roles.length + 1, dsType: 1 });
                setCreateOpen(true);
              }}
            >
              <IconPlus className="size-3.5" stroke={1.9} />
              新建角色
            </Button>
          </>
        }
      />

      <div className="grid min-h-0 flex-1 grid-cols-1 gap-3 overflow-hidden p-4 lg:grid-cols-[280px_minmax(0,1fr)]">
        {/* 左侧角色列表（带实时搜索与防误删确认） */}
        <div className="flex min-h-0 flex-col overflow-hidden rounded-[12px] border border-border bg-card">
          <div className="space-y-2 border-b border-border px-3 py-2.5">
            <div className="flex items-center justify-between text-xs font-semibold text-foreground">
              <span>角色列表</span>
              <span className="font-mono text-[11px] font-normal text-muted-foreground tabular-nums">
                {filteredRoles.length} / {roles.length}
              </span>
            </div>
            <div className="relative">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={roleKeyword}
                onChange={(e) => setRoleKeyword(e.target.value)}
                placeholder="搜索角色名称或标识…"
                className="h-7.5 pl-8 text-xs"
              />
            </div>
          </div>

          <div className="min-h-0 flex-1 space-y-1 overflow-y-auto p-2">
            {rolesQuery.isLoading ? (
              <div className="space-y-1.5 p-1">
                {Array.from({ length: 8 }).map((_, i) => (
                  <Skeleton key={i} className="h-12 w-full rounded-[8px]" />
                ))}
              </div>
            ) : filteredRoles.length === 0 ? (
              <div className="py-10 text-center text-xs text-muted-foreground">未找到匹配的角色</div>
            ) : (
              filteredRoles.map((role) => {
                const active = role.roleId === selectedRoleId;
                const isProtectedAdmin = role.roleKey === 'admin';
                const scopeShort =
                  DATA_SCOPE_OPTIONS.find((opt) => Number(opt.value) === (role.dsType ?? 1))?.shortLabel ??
                  '全部数据';

                return (
                  <div
                    key={role.roleId}
                    onClick={() => setSelectedRoleId(role.roleId)}
                    className={cn(
                      'group flex cursor-pointer items-center justify-between gap-2 rounded-[8px] border px-2.5 py-2 transition-colors',
                      active
                        ? 'border-primary/30 bg-primary/8 text-foreground'
                        : 'border-transparent hover:bg-muted/70',
                    )}
                  >
                    <div className="min-w-0 flex-1">
                      <div className="flex items-center gap-1.5">
                        <span
                          className={cn(
                            'truncate text-[13px]',
                            active ? 'font-semibold text-primary' : 'font-medium text-foreground',
                          )}
                        >
                          {role.roleName}
                        </span>
                      </div>
                      <div className="mt-0.5 flex items-center gap-1.5 text-[11px] text-muted-foreground">
                        <span className="truncate font-mono">{role.roleKey}</span>
                        <span>·</span>
                        <span className="shrink-0">{scopeShort}</span>
                      </div>
                    </div>
                    {!isProtectedAdmin ? (
                      <Button
                        size="icon-xs"
                        variant="ghost"
                        title="删除角色"
                        className="opacity-0 transition-opacity group-hover:opacity-100"
                        onClick={(e) => {
                          e.stopPropagation();
                          setDeleteTarget(role);
                        }}
                      >
                        <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                      </Button>
                    ) : (
                      <Badge tone="neutral" className="shrink-0 text-[10px]">
                        系统
                      </Badge>
                    )}
                  </div>
                );
              })
            )}
          </div>
        </div>

        {/* 右侧全高全宽 RBAC 权限矩阵工作区 */}
        <Card className="flex min-h-0 flex-1 flex-col overflow-hidden">
          <CardHeader className="shrink-0 flex-wrap gap-3 px-4 py-3">
            <div className="flex min-w-0 flex-wrap items-center gap-2">
              <IconShieldLock className="size-4 shrink-0 text-primary" stroke={1.8} />
              <CardTitle className="text-[14px]">
                {workspaceQuery.data?.role.roleName || '请选择左侧角色'}
              </CardTitle>
              {workspaceQuery.data ? (
                <>
                  <Badge tone="neutral" className="font-mono text-[11px]">
                    {workspaceQuery.data.role.roleKey}
                  </Badge>
                  <Badge tone="info" className="text-[11px]">
                    {currentDataScopeMeta.label}
                  </Badge>
                  <Badge tone="success" className="tabular-nums text-[11px]">
                    已授权 {checkedMenuIds.length} / {allMenuIds.length} 项
                  </Badge>
                  {hasUnsavedChanges ? (
                    <Badge tone="warning" dot className="text-[11px]">
                      有未保存变更
                    </Badge>
                  ) : null}
                </>
              ) : null}
            </div>
            {selectedRoleId ? (
              <Button
                size="sm"
                disabled={saveWorkspaceMutation.isPending}
                onClick={() => saveWorkspaceMutation.mutate()}
              >
                <IconDeviceFloppy className="size-3.5" stroke={1.8} />
                {saveWorkspaceMutation.isPending ? '保存中…' : '保存当前角色配置'}
              </Button>
            ) : null}
          </CardHeader>

          <CardContent className="flex min-h-0 flex-1 flex-col overflow-hidden p-4">
            {workspaceQuery.isLoading ? (
              <div className="space-y-3">
                <Skeleton className="h-9 w-80 rounded-[8px]" />
                <Skeleton className="h-10 w-full rounded-[8px]" />
                <Skeleton className="h-64 w-full rounded-[10px]" />
              </div>
            ) : workspaceQuery.data ? (
              <Tabs
                value={activeTab}
                onValueChange={(v) => setActiveTab(String(v))}
                className="flex min-h-0 flex-1 flex-col"
              >
                <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 pb-3">
                  <TabsList variant="tray">
                    <TabsTrigger value="menus">
                      功能与菜单权限 ({checkedMenuIds.length})
                    </TabsTrigger>
                    <TabsTrigger value="scope">基础信息与数据范围</TabsTrigger>
                    <TabsTrigger value="mutex">
                      角色互斥规则 ({workspaceQuery.data.mutexRules?.length ?? 0})
                    </TabsTrigger>
                  </TabsList>

                  {activeTab === 'menus' ? (
                    <div className="flex flex-wrap items-center gap-1.5">
                      <div className="relative w-56">
                        <IconSearch
                          className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-muted-foreground"
                          stroke={1.75}
                        />
                        <Input
                          value={permKeyword}
                          onChange={(e) => setPermKeyword(e.target.value)}
                          placeholder="搜索菜单名或权限码…"
                          className="h-7.5 pl-8 text-xs"
                        />
                      </div>
                      <Button
                        type="button"
                        size="xs"
                        variant={onlyCheckedPerms ? 'default' : 'outline'}
                        onClick={() => setOnlyCheckedPerms((v) => !v)}
                      >
                        <IconFilter className="size-3.5" stroke={1.75} />
                        仅看已选
                      </Button>
                      <Button
                        type="button"
                        size="xs"
                        variant="outline"
                        disabled={currentViewIds.length === 0}
                        onClick={() => applyBatchIds(currentViewIds, true)}
                      >
                        <IconChecklist className="size-3.5" stroke={1.75} />
                        全选当前
                      </Button>
                      <Button
                        type="button"
                        size="xs"
                        variant="outline"
                        disabled={currentViewIds.length === 0}
                        onClick={() => applyBatchIds(currentViewIds, false)}
                      >
                        <IconX className="size-3.5" stroke={1.75} />
                        清空当前
                      </Button>
                    </div>
                  ) : null}
                </div>

                {/* Tab 1: 模块化二维权限矩阵（彻底铺满宽屏与剩余高度） */}
                <TabsContent value="menus" className="mt-0 flex min-h-0 flex-1 flex-col gap-3">
                  {/* 顶层业务模块横向筛选胶囊 */}
                  <div className="flex shrink-0 flex-wrap items-center gap-1.5 rounded-[8px] border border-border bg-muted/25 p-1.5">
                    <button
                      type="button"
                      onClick={() => setActiveModuleId('ALL')}
                      className={cn(
                        'inline-flex h-7 cursor-pointer items-center gap-1.5 rounded-[6px] px-2.5 text-xs font-medium transition-colors',
                        activeModuleId === 'ALL'
                          ? 'bg-foreground text-background'
                          : 'text-muted-foreground hover:bg-muted hover:text-foreground',
                      )}
                    >
                      <span>全部模块</span>
                      <span
                        className={cn(
                          'font-mono text-[10.5px] tabular-nums',
                          activeModuleId === 'ALL' ? 'text-background/80' : 'text-muted-foreground',
                        )}
                      >
                        {checkedMenuIds.length}/{allMenuIds.length}
                      </span>
                    </button>

                    {moduleSections.map((sec) => {
                      const idStr = String(sec.moduleNode.menuId);
                      const active = activeModuleId === idStr;
                      const selectedCount = sec.allIds.filter((id) => checkedSet.has(id)).length;
                      return (
                        <button
                          key={sec.moduleNode.menuId}
                          type="button"
                          onClick={() => setActiveModuleId(idStr)}
                          className={cn(
                            'inline-flex h-7 cursor-pointer items-center gap-1.5 rounded-[6px] px-2.5 text-xs font-medium transition-colors',
                            active
                              ? 'bg-foreground text-background'
                              : 'text-muted-foreground hover:bg-muted hover:text-foreground',
                          )}
                        >
                          <span>{sec.moduleNode.menuName}</span>
                          <span
                            className={cn(
                              'font-mono text-[10.5px] tabular-nums',
                              active
                                ? 'text-background/80'
                                : selectedCount > 0
                                  ? 'text-primary'
                                  : 'text-muted-foreground',
                            )}
                          >
                            {selectedCount}/{sec.allIds.length}
                          </span>
                        </button>
                      );
                    })}
                  </div>

                  {/* 二维权限矩阵滚动主区 */}
                  <div className="min-h-0 flex-1 space-y-3 overflow-y-auto pr-1">
                    {visibleSections.length === 0 ? (
                      <div className="flex h-48 flex-col items-center justify-center gap-1 rounded-[10px] border border-dashed border-border text-xs text-muted-foreground">
                        <span>当前筛选条件下没有匹配的权限项</span>
                        {(permKeyword || onlyCheckedPerms) ? (
                          <Button
                            type="button"
                            size="xs"
                            variant="ghost"
                            onClick={() => {
                              setPermKeyword('');
                              setOnlyCheckedPerms(false);
                            }}
                          >
                            重置筛选条件
                          </Button>
                        ) : null}
                      </div>
                    ) : (
                      visibleSections.map((sec) => {
                        const modSelectedCount = sec.allIds.filter((id) => checkedSet.has(id)).length;
                        const modAllSelected = sec.allIds.length > 0 && modSelectedCount === sec.allIds.length;
                        return (
                          <div
                            key={sec.moduleNode.menuId}
                            className="overflow-hidden rounded-[10px] border border-border bg-card"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border bg-muted/35 px-3.5 py-2">
                              <label className="flex cursor-pointer items-center gap-2">
                                <Checkbox
                                  checked={modAllSelected}
                                  onCheckedChange={(v) =>
                                    toggleNodeWithCascade(sec.moduleNode, Boolean(v))
                                  }
                                />
                                <span className="text-[13px] font-semibold text-foreground">
                                  {sec.moduleNode.menuName}
                                </span>
                                <Badge tone="purple" className="text-[10px]">
                                  模块
                                </Badge>
                              </label>
                              <div className="flex items-center gap-2 text-[11px] text-muted-foreground tabular-nums">
                                <span>
                                  已选 {modSelectedCount} / {sec.allIds.length} 项
                                </span>
                              </div>
                            </div>

                            <div className="divide-y divide-border/70">
                              {sec.rows.map((row) => {
                                const pageChecked = checkedSet.has(row.pageNode.menuId);
                                return (
                                  <div
                                    key={row.pageNode.menuId}
                                    className="grid grid-cols-1 gap-3 px-3.5 py-2.5 lg:grid-cols-[240px_minmax(0,1fr)]"
                                  >
                                    {/* 左列：页面菜单总开关 */}
                                    <div className="flex items-start gap-2 pt-0.5 lg:border-r lg:border-border/60 lg:pr-3">
                                      <Checkbox
                                        className="mt-0.5"
                                        checked={pageChecked}
                                        onCheckedChange={(v) =>
                                          toggleNodeWithCascade(row.pageNode, Boolean(v))
                                        }
                                      />
                                      <div className="min-w-0 flex-1">
                                        {row.groupTrail.length > 0 ? (
                                          <div className="truncate text-[10.5px] text-muted-foreground">
                                            {row.groupTrail.join(' / ')}
                                          </div>
                                        ) : null}
                                        <div className="flex items-center gap-1.5">
                                          <span className="truncate text-[12.5px] font-medium text-foreground">
                                            {row.pageNode.menuName}
                                          </span>
                                          <Badge tone="info" className="shrink-0 text-[10px]">
                                            页面
                                          </Badge>
                                        </div>
                                        {row.pageNode.perms ? (
                                          <div className="mt-0.5 truncate font-mono text-[10.5px] text-muted-foreground">
                                            {row.pageNode.perms}
                                          </div>
                                        ) : null}
                                      </div>
                                    </div>

                                    {/* 右列：多列横向平铺的操作按钮权限矩阵 */}
                                    <div className="min-w-0">
                                      {row.actions.length === 0 ? (
                                        <div className="flex h-full items-center text-[11.5px] text-muted-foreground">
                                          仅页面访问权限，无细分操作按钮
                                        </div>
                                      ) : (
                                        <div className="grid grid-cols-1 gap-1.5 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-4">
                                          {row.actions.map((action) => {
                                            const actChecked = checkedSet.has(action.menuId);
                                            return (
                                              <label
                                                key={action.menuId}
                                                className={cn(
                                                  'flex cursor-pointer items-start gap-2 rounded-[7px] border px-2.5 py-1.5 transition-colors',
                                                  actChecked
                                                    ? 'border-primary/35 bg-primary/5'
                                                    : 'border-border/70 bg-background hover:bg-muted/50',
                                                )}
                                              >
                                                <Checkbox
                                                  className="mt-0.5"
                                                  checked={actChecked}
                                                  onCheckedChange={(v) =>
                                                    toggleNodeWithCascade(action, Boolean(v))
                                                  }
                                                />
                                                <div className="min-w-0 flex-1">
                                                  <div className="truncate text-xs font-medium text-foreground">
                                                    {action.menuName}
                                                  </div>
                                                  {action.perms ? (
                                                    <div
                                                      className="truncate font-mono text-[10.5px] text-muted-foreground"
                                                      title={action.perms}
                                                    >
                                                      {action.perms}
                                                    </div>
                                                  ) : null}
                                                </div>
                                              </label>
                                            );
                                          })}
                                        </div>
                                      )}
                                    </div>
                                  </div>
                                );
                              })}
                            </div>
                          </div>
                        );
                      })
                    )}
                  </div>
                </TabsContent>

                {/* Tab 2: 基础信息与数据权限范围（双栏平衡排版） */}
                <TabsContent value="scope" className="mt-0 min-h-0 flex-1 overflow-y-auto">
                  <div className="grid w-full grid-cols-1 gap-4 lg:grid-cols-2">
                    <Card>
                      <CardHeader className="flex-col items-start gap-1">
                        <CardTitle className="text-sm">角色基础档案</CardTitle>
                        <CardDescription>修改后需点击右上角「保存当前角色配置」生效</CardDescription>
                      </CardHeader>
                      <CardContent className="space-y-3 text-xs">
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">角色名称 *</label>
                          <Input value={roleName} onChange={(e) => setRoleName(e.target.value)} />
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">权限标识（roleKey）*</label>
                          <Input
                            value={roleKey}
                            onChange={(e) => setRoleKey(e.target.value)}
                            disabled={workspaceQuery.data.role.roleKey === 'admin'}
                            className="font-mono"
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="font-medium text-muted-foreground">数据权限范围</label>
                          <Select value={String(dsType)} onValueChange={(v) => setDsType(Number(v || 1))}>
                            <SelectTrigger>
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              {DATA_SCOPE_OPTIONS.map((opt) => (
                                <SelectItem key={opt.value} value={opt.value}>
                                  {opt.label}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        </div>

                        {dsType === 2 ? (
                          <div className="space-y-1.5 pt-1">
                            <div className="flex items-center justify-between">
                              <span className="font-medium text-muted-foreground">
                                自定义授权部门（已选 {checkedDeptIds.length} 个）
                              </span>
                            </div>
                            <div className="max-h-56 space-y-1 overflow-y-auto rounded-[8px] border border-border p-2">
                              {flatDepts.length === 0 ? (
                                <div className="py-4 text-center text-muted-foreground">暂无部门数据</div>
                              ) : (
                                flatDepts.map((dept) => {
                                  const selected = checkedDeptIds.includes(dept.deptId);
                                  return (
                                    <label
                                      key={dept.deptId}
                                      style={{ paddingLeft: `${dept.depth * 14 + 6}px` }}
                                      className="flex cursor-pointer items-center gap-2 rounded-[5px] py-1 pr-2 hover:bg-muted/60"
                                    >
                                      <Checkbox
                                        checked={selected}
                                        onCheckedChange={(checked) => {
                                          setCheckedDeptIds((prev) =>
                                            checked
                                              ? Array.from(new Set([...prev, dept.deptId]))
                                              : prev.filter((id) => id !== dept.deptId),
                                          );
                                        }}
                                      />
                                      <span className="truncate text-foreground">{dept.deptName}</span>
                                    </label>
                                  );
                                })
                              )}
                            </div>
                          </div>
                        ) : null}
                      </CardContent>
                    </Card>

                    <Card>
                      <CardHeader className="flex-col items-start gap-1">
                        <CardTitle className="flex items-center gap-1.5 text-sm">
                          <IconShieldCheck className="size-4 text-emerald-600" stroke={1.8} />
                          <span>数据权限级别说明</span>
                        </CardTitle>
                        <CardDescription>点击任一级别卡片可直接切换当前角色的数据隔离范围</CardDescription>
                      </CardHeader>
                      <CardContent className="space-y-2 text-xs">
                        {DATA_SCOPE_OPTIONS.map((opt) => {
                          const active = Number(opt.value) === dsType;
                          return (
                            <button
                              key={opt.value}
                              type="button"
                              onClick={() => setDsType(Number(opt.value))}
                              className={cn(
                                'flex w-full cursor-pointer items-start justify-between gap-2 rounded-[8px] border px-3 py-2.5 text-left transition-colors',
                                active
                                  ? 'border-primary/40 bg-primary/5'
                                  : 'border-border hover:bg-muted/50',
                              )}
                            >
                              <div>
                                <div className="font-medium text-foreground">{opt.label}</div>
                                <div className="mt-0.5 text-[11.5px] text-muted-foreground">{opt.desc}</div>
                              </div>
                              {active ? (
                                <IconCheck className="mt-0.5 size-4 shrink-0 text-primary" stroke={2.2} />
                              ) : null}
                            </button>
                          );
                        })}
                      </CardContent>
                    </Card>
                  </div>
                </TabsContent>

                {/* Tab 3: 角色互斥规则（三列紧凑卡片网格） */}
                <TabsContent value="mutex" className="mt-0 flex min-h-0 flex-1 flex-col gap-3">
                  <div className="flex shrink-0 flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border bg-muted/25 p-2.5">
                    <div className="flex flex-wrap items-center gap-2">
                      <Select value={mutexTargetId} onValueChange={(v) => setMutexTargetId(v || '')}>
                        <SelectTrigger className="h-8 w-64 bg-card text-xs">
                          <SelectValue placeholder="选择与当前角色互斥的目标角色" />
                        </SelectTrigger>
                        <SelectContent>
                          {roles
                            .filter((r) => r.roleId !== selectedRoleId)
                            .map((r) => (
                              <SelectItem key={r.roleId} value={String(r.roleId)}>
                                {r.roleName}（{r.roleKey}）
                              </SelectItem>
                            ))}
                        </SelectContent>
                      </Select>
                      <Button
                        size="sm"
                        disabled={!mutexTargetId || addMutexMutation.isPending}
                        onClick={() => addMutexMutation.mutate()}
                      >
                        <IconPlus className="size-3.5" stroke={1.8} />
                        添加互斥约束
                      </Button>
                    </div>

                    <div className="relative w-56">
                      <IconSearch
                        className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-muted-foreground"
                        stroke={1.75}
                      />
                      <Input
                        value={mutexKeyword}
                        onChange={(e) => setMutexKeyword(e.target.value)}
                        placeholder="搜索已配置的互斥规则…"
                        className="h-8 bg-card pl-8 text-xs"
                      />
                    </div>
                  </div>

                  <div className="min-h-0 flex-1 overflow-y-auto pr-1">
                    {filteredMutexRules.length === 0 ? (
                      <div className="flex h-40 items-center justify-center rounded-[10px] border border-dashed border-border text-xs text-muted-foreground">
                        暂无匹配的角色互斥规则
                      </div>
                    ) : (
                      <div className="grid grid-cols-1 gap-2 md:grid-cols-2 xl:grid-cols-3">
                        {filteredMutexRules.map((rule) => (
                          <div
                            key={rule.id}
                            className="flex items-center justify-between gap-2 rounded-[8px] border border-border bg-card px-3 py-2.5 text-xs transition-colors hover:border-slate-300"
                          >
                            <div className="min-w-0 flex-1">
                              <div className="flex flex-wrap items-center gap-1.5">
                                <span className="truncate font-medium text-foreground">
                                  {rule.roleName1 || `角色#${rule.roleId1}`}
                                </span>
                                <Badge tone="warning" className="text-[10px]">
                                  互斥
                                </Badge>
                                <span className="truncate font-medium text-foreground">
                                  {rule.roleName2 || `角色#${rule.roleId2}`}
                                </span>
                              </div>
                            </div>
                            <Button
                              size="icon-xs"
                              variant="ghost"
                              title="移除该互斥规则"
                              disabled={deleteMutexMutation.isPending}
                              onClick={() => deleteMutexMutation.mutate(rule.id)}
                            >
                              <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                            </Button>
                          </div>
                        ))}
                      </div>
                    )}
                  </div>
                </TabsContent>
              </Tabs>
            ) : (
              <div className="flex flex-1 items-center justify-center text-xs text-muted-foreground">
                请从左侧选择一个角色查看权限工作区
              </div>
            )}
          </CardContent>
        </Card>
      </div>

      {/* 新建角色弹窗 */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>新建角色</DialogTitle>
            <DialogDescription>创建角色后可在右侧权限矩阵中按模块分配菜单与操作按钮权限。</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-1 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">角色名称 *</label>
              <Input
                value={createForm.roleName}
                onChange={(e) => setCreateForm((p) => ({ ...p, roleName: e.target.value }))}
                placeholder="如 财务审计员"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">权限标识 *</label>
              <Input
                value={createForm.roleKey}
                onChange={(e) => setCreateForm((p) => ({ ...p, roleKey: e.target.value }))}
                placeholder="如 finance_auditor"
                className="font-mono"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-muted-foreground">默认数据权限范围</label>
              <Select
                value={String(createForm.dsType)}
                onValueChange={(v) => setCreateForm((p) => ({ ...p, dsType: Number(v || 1) }))}
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {DATA_SCOPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCreateOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={!createForm.roleName.trim() || !createForm.roleKey.trim() || createRoleMutation.isPending}
              onClick={() => createRoleMutation.mutate()}
            >
              创建
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除角色二次确认弹窗 */}
      <ConfirmAlertDialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
        title={`确认删除角色「${deleteTarget?.roleName ?? ''}」`}
        description="删除后该角色将立即失效，请确保已将关联员工调整至其他岗位角色。"
        destructive
        confirmLabel="确认删除"
        loading={deleteRoleMutation.isPending}
        onConfirm={() => {
          if (deleteTarget) {
            deleteRoleMutation.mutate(deleteTarget.roleId);
          }
        }}
      />
    </div>
  );
}

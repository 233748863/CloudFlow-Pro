import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconChevronDown,
  IconChevronRight,
  IconEdit,
  IconPlus,
  IconRefresh,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import {
  createMenu,
  deleteMenu,
  getMenuTree,
  updateMenu,
  type SysMenuTreeVO,
} from '@/services/system/access';
import { getErrorMessage } from '@/utils/errorMessage';

interface FlatMenuRow {
  menu: SysMenuTreeVO;
  depth: number;
  hasChildren: boolean;
}

export default function MenuManagePage() {
  const queryClient = useQueryClient();
  const [keyword, setKeyword] = React.useState('');
  const [expanded, setExpanded] = React.useState<Record<number, boolean>>({});
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [editing, setEditing] = React.useState<SysMenuTreeVO | null>(null);
  const [form, setForm] = React.useState({
    parentId: 0,
    menuName: '',
    menuType: 'C',
    orderNum: 1,
    path: '',
    component: '',
    perms: '',
    visible: '0',
    status: '0',
  });

  const menuQuery = useQuery({
    queryKey: ['access', 'menu-tree', keyword],
    queryFn: () => getMenuTree({ menuName: keyword.trim() || undefined }),
  });

  const flatRows = React.useMemo<FlatMenuRow[]>(() => {
    const out: FlatMenuRow[] = [];
    const walk = (nodes: SysMenuTreeVO[], depth: number) => {
      for (const node of nodes) {
        const hasChildren = Boolean(node.children?.length);
        out.push({ menu: node, depth, hasChildren });
        if (hasChildren && (keyword.trim() || expanded[node.menuId])) {
          walk(node.children!, depth + 1);
        }
      }
    };
    walk(menuQuery.data ?? [], 0);
    return out;
  }, [menuQuery.data, expanded, keyword]);

  const saveMutation = useMutation({
    mutationFn: async () => {
      if (editing) {
        await updateMenu({ ...form, menuId: editing.menuId, version: editing.version });
      } else {
        await createMenu(form);
      }
    },
    onSuccess: async () => {
      toast.success(editing ? '菜单已更新' : '菜单已创建');
      setDialogOpen(false);
      await queryClient.invalidateQueries({ queryKey: ['access', 'menu-tree'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存菜单失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (menuId: number) => deleteMenu(menuId),
    onSuccess: async () => {
      toast.success('菜单已删除');
      await queryClient.invalidateQueries({ queryKey: ['access', 'menu-tree'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除菜单失败')),
  });

  const openModal = (parentId: number, row?: SysMenuTreeVO) => {
    setEditing(row ?? null);
    setForm({
      parentId: row ? row.parentId : parentId,
      menuName: row?.menuName ?? '',
      menuType: row?.menuType ?? 'C',
      orderNum: row?.orderNum ?? 1,
      path: row?.path ?? '',
      component: row?.component ?? '',
      perms: row?.perms ?? '',
      visible: row?.visible ?? '0',
      status: row?.status ?? '0',
    });
    setDialogOpen(true);
  };

  const columns: DataTableColumn<FlatMenuRow>[] = [
    {
      key: 'menuName',
      title: '菜单名称',
      render: ({ menu, depth, hasChildren }) => (
        <div style={{ paddingLeft: `${depth * 18}px` }} className="flex items-center gap-1.5">
          {hasChildren ? (
            <button
              type="button"
              onClick={() => setExpanded((prev) => ({ ...prev, [menu.menuId]: !prev[menu.menuId] }))}
              className="cursor-pointer text-slate-400 hover:text-foreground"
            >
              {expanded[menu.menuId] ? <IconChevronDown className="size-3.5" /> : <IconChevronRight className="size-3.5" />}
            </button>
          ) : (
            <span className="size-3.5 shrink-0" />
          )}
          <span className="font-medium">{menu.menuName}</span>
        </div>
      ),
    },
    {
      key: 'menuType',
      title: '类型',
      width: 80,
      render: ({ menu }) => (
        <Badge tone={menu.menuType === 'M' ? 'purple' : menu.menuType === 'C' ? 'info' : 'neutral'}>
          {menu.menuType === 'M' ? '目录' : menu.menuType === 'C' ? '菜单' : '按钮'}
        </Badge>
      ),
    },
    { key: 'orderNum', title: '排序', width: 70, render: ({ menu }) => <span className="tabular-nums">{menu.orderNum ?? 0}</span> },
    { key: 'path', title: '路由地址', render: ({ menu }) => <span className="font-mono text-xs text-muted-foreground">{menu.path || '-'}</span> },
    { key: 'component', title: '组件路径', render: ({ menu }) => <span className="font-mono text-xs text-muted-foreground">{menu.component || '-'}</span> },
    { key: 'perms', title: '权限标识', render: ({ menu }) => <span className="font-mono text-xs">{menu.perms || '-'}</span> },
    {
      key: 'actions',
      title: '操作',
      width: 130,
      align: 'right',
      render: ({ menu }) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="icon-xs" variant="ghost" title="新增子菜单" onClick={() => openModal(menu.menuId)}>
            <IconPlus className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="编辑" onClick={() => openModal(menu.parentId, menu)}>
            <IconEdit className="size-3.5" />
          </Button>
          <Button size="icon-xs" variant="ghost" title="删除" onClick={() => deleteMutation.mutate(menu.menuId)}>
            <IconTrash className="size-3.5 text-destructive" />
          </Button>
        </div>
      ),
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="菜单与权限树管理"
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => void menuQuery.refetch()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            <Button size="sm" onClick={() => openModal(0)}>
              <IconPlus className="size-3.5" />
              新建顶级菜单
            </Button>
          </>
        }
        filterBar={
          <Input
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="搜索菜单名称…"
            className="w-64"
          />
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={flatRows}
          rowKey={(row) => row.menu.menuId}
          loading={menuQuery.isLoading}
        />
      </div>

      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader><DialogTitle>{editing ? '编辑菜单' : '新建菜单'}</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">菜单名称</label>
              <Input value={form.menuName} onChange={(e) => setForm((p) => ({ ...p, menuName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">类型</label>
              <Select value={form.menuType} onValueChange={(v) => setForm((p) => ({ ...p, menuType: v || 'C' }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="M">目录 (M)</SelectItem>
                  <SelectItem value="C">页面菜单 (C)</SelectItem>
                  <SelectItem value="F">按钮权限 (F)</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">路由路径</label>
              <Input value={form.path} onChange={(e) => setForm((p) => ({ ...p, path: e.target.value }))} placeholder="/system/..." />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">排序</label>
              <Input type="number" value={form.orderNum} onChange={(e) => setForm((p) => ({ ...p, orderNum: Number(e.target.value) }))} />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">前端组件路径</label>
              <Input value={form.component} onChange={(e) => setForm((p) => ({ ...p, component: e.target.value }))} placeholder="pages/system/..." />
            </div>
            <div className="space-y-1 col-span-2">
              <label className="text-xs font-medium text-muted-foreground">权限标识</label>
              <Input value={form.perms} onChange={(e) => setForm((p) => ({ ...p, perms: e.target.value }))} placeholder="system:menu:list" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>取消</Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

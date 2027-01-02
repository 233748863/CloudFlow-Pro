import * as React from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBuilding,
  IconChevronDown,
  IconChevronRight,
  IconCopy,
  IconEye,
  IconEyeOff,
  IconMail,
  IconPhone,
  IconRefresh,
  IconSearch,
  IconShieldCheck,
  IconUser,
  IconUsers,
  IconX,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Sheet, SheetContent, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { useBreakpoint } from '@/hooks/useBreakpoint';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { copyToClipboard } from '@/utils/clipboard';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  oaDirectoryApi,
  type DirectoryDeptVO,
  type DirectoryEmployeeSensitiveVO,
  type DirectoryEmployeeVO,
} from '@/services/oa/directory';

function buildDeptTree(raw: DirectoryDeptVO[]): DirectoryDeptVO[] {
  if (!Array.isArray(raw) || raw.length === 0) return [];
  const alreadyNested = raw.some((d) => Array.isArray(d.children) && d.children.length > 0);
  if (alreadyNested) return raw;

  const map = new Map<number, DirectoryDeptVO>();
  for (const item of raw) {
    map.set(item.deptId, { ...item, children: [] });
  }
  const roots: DirectoryDeptVO[] = [];
  for (const node of map.values()) {
    if (node.parentId && map.has(node.parentId)) {
      map.get(node.parentId)!.children!.push(node);
    } else {
      roots.push(node);
    }
  }
  const sortNodes = (nodes: DirectoryDeptVO[]) => {
    nodes.sort((a, b) => (a.orderNum ?? 0) - (b.orderNum ?? 0));
    for (const n of nodes) {
      if (n.children && n.children.length > 0) sortNodes(n.children);
    }
  };
  sortNodes(roots);
  return roots;
}

function filterDeptTree(nodes: DirectoryDeptVO[], keyword: string): DirectoryDeptVO[] {
  if (!keyword.trim()) return nodes;
  const kw = keyword.trim().toLowerCase();
  const res: DirectoryDeptVO[] = [];
  for (const node of nodes) {
    const filteredChildren = node.children ? filterDeptTree(node.children, kw) : [];
    const selfMatch =
      (node.deptName || '').toLowerCase().includes(kw) ||
      (node.leader || '').toLowerCase().includes(kw);
    if (selfMatch || filteredChildren.length > 0) {
      res.push({ ...node, children: filteredChildren });
    }
  }
  return res;
}

function findDeptName(nodes: DirectoryDeptVO[], deptId: number | null): string | null {
  if (deptId === null) return null;
  for (const n of nodes) {
    if (n.deptId === deptId) return n.deptName;
    if (n.children && n.children.length > 0) {
      const found = findDeptName(n.children, deptId);
      if (found) return found;
    }
  }
  return null;
}

function getInitials(emp: DirectoryEmployeeVO): string {
  const name = (emp.nickName || emp.userName || '?').trim();
  return name.slice(-2);
}

function formatSex(sex?: string): string {
  if (sex === '0' || sex === 'M' || sex === 'MALE') return '男';
  if (sex === '1' || sex === 'F' || sex === 'FEMALE') return '女';
  return '未填写';
}

function isNormalStatus(status?: string): boolean {
  return !status || status === '0' || status.toUpperCase() === 'ACTIVE' || status.toUpperCase() === 'NORMAL';
}

export default function EmployeeDirectoryPage() {
  const queryClient = useQueryClient();
  const isMobile = useBreakpoint() === 'mobile';
  const [deptDrawerOpen, setDeptDrawerOpen] = React.useState(false);

  const [selectedDeptId, setSelectedDeptId] = React.useState<number | null>(null);
  const [deptSearch, setDeptSearch] = React.useState('');
  const [expandedDeptIds, setExpandedDeptIds] = React.useState<Set<number>>(new Set());

  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize] = React.useState(20);

  const [selectedEmployee, setSelectedEmployee] = React.useState<DirectoryEmployeeVO | null>(null);

  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setKeyword(keywordInput.trim());
      setPageNum(1);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [keywordInput]);

  const deptsQuery = useQuery({
    queryKey: ['oa', 'directory', 'depts'],
    queryFn: () => oaDirectoryApi.listDepts(),
  });

  const deptTree = React.useMemo(
    () => buildDeptTree(Array.isArray(deptsQuery.data) ? deptsQuery.data : []),
    [deptsQuery.data],
  );

  // 默认展开顶层部门节点
  React.useEffect(() => {
    if (deptTree.length > 0 && expandedDeptIds.size === 0) {
      setExpandedDeptIds(new Set(deptTree.map((d) => d.deptId)));
    }
  }, [deptTree, expandedDeptIds.size]);

  const visibleDeptTree = React.useMemo(
    () => filterDeptTree(deptTree, deptSearch),
    [deptTree, deptSearch],
  );

  const selectedDeptName = React.useMemo(
    () => findDeptName(deptTree, selectedDeptId),
    [deptTree, selectedDeptId],
  );

  const contactsQuery = useQuery({
    queryKey: ['oa', 'directory', 'contacts', keyword, selectedDeptId, pageNum, pageSize],
    queryFn: () =>
      oaDirectoryApi.listContacts({
        keyword: keyword || undefined,
        deptId: selectedDeptId ?? undefined,
        pageNum,
        pageSize,
      }),
    placeholderData: (prev) => prev,
  });

  const toggleExpand = (deptId: number) => {
    setExpandedDeptIds((prev) => {
      const next = new Set(prev);
      if (next.has(deptId)) {
        next.delete(deptId);
      } else {
        next.add(deptId);
      }
      return next;
    });
  };

  const handleSelectDept = (deptId: number | null) => {
    setSelectedDeptId(deptId);
    setPageNum(1);
  };

  const [revealedContact, setRevealedContact] = React.useState<DirectoryEmployeeSensitiveVO | null>(null);
  const [revealingContact, setRevealingContact] = React.useState(false);

  React.useEffect(() => {
    setRevealedContact(null);
    setRevealingContact(false);
  }, [selectedEmployee?.userId]);

  const handleTogglePlaintext = async (userId: number) => {
    if (revealedContact && revealedContact.userId === userId) {
      setRevealedContact(null);
      return;
    }
    setRevealingContact(true);
    try {
      const plain = await oaDirectoryApi.revealSensitive(userId);
      setRevealedContact(plain);
      toast.info('已展示联系方式明文，本次查看已记入审计日志');
    } catch (err) {
      toast.error(getErrorMessage(err, '无权查看联系方式明文'));
    } finally {
      setRevealingContact(false);
    }
  };

  const handleCopy = async (label: string, value?: string) => {
    if (!value) return;
    const ok = await copyToClipboard(value);
    if (ok) {
      toast.success(`已复制${label}`);
    } else {
      toast.error(`复制${label}失败`);
    }
  };

  const renderDeptNodes = (nodes: DirectoryDeptVO[], depth = 0): React.ReactNode =>
    nodes.map((node) => {
      const hasChildren = Boolean(node.children && node.children.length > 0);
      const isExpanded = deptSearch.trim().length > 0 || expandedDeptIds.has(node.deptId);
      const isSelected = selectedDeptId === node.deptId;

      return (
        <div key={node.deptId}>
          <div
            style={{ paddingLeft: `${depth * 14 + 6}px` }}
            className={cn(
              'group flex items-center gap-1 rounded-[6px] py-1.5 pr-2 text-xs transition-colors',
              isSelected
                ? 'bg-primary/10 font-medium text-primary'
                : 'text-foreground hover:bg-muted/60',
            )}
          >
            {hasChildren ? (
              <button
                type="button"
                onClick={(e) => {
                  e.stopPropagation();
                  toggleExpand(node.deptId);
                }}
                className="inline-flex size-4 shrink-0 cursor-pointer items-center justify-center rounded text-muted-foreground hover:bg-muted hover:text-foreground"
                aria-label={isExpanded ? '收起子部门' : '展开子部门'}
              >
                {isExpanded ? (
                  <IconChevronDown className="size-3.5" stroke={1.75} />
                ) : (
                  <IconChevronRight className="size-3.5" stroke={1.75} />
                )}
              </button>
            ) : (
              <span className="inline-block size-4 shrink-0" />
            )}

            <button
              type="button"
              onClick={() => handleSelectDept(node.deptId)}
              className="flex min-w-0 flex-1 cursor-pointer items-center justify-between gap-2 text-left"
            >
              <span className="truncate">{node.deptName}</span>
              {typeof node.memberCount === 'number' ? (
                <span className="shrink-0 text-[11px] tabular-nums text-muted-foreground">
                  {node.memberCount}
                </span>
              ) : null}
            </button>
          </div>

          {hasChildren && isExpanded ? (
            <div>{renderDeptNodes(node.children!, depth + 1)}</div>
          ) : null}
        </div>
      );
    });

  const columns: DataTableColumn<DirectoryEmployeeVO>[] = [
    {
      key: 'employee',
      title: '员工',
      render: (row) => (
        <div className="flex items-center gap-2.5">
          <div className="flex size-8 shrink-0 items-center justify-center rounded-full bg-primary/10 text-xs font-semibold text-primary">
            {getInitials(row)}
          </div>
          <div className="min-w-0">
            <div className="truncate font-medium text-foreground">
              {row.nickName || row.userName || '-'}
            </div>
            {row.userName ? (
              <div className="truncate text-xs text-muted-foreground">@{row.userName}</div>
            ) : null}
          </div>
        </div>
      ),
    },
    {
      key: 'deptName',
      title: '所属部门',
      width: 160,
      render: (row) => (
        <span className="text-xs text-foreground">{row.deptName || '未分配部门'}</span>
      ),
    },
    {
      key: 'postName',
      title: '岗位',
      width: 140,
      render: (row) => <span className="text-xs text-muted-foreground">{row.postName || '-'}</span>,
    },
    {
      key: 'phonenumber',
      title: '手机号（脱敏）',
      width: 145,
      render: (row) => (
        <span className="font-mono text-xs text-foreground">{row.phonenumber || '-'}</span>
      ),
    },
    {
      key: 'email',
      title: '邮箱（脱敏）',
      render: (row) => (
        <span className="truncate font-mono text-xs text-muted-foreground">{row.email || '-'}</span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 84,
      render: (row) => {
        const active = isNormalStatus(row.status);
        return (
          <Badge tone={active ? 'success' : 'neutral'} dot>
            {active ? '在职' : '停用'}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 84,
      align: 'right',
      render: (row) => (
        <Button
          variant="ghost"
          size="xs"
          onClick={(e) => {
            e.stopPropagation();
            setSelectedEmployee(row);
          }}
        >
          名片
        </Button>
      ),
    },
  ];

  const handleRefresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa', 'directory'] });
  };

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="企业通讯录"
        badge={<Badge tone="info">{contactsQuery.data?.total ?? 0} 位同事</Badge>}
        actions={
          <Button variant="outline" size="sm" onClick={handleRefresh}>
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-72">
                <IconSearch
                  className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  placeholder="搜索姓名、账号、手机号、邮箱或岗位..."
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  className="pl-8"
                />
              </div>

              {selectedDeptName ? (
                <Badge tone="info" size="md" className="gap-1.5">
                  <span>部门：{selectedDeptName}</span>
                  <button
                    type="button"
                    onClick={() => handleSelectDept(null)}
                    className="cursor-pointer rounded hover:bg-muted/60"
                    aria-label="清除部门筛选"
                  >
                    <IconX className="size-3" stroke={2} />
                  </button>
                </Badge>
              ) : null}
            </div>

            <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
              <IconShieldCheck className="size-3.5 text-primary" stroke={1.75} />
              <span>联系方式已启用企业脱敏保护</span>
            </div>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-3 sm:p-4 lg:flex-row">
        {isMobile ? (
          <div className="flex items-center justify-between gap-2">
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="min-h-10"
              onClick={() => setDeptDrawerOpen(true)}
            >
              <IconBuilding className="mr-1.5 size-4 text-primary" stroke={1.75} />
              {selectedDeptName ? `部门：${selectedDeptName}` : '按部门筛选'}
            </Button>
            {selectedDeptId !== null ? (
              <Button type="button" variant="ghost" size="sm" onClick={() => handleSelectDept(null)}>
                查看全部
              </Button>
            ) : null}
          </div>
        ) : (
        /* ==================== 左侧组织架构树 ==================== */
        <Card className="flex max-h-64 w-full shrink-0 flex-col overflow-hidden lg:max-h-none lg:w-72">
          <CardHeader className="py-2.5">
            <div className="flex items-center gap-1.5">
              <IconBuilding className="size-4 text-primary" stroke={1.75} />
              <CardTitle>组织架构</CardTitle>
            </div>
            <Badge tone="neutral">{deptTree.length} 根部门</Badge>
          </CardHeader>
          <div className="border-b border-border/60 p-2">
            <div className="relative">
              <IconSearch
                className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                placeholder="筛选部门名称..."
                value={deptSearch}
                onChange={(e) => setDeptSearch(e.target.value)}
                className="h-7 pl-8 text-xs"
              />
            </div>
          </div>
          <div className="min-h-0 flex-1 space-y-0.5 overflow-y-auto p-2">
            <button
              type="button"
              onClick={() => handleSelectDept(null)}
              className={cn(
                'flex w-full cursor-pointer items-center gap-2 rounded-[6px] px-2.5 py-1.5 text-left text-xs transition-colors',
                selectedDeptId === null
                  ? 'bg-primary/10 font-medium text-primary'
                  : 'text-foreground hover:bg-muted/60',
              )}
            >
              <IconUsers className="size-3.5 shrink-0" stroke={1.75} />
              <span className="truncate">全部部门</span>
            </button>

            {deptsQuery.isLoading ? (
              <div className="py-6 text-center text-xs text-muted-foreground">
                正在加载部门架构...
              </div>
            ) : visibleDeptTree.length === 0 ? (
              <div className="py-6 text-center text-xs text-muted-foreground">无匹配部门</div>
            ) : (
              renderDeptNodes(visibleDeptTree)
            )}
          </div>
        </Card>
        )}

        <Sheet open={deptDrawerOpen} onOpenChange={setDeptDrawerOpen}>
          <SheetContent side="left" className="flex flex-col p-0">
            <SheetHeader className="px-4 py-3">
              <SheetTitle>按部门筛选员工</SheetTitle>
            </SheetHeader>
            <div className="border-b border-border/60 p-3">
              <Input
                placeholder="筛选部门名称..."
                value={deptSearch}
                onChange={(e) => setDeptSearch(e.target.value)}
                className="h-9 text-sm"
              />
            </div>
            <div
              className="min-h-0 flex-1 space-y-1 overflow-y-auto p-3"
              onClick={() => setDeptDrawerOpen(false)}
            >
              <button
                type="button"
                onClick={() => handleSelectDept(null)}
                className={cn(
                  'flex min-h-10 w-full cursor-pointer items-center gap-2 rounded-[8px] px-3 py-2 text-left text-sm transition-colors',
                  selectedDeptId === null
                    ? 'bg-primary/10 font-medium text-primary'
                    : 'text-foreground hover:bg-muted/60',
                )}
              >
                <IconUsers className="size-4 shrink-0" stroke={1.75} />
                <span className="truncate">全部部门</span>
              </button>
              {renderDeptNodes(visibleDeptTree)}
            </div>
          </SheetContent>
        </Sheet>

        {/* ==================== 右侧员工列表 ==================== */}
        <div className="flex min-h-0 min-w-0 flex-1 flex-col">
          <DataTablePro
            columns={columns}
            data={contactsQuery.data?.items ?? []}
            rowKey={(row) => row.userId}
            loading={contactsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={contactsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onRowClick={(row) => setSelectedEmployee(row)}
            activeRowKey={selectedEmployee?.userId ?? null}
            emptyTitle="未找到匹配员工"
            emptyDescription="尝试切换左侧部门或修改关键词重新查询"
            className="min-h-0 flex-1"
          />
        </div>
      </div>

      {/* ==================== 员工名片详情抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedEmployee)}
        onOpenChange={(open) => {
          if (!open) setSelectedEmployee(null);
        }}
        title={selectedEmployee?.nickName || selectedEmployee?.userName || '员工名片'}
        description={
          selectedEmployee
            ? `${selectedEmployee.deptName || '未分配部门'}${selectedEmployee.postName ? ` · ${selectedEmployee.postName}` : ''}`
            : undefined
        }
        size="md"
        headerExtra={
          selectedEmployee ? (
            <Badge tone={isNormalStatus(selectedEmployee.status) ? 'success' : 'neutral'} dot>
              {isNormalStatus(selectedEmployee.status) ? '在职' : '停用'}
            </Badge>
          ) : null
        }
      >
        {selectedEmployee ? (
          <div className="space-y-4 text-xs">
            <div className="flex items-center gap-3.5 rounded-[8px] border border-border bg-muted/25 p-4">
              <div className="flex size-12 shrink-0 items-center justify-center rounded-full bg-primary/15 text-base font-semibold text-primary">
                {getInitials(selectedEmployee)}
              </div>
              <div className="min-w-0 flex-1">
                <div className="text-[15px] font-semibold text-foreground">
                  {selectedEmployee.nickName || selectedEmployee.userName || '-'}
                </div>
                <div className="mt-0.5 text-xs text-muted-foreground">
                  账号：@{selectedEmployee.userName || '-'}
                  {selectedEmployee.employeeNo ? ` · 工号：${selectedEmployee.employeeNo}` : ''}
                </div>
              </div>
            </div>

            <Card>
              <CardHeader>
                <div className="flex items-center gap-1.5">
                  <IconUser className="size-4 text-primary" stroke={1.75} />
                  <CardTitle>组织档案</CardTitle>
                </div>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-3">
                <div>
                  <div className="text-muted-foreground">所属部门</div>
                  <div className="mt-1 font-medium text-foreground">
                    {selectedEmployee.deptName || '未分配'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">岗位职称</div>
                  <div className="mt-1 font-medium text-foreground">
                    {selectedEmployee.postName || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">性别</div>
                  <div className="mt-1 font-medium text-foreground">
                    {formatSex(selectedEmployee.sex)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">员工编号</div>
                  <div className="mt-1 font-mono font-medium text-foreground">
                    {selectedEmployee.employeeNo || '未关联工号'}
                  </div>
                </div>
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <div className="flex items-center gap-1.5">
                  <IconShieldCheck className="size-4 text-primary" stroke={1.75} />
                  <CardTitle>联系方式（合规脱敏）</CardTitle>
                </div>
                <div className="flex items-center gap-1.5">
                  <Badge tone={revealedContact ? 'warning' : 'info'}>
                    {revealedContact ? '明文已展开' : '已脱敏'}
                  </Badge>
                  {selectedEmployee.canViewPlaintext ? (
                    <Button
                      variant="outline"
                      size="xs"
                      disabled={revealingContact}
                      onClick={() => void handleTogglePlaintext(selectedEmployee.userId)}
                    >
                      {revealedContact ? (
                        <IconEyeOff className="mr-1 size-3.5" stroke={1.75} />
                      ) : (
                        <IconEye className="mr-1 size-3.5" stroke={1.75} />
                      )}
                      {revealingContact ? '加载中…' : revealedContact ? '隐藏明文' : '查看明文'}
                    </Button>
                  ) : null}
                </div>
              </CardHeader>
              <CardContent className="space-y-3">
                {(() => {
                  const displayPhone = revealedContact
                    ? revealedContact.phonenumber
                    : selectedEmployee.phonenumber;
                  const displayEmail = revealedContact
                    ? revealedContact.email
                    : selectedEmployee.email;
                  return (
                    <>
                      <div className="flex items-center justify-between rounded-[6px] border border-border bg-muted/20 px-3 py-2">
                        <div className="flex items-center gap-2">
                          <IconPhone className="size-4 text-muted-foreground" stroke={1.75} />
                          <div>
                            <div className="text-[11px] text-muted-foreground">手机号码</div>
                            <div className="font-mono text-xs font-medium text-foreground">
                              {displayPhone || '未登记'}
                            </div>
                          </div>
                        </div>
                        {displayPhone ? (
                          <div className="flex items-center gap-1">
                            {revealedContact && !displayPhone.includes('*') ? (
                              <a
                                href={`tel:${displayPhone.replace(/\s+/g, '')}`}
                                className="inline-flex min-h-8 items-center gap-1 rounded-[6px] bg-primary/10 px-2.5 text-xs font-medium text-primary hover:bg-primary/20"
                              >
                                <IconPhone className="size-3.5" stroke={1.75} />
                                拨打
                              </a>
                            ) : null}
                            <Button
                              variant="ghost"
                              size="xs"
                              onClick={() =>
                                void handleCopy(revealedContact ? '手机号' : '脱敏手机号', displayPhone)
                              }
                            >
                              <IconCopy className="size-3.5" stroke={1.75} />
                              复制
                            </Button>
                          </div>
                        ) : null}
                      </div>

                      <div className="flex items-center justify-between rounded-[6px] border border-border bg-muted/20 px-3 py-2">
                        <div className="flex min-w-0 items-center gap-2">
                          <IconMail className="size-4 shrink-0 text-muted-foreground" stroke={1.75} />
                          <div className="min-w-0">
                            <div className="text-[11px] text-muted-foreground">电子邮箱</div>
                            <div className="truncate font-mono text-xs font-medium text-foreground">
                              {displayEmail || '未登记'}
                            </div>
                          </div>
                        </div>
                        {displayEmail ? (
                          <div className="flex items-center gap-1">
                            {revealedContact && !displayEmail.includes('*') ? (
                              <a
                                href={`mailto:${displayEmail.trim()}`}
                                className="inline-flex min-h-8 items-center gap-1 rounded-[6px] bg-primary/10 px-2.5 text-xs font-medium text-primary hover:bg-primary/20"
                              >
                                <IconMail className="size-3.5" stroke={1.75} />
                                邮件
                              </a>
                            ) : null}
                            <Button
                              variant="ghost"
                              size="xs"
                              onClick={() =>
                                void handleCopy(revealedContact ? '电子邮箱' : '脱敏邮箱', displayEmail)
                              }
                            >
                              <IconCopy className="size-3.5" stroke={1.75} />
                              复制
                            </Button>
                          </div>
                        ) : null}
                      </div>
                    </>
                  );
                })()}
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>
    </div>
  );
}

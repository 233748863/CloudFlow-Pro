import React, { useCallback, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBuilding,
  IconChevronRight,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconUsers,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
import { useBusinessSearchFocus } from '@/hooks/useBusinessSearchFocus';
import { hrPeopleOrgApi } from '@/services/hr/peopleOrg';
import type {
  DeptTreeNode,
  HrEmployeeVO,
  HrHeadcountVO,
  HrJobLevelVO,
  HrPositionFamilyVO,
  HrSkillDefinitionVO,
  PositionOption,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

function flattenDepts(nodes: DeptTreeNode[], depth = 0): Array<{ node: DeptTreeNode; depth: number }> {
  const out: Array<{ node: DeptTreeNode; depth: number }> = [];
  for (const node of nodes) {
    out.push({ node, depth });
    if (node.children?.length) {
      out.push(...flattenDepts(node.children, depth + 1));
    }
  }
  return out;
}

export default function HrPeopleOrgPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('roster');
  const [selectedDeptId, setSelectedDeptId] = useState<number | undefined>(undefined);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [pageNum, setPageNum] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [drawerEmployeeId, setDrawerEmployeeId] = useState<number | null>(null);
  const [drawerTab, setDrawerTab] = useState('base');
  const [createOpen, setCreateOpen] = useState(false);

  const [newEmp, setNewEmp] = useState({
    name: '',
    phone: '',
    email: '',
    deptId: '',
    hireDate: '',
  });

  useBusinessSearchFocus(
    useCallback(async (identifier: number) => {
      setActiveTab('roster');
      setDrawerEmployeeId(identifier);
    }, []),
    useCallback(() => {
      setDrawerEmployeeId(null);
    }, []),
  );

  const deptTreeQuery = useQuery({
    queryKey: ['hr', 'dept-tree'],
    queryFn: () => hrPeopleOrgApi.getDeptTree(),
    staleTime: 60_000,
  });

  const flatDepts = useMemo(() => flattenDepts(deptTreeQuery.data ?? []), [deptTreeQuery.data]);

  const employeesQuery = useQuery({
    queryKey: ['hr', 'employees', { selectedDeptId, keyword, statusFilter, pageNum, pageSize }],
    queryFn: () =>
      hrPeopleOrgApi.listEmployees({
        deptId: selectedDeptId,
        keyword: keyword.trim() || undefined,
        employeeStatus: statusFilter === 'ALL' ? undefined : statusFilter,
        pageNum,
        pageSize,
      }),
    enabled: activeTab === 'roster',
  });

  const profileDrawerQuery = useQuery({
    queryKey: ['hr', 'employee-profile-drawer', drawerEmployeeId],
    queryFn: () => hrPeopleOrgApi.getEmployeeProfileDrawer(drawerEmployeeId!),
    enabled: drawerEmployeeId != null,
  });

  const positionsQuery = useQuery({
    queryKey: ['hr', 'positions', selectedDeptId],
    queryFn: () => hrPeopleOrgApi.listPositions({ deptId: selectedDeptId }),
    enabled: activeTab === 'positions',
  });

  const familiesQuery = useQuery({
    queryKey: ['hr', 'families'],
    queryFn: () => hrPeopleOrgApi.listFamilies(),
    enabled: activeTab === 'org',
  });

  const levelsQuery = useQuery({
    queryKey: ['hr', 'levels'],
    queryFn: () => hrPeopleOrgApi.listLevels(),
    enabled: activeTab === 'org',
  });

  const headcountsQuery = useQuery({
    queryKey: ['hr', 'headcounts', selectedDeptId],
    queryFn: () => hrPeopleOrgApi.listHeadcounts({ deptId: selectedDeptId }),
    enabled: activeTab === 'headcounts',
  });

  const skillsQuery = useQuery({
    queryKey: ['hr', 'skills'],
    queryFn: () => hrPeopleOrgApi.listSkills({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'skills',
  });

  const onboardingMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createEmployeeOnboardingRequest({
        name: newEmp.name.trim(),
        phone: newEmp.phone.trim() || undefined,
        email: newEmp.email.trim() || undefined,
        deptId: newEmp.deptId ? Number(newEmp.deptId) : selectedDeptId,
        hireDate: newEmp.hireDate || undefined,
      }),
    onSuccess: () => {
      toast.success('已发起入职申请，请前往审批中心或入离职工作台跟进');
      setCreateOpen(false);
      setNewEmp({ name: '', phone: '', email: '', deptId: '', hireDate: '' });
      void queryClient.invalidateQueries({ queryKey: ['hr', 'employees'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发起入职申请失败')),
  });

  const employeeColumns = useMemo<DataTableColumn<HrEmployeeVO>[]>(
    () => [
      {
        key: 'name',
        title: '姓名 / 工号',
        render: (row) => (
          <div>
            <div className="font-medium text-foreground">{row.name}</div>
            <div className="text-xs text-muted-foreground tabular-nums">{row.employeeNo || `#${row.id}`}</div>
          </div>
        ),
      },
      {
        key: 'dept',
        title: '部门 / 职位',
        render: (row) => (
          <div>
            <div className="text-foreground">{row.deptName || '—'}</div>
            <div className="text-xs text-muted-foreground">{row.positionName || row.postName || '—'}</div>
          </div>
        ),
      },
      {
        key: 'contact',
        title: '联系方式',
        render: (row) => (
          <div className="text-xs text-muted-foreground tabular-nums">
            <div>{row.phone || '—'}</div>
            <div>{row.email || ''}</div>
          </div>
        ),
      },
      {
        key: 'hireDate',
        title: '入职日期',
        width: 110,
        render: (row) => <span className="tabular-nums">{formatDateText(row.hireDate)}</span>,
      },
      {
        key: 'status',
        title: '状态',
        width: 96,
        render: (row) => {
          const meta = statusMeta(row.employeeStatus);
          return <Badge tone={meta.tone} dot>{meta.label}</Badge>;
        },
      },
    ],
    [],
  );

  const positionColumns = useMemo<DataTableColumn<PositionOption>[]>(
    () => [
      { key: 'code', title: '编码', width: 120, render: (r) => <span className="tabular-nums">{r.positionCode || '—'}</span> },
      { key: 'name', title: '职位名称', render: (r) => <span className="font-medium">{r.positionName}</span> },
      { key: 'dept', title: '所属部门', render: (r) => r.deptName || '—' },
      { key: 'post', title: '关联岗位', render: (r) => r.postName || '—' },
      {
        key: 'status',
        title: '状态',
        width: 90,
        render: (r) => <Badge tone={r.status === 0 ? 'neutral' : 'success'}>{r.status === 0 ? '停用' : '启用'}</Badge>,
      },
    ],
    [],
  );

  const headcountColumns = useMemo<DataTableColumn<HrHeadcountVO>[]>(
    () => [
      { key: 'dept', title: '部门', render: (r) => r.deptName || `#${r.deptId ?? '-'}` },
      { key: 'position', title: '职位', render: (r) => r.positionName || `#${r.positionId ?? '-'}` },
      { key: 'year', title: '年度', width: 90, render: (r) => <span className="tabular-nums">{r.year ?? '—'}</span> },
      { key: 'budget', title: '编制数', width: 90, align: 'right', render: (r) => <span className="tabular-nums">{r.budgetCount}</span> },
      { key: 'actual', title: '在编数', width: 90, align: 'right', render: (r) => <span className="tabular-nums">{r.actualCount}</span> },
      {
        key: 'gap',
        title: '缺口',
        width: 90,
        align: 'right',
        render: (r) => {
          const gap = (r.budgetCount ?? 0) - (r.actualCount ?? 0);
          return <Badge tone={gap > 0 ? 'warning' : gap < 0 ? 'danger' : 'success'}>{gap}</Badge>;
        },
      },
    ],
    [],
  );

  const skillColumns = useMemo<DataTableColumn<HrSkillDefinitionVO>[]>(
    () => [
      { key: 'code', title: '技能编码', width: 120, render: (r) => <span className="tabular-nums">{r.skillCode}</span> },
      { key: 'name', title: '技能名称', render: (r) => <span className="font-medium">{r.skillName}</span> },
      { key: 'category', title: '分类', render: (r) => r.category || '—' },
      { key: 'maxLevel', title: '最高等级', width: 100, align: 'right', render: (r) => `L${r.maxLevel ?? 5}` },
      { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  const drawerData = profileDrawerQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="组织与员工档案"
        badge={<Badge tone="info">{employeesQuery.data?.total ?? 0} 人</Badge>}
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr'] })}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => setCreateOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              发起入职申请
            </Button>
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="roster">员工花名册</TabsTrigger>
          <TabsTrigger value="positions">职位目录</TabsTrigger>
          <TabsTrigger value="org">职族与职级</TabsTrigger>
          <TabsTrigger value="headcounts">编制管理</TabsTrigger>
          <TabsTrigger value="skills">技能库</TabsTrigger>
        </TabsList>

        <TabsContent value="roster" className="min-h-0 flex-1 overflow-hidden p-4">
          <div className="grid h-full min-h-0 grid-cols-1 gap-4 lg:grid-cols-12">
            <div className="flex min-h-0 flex-col rounded-[8px] border border-border bg-card lg:col-span-3">
              <div className="flex items-center justify-between border-b border-border px-3 py-2">
                <span className="flex items-center gap-1.5 text-xs font-semibold text-foreground">
                  <IconBuilding className="size-3.5 text-muted-foreground" stroke={1.75} />
                  组织部门树
                </span>
                {selectedDeptId != null ? (
                  <button
                    type="button"
                    onClick={() => {
                      setSelectedDeptId(undefined);
                      setPageNum(1);
                    }}
                    className="cursor-pointer text-xs text-primary hover:underline"
                  >
                    全部
                  </button>
                ) : null}
              </div>
              <div className="min-h-0 flex-1 overflow-y-auto p-1.5">
                {flatDepts.map(({ node, depth }) => (
                  <button
                    key={node.deptId}
                    type="button"
                    onClick={() => {
                      setSelectedDeptId(node.deptId);
                      setPageNum(1);
                    }}
                    style={{ paddingLeft: `${depth * 14 + 8}px` }}
                    className={`flex w-full cursor-pointer items-center gap-1.5 rounded-[6px] py-1.5 pr-2 text-left text-[13px] transition-colors ${
                      selectedDeptId === node.deptId
                        ? 'bg-primary/10 font-medium text-primary'
                        : 'text-foreground hover:bg-muted'
                    }`}
                  >
                    <IconChevronRight className="size-3 shrink-0 text-muted-foreground" stroke={1.75} />
                    <span className="truncate">{node.deptName}</span>
                  </button>
                ))}
              </div>
            </div>

            <div className="flex min-h-0 flex-col gap-3 lg:col-span-9">
              <div className="flex flex-wrap items-center gap-2">
                <div className="relative w-64">
                  <IconSearch className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground" stroke={1.75} />
                  <Input
                    value={keyword}
                    onChange={(e) => {
                      setKeyword(e.target.value);
                      setPageNum(1);
                    }}
                    placeholder="搜索姓名 / 工号 / 手机号"
                    className="pl-8"
                  />
                </div>
                <div className="w-36">
                  <Select value={statusFilter} onValueChange={(v) => { setStatusFilter(String(v ?? 'ALL')); setPageNum(1); }}>
                    <SelectTrigger>
                      <SelectValue placeholder="员工状态" />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="ALL">全部状态</SelectItem>
                      <SelectItem value="ACTIVE">在职</SelectItem>
                      <SelectItem value="PROBATION">试用期</SelectItem>
                      <SelectItem value="ON_LEAVE">休假中</SelectItem>
                      <SelectItem value="LEFT">已离职</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>

              <DataTablePro
                className="min-h-0 flex-1"
                columns={employeeColumns}
                data={employeesQuery.data?.items ?? []}
                rowKey={(r) => r.id}
                loading={employeesQuery.isLoading}
                pageNum={pageNum}
                pageSize={pageSize}
                total={employeesQuery.data?.total ?? 0}
                onPageChange={setPageNum}
                onPageSizeChange={(size) => { setPageSize(size); setPageNum(1); }}
                onRowClick={(row) => {
                  setDrawerTab('base');
                  setDrawerEmployeeId(row.id);
                }}
              />
            </div>
          </div>
        </TabsContent>

        <TabsContent value="positions" className="p-4">
          <DataTablePro
            columns={positionColumns}
            data={positionsQuery.data ?? []}
            rowKey={(r) => r.id}
            loading={positionsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="org" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">职位序列（职族）</h3>
            <DataTablePro<HrPositionFamilyVO>
              columns={[
                { key: 'code', title: '编码', width: 110, render: (r) => r.familyCode },
                { key: 'name', title: '名称', render: (r) => <span className="font-medium">{r.familyName}</span> },
                { key: 'desc', title: '说明', render: (r) => r.description || '—' },
              ]}
              data={familiesQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={familiesQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <h3 className="text-xs font-semibold text-muted-foreground">职级体系</h3>
            <DataTablePro<HrJobLevelVO>
              columns={[
                { key: 'code', title: '编码', width: 110, render: (r) => r.levelCode },
                { key: 'name', title: '名称', render: (r) => <span className="font-medium">{r.levelName}</span> },
                { key: 'rank', title: '排序', width: 80, align: 'right', render: (r) => r.rankOrder ?? '—' },
              ]}
              data={levelsQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={levelsQuery.isLoading}
            />
          </div>
        </TabsContent>

        <TabsContent value="headcounts" className="p-4">
          <DataTablePro
            columns={headcountColumns}
            data={headcountsQuery.data ?? []}
            rowKey={(r) => r.id}
            loading={headcountsQuery.isLoading}
          />
        </TabsContent>

        <TabsContent value="skills" className="p-4">
          <DataTablePro
            columns={skillColumns}
            data={skillsQuery.data?.items ?? []}
            rowKey={(r) => r.skillId}
            loading={skillsQuery.isLoading}
          />
        </TabsContent>
      </Tabs>

      <DetailDrawer
        open={drawerEmployeeId != null}
        onOpenChange={(open) => { if (!open) setDrawerEmployeeId(null); }}
        size="xl"
        title={drawerData?.employee?.name || '员工 360 档案'}
        description={
          drawerData?.employee
            ? `${drawerData.employee.employeeNo || ''} · ${drawerData.employee.deptName || '未分配部门'} · ${drawerData.employee.positionName || drawerData.employee.postName || ''}`
            : '正在加载档案...'
        }
        headerExtra={
          drawerData?.employee ? (
            <Badge tone={statusMeta(drawerData.employee.employeeStatus).tone} dot>
              {statusMeta(drawerData.employee.employeeStatus).label}
            </Badge>
          ) : null
        }
      >
        {profileDrawerQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载 360° 员工档案...</div>
        ) : drawerData ? (
          <Tabs value={drawerTab} onValueChange={(v) => setDrawerTab(String(v))}>
            <TabsList className="-mx-5 mb-4">
              <TabsTrigger value="base">基础与薪酬</TabsTrigger>
              <TabsTrigger value="contracts">合同 ({drawerData.contracts?.length ?? 0})</TabsTrigger>
              <TabsTrigger value="docs">证件与银行卡</TabsTrigger>
              <TabsTrigger value="contacts">联系人与家属</TabsTrigger>
              <TabsTrigger value="skills">技能 ({drawerData.skills?.length ?? 0})</TabsTrigger>
            </TabsList>

            <TabsContent value="base" className="space-y-4">
              <div className="grid grid-cols-2 gap-3 rounded-[8px] border border-border p-3 text-[13px]">
                <div><span className="text-muted-foreground">工号：</span>{drawerData.employee.employeeNo || '—'}</div>
                <div><span className="text-muted-foreground">手机号：</span>{drawerData.employee.phone || '—'}</div>
                <div><span className="text-muted-foreground">邮箱：</span>{drawerData.employee.email || '—'}</div>
                <div><span className="text-muted-foreground">入职日期：</span>{formatDateText(drawerData.employee.hireDate)}</div>
                <div><span className="text-muted-foreground">职族 / 职级：</span>{[drawerData.familyName, drawerData.levelName].filter(Boolean).join(' / ') || '—'}</div>
                <div><span className="text-muted-foreground">薪档 / 现薪：</span>{drawerData.compGradeName || '—'} · {formatMoney(drawerData.currentTotalSalary)}</div>
              </div>
            </TabsContent>

            <TabsContent value="contracts">
              <DataTablePro
                columns={[
                  { key: 'no', title: '合同编号', render: (r) => r.contractNo || `#${r.id}` },
                  { key: 'type', title: '类型', render: (r) => r.contractType || '—' },
                  { key: 'period', title: '期限', render: (r) => `${formatDateText(r.startDate)} ~ ${formatDateText(r.endDate)}` },
                  { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                ]}
                data={drawerData.contracts ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>

            <TabsContent value="docs" className="space-y-4">
              <div>
                <h4 className="mb-2 text-xs font-semibold text-muted-foreground">个人证件</h4>
                <DataTablePro
                  columns={[
                    { key: 'type', title: '证件类型', render: (r) => r.documentType || '—' },
                    { key: 'no', title: '证件号', render: (r) => r.documentNo || '—' },
                    { key: 'exp', title: '到期日', render: (r) => formatDateText(r.expiryDate) },
                  ]}
                  data={drawerData.documents ?? []}
                  rowKey={(r) => r.id}
                />
              </div>
              <div>
                <h4 className="mb-2 text-xs font-semibold text-muted-foreground">工资卡</h4>
                <DataTablePro
                  columns={[
                    { key: 'bank', title: '开户行', render: (r) => r.bankName },
                    { key: 'card', title: '卡号（脱敏）', render: (r) => r.cardNo || '—' },
                    { key: 'def', title: '默认', render: (r) => <Badge tone={r.isDefault === 1 ? 'success' : 'neutral'}>{r.isDefault === 1 ? '默认卡' : '普通'}</Badge> },
                  ]}
                  data={drawerData.bankCards ?? []}
                  rowKey={(r) => r.id}
                />
              </div>
            </TabsContent>

            <TabsContent value="contacts" className="space-y-4">
              <div>
                <h4 className="mb-2 text-xs font-semibold text-muted-foreground">紧急联系人</h4>
                <DataTablePro
                  columns={[
                    { key: 'name', title: '姓名', render: (r) => r.contactName },
                    { key: 'rel', title: '关系', render: (r) => r.relationship || '—' },
                    { key: 'phone', title: '电话', render: (r) => r.phone || '—' },
                  ]}
                  data={drawerData.emergencyContacts ?? []}
                  rowKey={(r) => r.id}
                />
              </div>
              <div>
                <h4 className="mb-2 text-xs font-semibold text-muted-foreground">家庭成员</h4>
                <DataTablePro
                  columns={[
                    { key: 'name', title: '姓名', render: (r) => r.memberName },
                    { key: 'rel', title: '关系', render: (r) => r.relationship },
                    { key: 'phone', title: '电话', render: (r) => r.phone || '—' },
                  ]}
                  data={drawerData.familyMembers ?? []}
                  rowKey={(r) => r.id}
                />
              </div>
            </TabsContent>

            <TabsContent value="skills">
              <DataTablePro
                columns={[
                  { key: 'name', title: '技能', render: (r) => r.skillName },
                  { key: 'level', title: '当前等级', render: (r) => `L${r.currentLevel ?? 0}` },
                  { key: 'status', title: '评估状态', render: (r) => <Badge tone={statusMeta(r.assessmentStatus).tone}>{statusMeta(r.assessmentStatus).label}</Badge> },
                ]}
                data={drawerData.skills ?? []}
                rowKey={(r, idx) => r.employeeSkillId ?? `${r.skillId}-${idx}`}
              />
            </TabsContent>
          </Tabs>
        ) : (
          <div className="py-12 text-center text-xs text-muted-foreground">
            <IconUsers className="mx-auto mb-2 size-6 opacity-40" stroke={1.5} />
            未查询到该员工档案
          </div>
        )}
      </DetailDrawer>

      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>发起员工入职申请</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">姓名 *</label>
              <Input value={newEmp.name} onChange={(e) => setNewEmp((p) => ({ ...p, name: e.target.value }))} placeholder="输入候选人/新员工姓名" />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">手机号</label>
                <Input value={newEmp.phone} onChange={(e) => setNewEmp((p) => ({ ...p, phone: e.target.value }))} placeholder="138xxxx0000" />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">邮箱</label>
                <Input value={newEmp.email} onChange={(e) => setNewEmp((p) => ({ ...p, email: e.target.value }))} placeholder="name@company.com" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">归属部门</label>
                <Select value={newEmp.deptId} onValueChange={(v) => setNewEmp((p) => ({ ...p, deptId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择部门" /></SelectTrigger>
                  <SelectContent>
                    {flatDepts.map(({ node }) => (
                      <SelectItem key={node.deptId} value={String(node.deptId)}>{node.deptName}</SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">预计入职日期</label>
                <Input type="date" value={newEmp.hireDate} onChange={(e) => setNewEmp((p) => ({ ...p, hireDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button size="sm" disabled={!newEmp.name.trim() || onboardingMutation.isPending} onClick={() => onboardingMutation.mutate()}>
              提交入职申请
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

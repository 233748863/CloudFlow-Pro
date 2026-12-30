import React, { useCallback, useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBuilding,
  IconChevronRight,
  IconEdit,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconTrash,
  IconUsers,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { SensitiveRevealText } from '@/components/ui/sensitive-reveal';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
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
import {
  formatContractTypeLabel,
  formatDateText,
  formatDocumentTypeLabel,
  formatMoney,
  formatRelationshipLabel,
  statusMeta,
} from './_components/hrFormat';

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

export default function HrPeopleOrgPage({ defaultTab = 'roster' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['roster', 'positions', 'org', 'headcounts', 'skills']);
  const [selectedDeptId, setSelectedDeptId] = useState<number | undefined>(undefined);
  const [keyword, setKeyword] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [pageNum, setPageNum] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [drawerEmployeeId, setDrawerEmployeeId] = useState<number | null>(null);
  const [drawerTab, setDrawerTab] = useState('base');

  // 弹窗状态
  const [createOpen, setCreateOpen] = useState(false);
  const [newEmp, setNewEmp] = useState({ name: '', phone: '', email: '', deptId: undefined as number | undefined, hireDate: '' });

  const [editEmpOpen, setEditEmpOpen] = useState(false);
  const [editEmpForm, setEditEmpForm] = useState({
    name: '',
    phone: '',
    email: '',
    deptId: undefined as number | undefined,
    employeeStatus: 'ACTIVE',
  });

  const [contractOpen, setContractOpen] = useState(false);
  const [contractForm, setContractForm] = useState({ contractNo: '', contractType: 'FIXED_TERM', startDate: '', endDate: '' });

  const [docOpen, setDocOpen] = useState(false);
  const [docForm, setDocForm] = useState({ documentType: 'ID_CARD', documentNo: '', expiryDate: '' });

  const [contactOpen, setContactOpen] = useState(false);
  const [contactForm, setContactForm] = useState({ contactName: '', relationship: '', phone: '' });

  const [positionOpen, setPositionOpen] = useState(false);
  const [positionForm, setPositionForm] = useState({ positionCode: '', positionName: '', familyId: '', levelId: '', jobDescription: '' });

  const [familyOpen, setFamilyOpen] = useState(false);
  const [familyForm, setFamilyForm] = useState({ familyCode: '', familyName: '', description: '' });

  const [levelOpen, setLevelOpen] = useState(false);
  const [levelForm, setLevelForm] = useState({ levelCode: '', levelName: '', levelSeries: 'P', levelRank: '1' });

  const [headcountOpen, setHeadcountOpen] = useState(false);
  const [headcountForm, setHeadcountForm] = useState({
    targetId: undefined as number | undefined,
    targetName: '',
    approvedCount: '10',
    effectiveDate: new Date().toISOString().slice(0, 10),
  });

  const [skillOpen, setSkillOpen] = useState(false);
  const [skillForm, setSkillForm] = useState({ skillCode: '', skillName: '', skillCategory: '', description: '' });

  useBusinessSearchFocus(
    useCallback(async (identifier: number) => {
      setActiveTab('roster');
      setDrawerEmployeeId(identifier);
    }, [setActiveTab]),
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
    enabled: activeTab === 'org' || positionOpen,
  });

  const levelsQuery = useQuery({
    queryKey: ['hr', 'levels'],
    queryFn: () => hrPeopleOrgApi.listLevels(),
    enabled: activeTab === 'org' || positionOpen,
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

  const skillGapsQuery = useQuery({
    queryKey: ['hr', 'skill-gaps'],
    queryFn: () => hrPeopleOrgApi.listSkillGaps({ pageNum: 1, pageSize: 30 }),
    enabled: activeTab === 'skills',
  });

  const invalidateHr = () => void queryClient.invalidateQueries({ queryKey: ['hr'] });

  const onboardingMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createEmployeeOnboardingRequest({
        name: newEmp.name.trim(),
        phone: newEmp.phone.trim() || undefined,
        email: newEmp.email.trim() || undefined,
        deptId: newEmp.deptId ?? selectedDeptId,
        hireDate: newEmp.hireDate || undefined,
      }),
    onSuccess: () => {
      toast.success('已发起入职申请，请前往审批中心或入离职工作台跟进');
      setCreateOpen(false);
      setNewEmp({ name: '', phone: '', email: '', deptId: undefined, hireDate: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '发起入职申请失败')),
  });

  const updateEmpMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.updateEmployee(drawerEmployeeId!, {
        name: editEmpForm.name.trim(),
        phone: editEmpForm.phone.trim() || undefined,
        email: editEmpForm.email.trim() || undefined,
        deptId: editEmpForm.deptId,
        employeeStatus: editEmpForm.employeeStatus,
      }),
    onSuccess: () => {
      toast.success('员工档案已更新并同步登录账号');
      setEditEmpOpen(false);
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新员工档案失败')),
  });

  const deleteEmpMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deleteEmployee(id),
    onSuccess: () => {
      toast.success('员工档案已删除');
      setDrawerEmployeeId(null);
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除员工档案失败')),
  });

  const createContractMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createContract({
        employeeId: drawerEmployeeId!,
        contractNo: contractForm.contractNo.trim() || undefined,
        contractType: contractForm.contractType,
        startDate: contractForm.startDate || undefined,
        endDate: contractForm.endDate || undefined,
        status: 'ACTIVE',
      }),
    onSuccess: () => {
      toast.success('劳动合同已登记');
      setContractOpen(false);
      setContractForm({ contractNo: '', contractType: 'FIXED_TERM', startDate: '', endDate: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记合同失败')),
  });

  const deleteContractMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deleteContract(id),
    onSuccess: () => { toast.success('合同记录已删除'); invalidateHr(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除合同失败')),
  });

  const createDocMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createDocument({
        employeeId: drawerEmployeeId!,
        documentType: docForm.documentType,
        documentNo: docForm.documentNo.trim(),
        expiryDate: docForm.expiryDate || undefined,
      }),
    onSuccess: () => {
      toast.success('证件记录已添加');
      setDocOpen(false);
      setDocForm({ documentType: 'ID_CARD', documentNo: '', expiryDate: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '添加证件失败')),
  });

  const deleteDocMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deleteDocument(id),
    onSuccess: () => { toast.success('证件记录已删除'); invalidateHr(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除证件失败')),
  });

  const createContactMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createEmergencyContact({
        employeeId: drawerEmployeeId!,
        contactName: contactForm.contactName.trim(),
        relationship: contactForm.relationship.trim() || undefined,
        phone: contactForm.phone.trim(),
        priority: 1,
      }),
    onSuccess: () => {
      toast.success('紧急联系人已添加');
      setContactOpen(false);
      setContactForm({ contactName: '', relationship: '', phone: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '添加联系人失败')),
  });

  const deleteContactMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deleteEmergencyContact(id),
    onSuccess: () => { toast.success('联系人已删除'); invalidateHr(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除联系人失败')),
  });

  const createPositionMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createPosition({
        positionCode: positionForm.positionCode.trim(),
        positionName: positionForm.positionName.trim(),
        familyId: positionForm.familyId ? Number(positionForm.familyId) : undefined,
        levelId: positionForm.levelId ? Number(positionForm.levelId) : undefined,
        jobDescription: positionForm.jobDescription.trim() || undefined,
        status: 1,
      }),
    onSuccess: () => {
      toast.success('职位已创建');
      setPositionOpen(false);
      setPositionForm({ positionCode: '', positionName: '', familyId: '', levelId: '', jobDescription: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建职位失败')),
  });

  const deletePositionMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deletePosition(id),
    onSuccess: () => { toast.success('职位已删除'); invalidateHr(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除职位失败')),
  });

  const createFamilyMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createFamily({
        familyCode: familyForm.familyCode.trim(),
        familyName: familyForm.familyName.trim(),
        description: familyForm.description.trim() || undefined,
        status: 1,
      }),
    onSuccess: () => {
      toast.success('职族已创建');
      setFamilyOpen(false);
      setFamilyForm({ familyCode: '', familyName: '', description: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建职族失败')),
  });

  const deleteFamilyMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deleteFamily(id),
    onSuccess: () => { toast.success('职族已删除'); invalidateHr(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除职族失败')),
  });

  const createLevelMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createLevel({
        levelCode: levelForm.levelCode.trim(),
        levelName: levelForm.levelName.trim(),
        levelSeries: levelForm.levelSeries.trim() || 'P',
        levelRank: Number(levelForm.levelRank) || 1,
        status: 1,
      }),
    onSuccess: () => {
      toast.success('职级已创建');
      setLevelOpen(false);
      setLevelForm({ levelCode: '', levelName: '', levelSeries: 'P', levelRank: '1' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建职级失败')),
  });

  const deleteLevelMutation = useMutation({
    mutationFn: (id: number) => hrPeopleOrgApi.deleteLevel(id),
    onSuccess: () => { toast.success('职级已删除'); invalidateHr(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除职级失败')),
  });

  const createHeadcountMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createHeadcount({
        targetType: 'DEPT',
        targetId: headcountForm.targetId,
        targetName: headcountForm.targetName || undefined,
        approvedCount: Number(headcountForm.approvedCount) || 1,
        effectiveDate: headcountForm.effectiveDate || undefined,
      }),
    onSuccess: () => {
      toast.success('编制预算已创建');
      setHeadcountOpen(false);
      setHeadcountForm({ targetId: undefined, targetName: '', approvedCount: '10', effectiveDate: new Date().toISOString().slice(0, 10) });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建编制失败')),
  });

  const createSkillMutation = useMutation({
    mutationFn: () =>
      hrPeopleOrgApi.createSkill({
        skillCode: skillForm.skillCode.trim(),
        skillName: skillForm.skillName.trim(),
        skillCategory: skillForm.skillCategory.trim() || 'GENERAL',
        description: skillForm.description.trim() || undefined,
        levelDefinition: { '1': '了解', '2': '熟悉', '3': '熟练', '4': '精通', '5': '专家' },
        status: 'ACTIVE',
      }),
    onSuccess: () => {
      toast.success('技能定义已创建');
      setSkillOpen(false);
      setSkillForm({ skillCode: '', skillName: '', skillCategory: '', description: '' });
      invalidateHr();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建技能失败')),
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
          <div className="space-y-0.5 text-xs text-muted-foreground tabular-nums">
            <div>
              {row.phone ? (
                <SensitiveRevealText
                  masked={row.phone}
                  canReveal={Boolean(row.canViewPlaintext)}
                  onReveal={async () => {
                    const data = await hrPeopleOrgApi.getEmployeeSensitive(row.id);
                    return data.phone;
                  }}
                />
              ) : (
                '—'
              )}
            </div>
            {row.email ? (
              <div>
                <SensitiveRevealText
                  masked={row.email}
                  canReveal={Boolean(row.canViewPlaintext)}
                  onReveal={async () => {
                    const data = await hrPeopleOrgApi.getEmployeeSensitive(row.id);
                    return data.email;
                  }}
                />
              </div>
            ) : null}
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
      {
        key: 'ops',
        title: '操作',
        width: 75,
        align: 'right',
        render: (r) => (
          <Button variant="ghost" size="sm" onClick={() => deletePositionMutation.mutate(r.id)}>
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        ),
      },
    ],
    [deletePositionMutation],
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
  const drawerCanReveal = Boolean(drawerData?.canViewPlaintext ?? drawerData?.employee?.canViewPlaintext);

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="组织与员工档案"
        badge={<Badge tone="info">{employeesQuery.data?.total ?? 0} 人</Badge>}
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidateHr}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'roster' ? (
              <Button size="sm" onClick={() => setCreateOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                发起入职申请
              </Button>
            ) : null}
            {activeTab === 'positions' ? (
              <Button size="sm" onClick={() => setPositionOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增职位
              </Button>
            ) : null}
            {activeTab === 'headcounts' ? (
              <Button size="sm" onClick={() => setHeadcountOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增编制
              </Button>
            ) : null}
            {activeTab === 'skills' ? (
              <Button size="sm" onClick={() => setSkillOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增技能
              </Button>
            ) : null}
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
                    <SelectTrigger><SelectValue placeholder="员工状态" /></SelectTrigger>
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
          <DataTablePro columns={positionColumns} data={positionsQuery.data ?? []} rowKey={(r) => r.id} loading={positionsQuery.isLoading} />
        </TabsContent>

        <TabsContent value="org" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-2">
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">职位序列（职族）</h3>
              <Button size="sm" variant="outline" onClick={() => setFamilyOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增职族
              </Button>
            </div>
            <DataTablePro<HrPositionFamilyVO>
              columns={[
                { key: 'code', title: '编码', width: 110, render: (r) => r.familyCode },
                { key: 'name', title: '名称', render: (r) => <span className="font-medium">{r.familyName}</span> },
                { key: 'desc', title: '说明', render: (r) => r.description || '—' },
                {
                  key: 'ops',
                  title: '操作',
                  width: 70,
                  align: 'right',
                  render: (r) => (
                    <Button variant="ghost" size="sm" onClick={() => deleteFamilyMutation.mutate(r.id)}>
                      <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                    </Button>
                  ),
                },
              ]}
              data={familiesQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={familiesQuery.isLoading}
            />
          </div>
          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h3 className="text-xs font-semibold text-muted-foreground">职级体系</h3>
              <Button size="sm" variant="outline" onClick={() => setLevelOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增职级
              </Button>
            </div>
            <DataTablePro<HrJobLevelVO>
              columns={[
                { key: 'code', title: '编码', width: 110, render: (r) => r.levelCode },
                { key: 'name', title: '名称', render: (r) => <span className="font-medium">{r.levelName}</span> },
                { key: 'rank', title: '排序', width: 80, align: 'right', render: (r) => r.rankOrder ?? '—' },
                {
                  key: 'ops',
                  title: '操作',
                  width: 70,
                  align: 'right',
                  render: (r) => (
                    <Button variant="ghost" size="sm" onClick={() => deleteLevelMutation.mutate(r.id)}>
                      <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                    </Button>
                  ),
                },
              ]}
              data={levelsQuery.data ?? []}
              rowKey={(r) => r.id}
              loading={levelsQuery.isLoading}
            />
          </div>
        </TabsContent>

        <TabsContent value="headcounts" className="p-4">
          <DataTablePro columns={headcountColumns} data={headcountsQuery.data ?? []} rowKey={(r) => r.id} loading={headcountsQuery.isLoading} />
        </TabsContent>

        <TabsContent value="skills" className="grid grid-cols-1 gap-4 p-4 lg:grid-cols-12">
          <div className="space-y-2 lg:col-span-7">
            <h3 className="text-xs font-semibold text-muted-foreground">技能字典</h3>
            <DataTablePro columns={skillColumns} data={skillsQuery.data?.items ?? []} rowKey={(r) => r.skillId} loading={skillsQuery.isLoading} />
          </div>
          <div className="space-y-2 lg:col-span-5">
            <h3 className="text-xs font-semibold text-muted-foreground">岗位技能缺口概览</h3>
            <DataTablePro<Record<string, unknown>>
              columns={[
                { key: 'emp', title: '员工', render: (r) => String(r.employeeName ?? r.employeeId ?? '—') },
                { key: 'skill', title: '技能', render: (r) => String(r.skillName ?? r.skillCode ?? '—') },
                { key: 'gap', title: '当前 / 目标', width: 100, align: 'right', render: (r) => `L${String(r.currentLevel ?? 0)} / L${String(r.requiredLevel ?? 0)}` },
              ]}
              data={skillGapsQuery.data?.items ?? []}
              rowKey={(r, i) => String(r.id ?? `${r.employeeId}-${r.skillId}-${i}`)}
              loading={skillGapsQuery.isLoading}
            />
          </div>
        </TabsContent>
      </Tabs>

      {/* 员工 360 档案抽屉 */}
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
            <div className="flex items-center gap-2">
              <Badge tone={statusMeta(drawerData.employee.employeeStatus).tone} dot>
                {statusMeta(drawerData.employee.employeeStatus).label}
              </Badge>
              <Button
                variant="outline"
                size="sm"
                onClick={() => {
                  const emp = drawerData.employee;
                  setEditEmpForm({
                    name: emp.name || '',
                    phone: emp.phone || '',
                    email: emp.email || '',
                    deptId: emp.deptId,
                    employeeStatus: emp.employeeStatus || 'ACTIVE',
                  });
                  setEditEmpOpen(true);
                }}
              >
                <IconEdit className="size-3.5" stroke={1.75} />
                编辑档案
              </Button>
              <Button
                variant="ghost"
                size="sm"
                onClick={() => {
                  if (window.confirm(`确认删除员工「${drawerData.employee.name}」的档案？`)) {
                    deleteEmpMutation.mutate(drawerData.employee.id);
                  }
                }}
              >
                <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
              </Button>
            </div>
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
                <div><span className="text-muted-foreground">工号：</span><span className="tabular-nums">{drawerData.employee.employeeNo || '—'}</span></div>
                <div className="flex items-center gap-1">
                  <span className="shrink-0 text-muted-foreground">手机号：</span>
                  {drawerData.employee.phone ? (
                    <SensitiveRevealText
                      masked={drawerData.employee.phone}
                      canReveal={drawerCanReveal}
                      onReveal={async () => {
                        const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                        return data.phone;
                      }}
                    />
                  ) : (
                    <span>—</span>
                  )}
                </div>
                <div className="flex items-center gap-1">
                  <span className="shrink-0 text-muted-foreground">邮箱：</span>
                  {drawerData.employee.email ? (
                    <SensitiveRevealText
                      masked={drawerData.employee.email}
                      canReveal={drawerCanReveal}
                      onReveal={async () => {
                        const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                        return data.email;
                      }}
                    />
                  ) : (
                    <span>—</span>
                  )}
                </div>
                <div><span className="text-muted-foreground">入职日期：</span><span className="tabular-nums">{formatDateText(drawerData.employee.hireDate)}</span></div>
                <div><span className="text-muted-foreground">职族 / 职级：</span>{[drawerData.familyName, drawerData.levelName].filter(Boolean).join(' / ') || '—'}</div>
                <div><span className="text-muted-foreground">薪档 / 现薪：</span>{drawerData.compGradeName || '—'} · <span className="tabular-nums">{formatMoney(drawerData.currentTotalSalary)}</span></div>
              </div>
            </TabsContent>

            <TabsContent value="contracts" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setContractOpen(true)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新增合同
                </Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'no', title: '合同编号', render: (r) => <span className="tabular-nums">{r.contractNo || `#${r.id}`}</span> },
                  { key: 'type', title: '类型', render: (r) => formatContractTypeLabel(r.contractType) },
                  { key: 'period', title: '期限', render: (r) => <span className="tabular-nums">{formatDateText(r.startDate)} ~ {formatDateText(r.endDate)}</span> },
                  { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                  {
                    key: 'ops',
                    title: '操作',
                    width: 70,
                    align: 'right',
                    render: (r) => (
                      <Button variant="ghost" size="sm" onClick={() => deleteContractMutation.mutate(r.id)}>
                        <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                      </Button>
                    ),
                  },
                ]}
                data={drawerData.contracts ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>

            <TabsContent value="docs" className="space-y-4">
              <div>
                <div className="mb-2 flex items-center justify-between">
                  <h4 className="text-xs font-semibold text-muted-foreground">个人证件</h4>
                  <Button size="sm" variant="outline" onClick={() => setDocOpen(true)}>
                    <IconPlus className="size-3.5" stroke={1.75} />
                    新增证件
                  </Button>
                </div>
                <DataTablePro
                  columns={[
                    { key: 'type', title: '证件类型', render: (r) => formatDocumentTypeLabel(r.documentType) },
                    {
                      key: 'no',
                      title: '证件号',
                      render: (r) =>
                        r.documentNo ? (
                          <SensitiveRevealText
                            masked={r.documentNo}
                            canReveal={drawerCanReveal}
                            onReveal={async () => {
                              const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                              return data.documents?.find((d) => d.id === r.id)?.documentNo;
                            }}
                          />
                        ) : (
                          '—'
                        ),
                    },
                    { key: 'exp', title: '到期日', render: (r) => <span className="tabular-nums">{formatDateText(r.expiryDate)}</span> },
                    {
                      key: 'ops',
                      title: '操作',
                      width: 70,
                      align: 'right',
                      render: (r) => (
                        <Button variant="ghost" size="sm" onClick={() => deleteDocMutation.mutate(r.id)}>
                          <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                        </Button>
                      ),
                    },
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
                    { key: 'branch', title: '支行', render: (r) => r.bankBranch || r.branchName || '—' },
                    {
                      key: 'card',
                      title: '卡号',
                      render: (r) => {
                        const maskedCard = r.accountNo || r.cardNo;
                        return maskedCard ? (
                          <SensitiveRevealText
                            masked={maskedCard}
                            canReveal={drawerCanReveal}
                            onReveal={async () => {
                              const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                              return data.bankCards?.find((b) => b.id === r.id)?.accountNo;
                            }}
                          />
                        ) : (
                          '—'
                        );
                      },
                    },
                    {
                      key: 'def',
                      title: '默认',
                      render: (r) => {
                        const isPrimary = Boolean(r.isPrimary) || r.isDefault === 1;
                        return <Badge tone={isPrimary ? 'success' : 'neutral'}>{isPrimary ? '默认卡' : '普通'}</Badge>;
                      },
                    },
                  ]}
                  data={drawerData.bankCards ?? []}
                  rowKey={(r) => r.id}
                />
              </div>
            </TabsContent>

            <TabsContent value="contacts" className="space-y-4">
              <div>
                <div className="mb-2 flex items-center justify-between">
                  <h4 className="text-xs font-semibold text-muted-foreground">紧急联系人</h4>
                  <Button size="sm" variant="outline" onClick={() => setContactOpen(true)}>
                    <IconPlus className="size-3.5" stroke={1.75} />
                    新增联系人
                  </Button>
                </div>
                <DataTablePro
                  columns={[
                    { key: 'name', title: '姓名', render: (r) => r.contactName },
                    { key: 'rel', title: '关系', render: (r) => formatRelationshipLabel(r.relationship) },
                    {
                      key: 'phone',
                      title: '电话',
                      render: (r) =>
                        r.phone ? (
                          <SensitiveRevealText
                            masked={r.phone}
                            canReveal={drawerCanReveal}
                            onReveal={async () => {
                              const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                              return data.emergencyContacts?.find((c) => c.id === r.id)?.phone;
                            }}
                          />
                        ) : (
                          '—'
                        ),
                    },
                    {
                      key: 'ops',
                      title: '操作',
                      width: 70,
                      align: 'right',
                      render: (r) => (
                        <Button variant="ghost" size="sm" onClick={() => deleteContactMutation.mutate(r.id)}>
                          <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
                        </Button>
                      ),
                    },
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
                    { key: 'rel', title: '关系', render: (r) => formatRelationshipLabel(r.relationship) },
                    {
                      key: 'phone',
                      title: '电话',
                      render: (r) =>
                        r.phone ? (
                          <SensitiveRevealText
                            masked={r.phone}
                            canReveal={drawerCanReveal}
                            onReveal={async () => {
                              const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                              return data.familyMembers?.find((m) => m.id === r.id)?.phone;
                            }}
                          />
                        ) : (
                          '—'
                        ),
                    },
                    {
                      key: 'idCard',
                      title: '证件号',
                      render: (r) =>
                        r.idCardNo ? (
                          <SensitiveRevealText
                            masked={r.idCardNo}
                            canReveal={drawerCanReveal}
                            onReveal={async () => {
                              const data = await hrPeopleOrgApi.getEmployeeSensitive(drawerData.employee.id);
                              return data.familyMembers?.find((m) => m.id === r.id)?.idCardNo;
                            }}
                          />
                        ) : (
                          '—'
                        ),
                    },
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

      {/* 发起入职 */}
      <Dialog open={createOpen} onOpenChange={setCreateOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起员工入职申请</DialogTitle></DialogHeader>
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
                <UnifiedOrgPicker
                  mode="dept"
                  value={newEmp.deptId}
                  onChange={(val) => setNewEmp((p) => ({ ...p, deptId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">预计入职日期</label>
                <Input type="date" value={newEmp.hireDate} onChange={(e) => setNewEmp((p) => ({ ...p, hireDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCreateOpen(false)}>取消</Button>
            <Button size="sm" disabled={!newEmp.name.trim() || onboardingMutation.isPending} onClick={() => onboardingMutation.mutate()}>提交入职申请</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 编辑员工档案 */}
      <Dialog open={editEmpOpen} onOpenChange={setEditEmpOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>编辑员工基础档案</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">姓名 *</label>
                <Input value={editEmpForm.name} onChange={(e) => setEditEmpForm((p) => ({ ...p, name: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">在职状态</label>
                <Select value={editEmpForm.employeeStatus} onValueChange={(v) => setEditEmpForm((p) => ({ ...p, employeeStatus: String(v ?? 'ACTIVE') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="ACTIVE">在职</SelectItem>
                    <SelectItem value="PROBATION">试用期</SelectItem>
                    <SelectItem value="ON_LEAVE">休假中</SelectItem>
                    <SelectItem value="LEFT">已离职</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">手机号</label>
                <Input value={editEmpForm.phone} onChange={(e) => setEditEmpForm((p) => ({ ...p, phone: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">邮箱</label>
                <Input value={editEmpForm.email} onChange={(e) => setEditEmpForm((p) => ({ ...p, email: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">归属部门（保存时同步登录账号部门）</label>
              <UnifiedOrgPicker
                mode="dept"
                value={editEmpForm.deptId}
                onChange={(val) => setEditEmpForm((p) => ({ ...p, deptId: typeof val === 'number' ? val : undefined }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setEditEmpOpen(false)}>取消</Button>
            <Button size="sm" disabled={!editEmpForm.name.trim() || updateEmpMutation.isPending} onClick={() => updateEmpMutation.mutate()}>保存更新</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增合同 */}
      <Dialog open={contractOpen} onOpenChange={setContractOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>登记劳动合同</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">合同编号</label>
                <Input value={contractForm.contractNo} onChange={(e) => setContractForm((p) => ({ ...p, contractNo: e.target.value }))} placeholder="自动生成或手填" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">合同类型</label>
                <Select value={contractForm.contractType} onValueChange={(v) => setContractForm((p) => ({ ...p, contractType: String(v ?? 'FIXED_TERM') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="FIXED_TERM">固定期限</SelectItem>
                    <SelectItem value="OPEN_ENDED">无固定期限</SelectItem>
                    <SelectItem value="INTERNSHIP">实习协议</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开始日期</label>
                <Input type="date" value={contractForm.startDate} onChange={(e) => setContractForm((p) => ({ ...p, startDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">结束日期</label>
                <Input type="date" value={contractForm.endDate} onChange={(e) => setContractForm((p) => ({ ...p, endDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setContractOpen(false)}>取消</Button>
            <Button size="sm" disabled={createContractMutation.isPending} onClick={() => createContractMutation.mutate()}>保存合同</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增证件 */}
      <Dialog open={docOpen} onOpenChange={setDocOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>添加个人证件</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">证件类型</label>
              <Select value={docForm.documentType} onValueChange={(v) => setDocForm((p) => ({ ...p, documentType: String(v ?? 'ID_CARD') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="ID_CARD">身份证</SelectItem>
                  <SelectItem value="PASSPORT">护照</SelectItem>
                  <SelectItem value="DEGREE">学历/学位证</SelectItem>
                  <SelectItem value="CERT">职业资格证</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">证件号 *</label>
                <Input value={docForm.documentNo} onChange={(e) => setDocForm((p) => ({ ...p, documentNo: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">有效期至</label>
                <Input type="date" value={docForm.expiryDate} onChange={(e) => setDocForm((p) => ({ ...p, expiryDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setDocOpen(false)}>取消</Button>
            <Button size="sm" disabled={!docForm.documentNo.trim() || createDocMutation.isPending} onClick={() => createDocMutation.mutate()}>保存证件</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增紧急联系人 */}
      <Dialog open={contactOpen} onOpenChange={setContactOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增紧急联系人</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">姓名 *</label>
                <Input value={contactForm.contactName} onChange={(e) => setContactForm((p) => ({ ...p, contactName: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">关系</label>
                <Input value={contactForm.relationship} onChange={(e) => setContactForm((p) => ({ ...p, relationship: e.target.value }))} placeholder="配偶 / 父母" />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">联系电话 *</label>
              <Input value={contactForm.phone} onChange={(e) => setContactForm((p) => ({ ...p, phone: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setContactOpen(false)}>取消</Button>
            <Button size="sm" disabled={!contactForm.contactName.trim() || !contactForm.phone.trim() || createContactMutation.isPending} onClick={() => createContactMutation.mutate()}>保存联系人</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增职位 */}
      <Dialog open={positionOpen} onOpenChange={setPositionOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增标准职位</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">职位编码 *</label>
                <Input value={positionForm.positionCode} onChange={(e) => setPositionForm((p) => ({ ...p, positionCode: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">职位名称 *</label>
                <Input value={positionForm.positionName} onChange={(e) => setPositionForm((p) => ({ ...p, positionName: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">所属职族</label>
                <Select value={positionForm.familyId} onValueChange={(v) => setPositionForm((p) => ({ ...p, familyId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择职族" /></SelectTrigger>
                  <SelectContent>
                    {(familiesQuery.data ?? []).map((f) => <SelectItem key={f.id} value={String(f.id)}>{f.familyName}</SelectItem>)}
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">对应职级</label>
                <Select value={positionForm.levelId} onValueChange={(v) => setPositionForm((p) => ({ ...p, levelId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择职级" /></SelectTrigger>
                  <SelectContent>
                    {(levelsQuery.data ?? []).map((l) => <SelectItem key={l.id} value={String(l.id)}>{l.levelName}</SelectItem>)}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">岗位职责说明</label>
              <Textarea value={positionForm.jobDescription} onChange={(e) => setPositionForm((p) => ({ ...p, jobDescription: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setPositionOpen(false)}>取消</Button>
            <Button size="sm" disabled={!positionForm.positionCode.trim() || !positionForm.positionName.trim() || createPositionMutation.isPending} onClick={() => createPositionMutation.mutate()}>保存职位</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增职族 */}
      <Dialog open={familyOpen} onOpenChange={setFamilyOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增职位序列（职族）</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">编码 *</label>
                <Input value={familyForm.familyCode} onChange={(e) => setFamilyForm((p) => ({ ...p, familyCode: e.target.value }))} placeholder="TECH" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">名称 *</label>
                <Input value={familyForm.familyName} onChange={(e) => setFamilyForm((p) => ({ ...p, familyName: e.target.value }))} placeholder="研发技术序列" />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">说明</label>
              <Textarea value={familyForm.description} onChange={(e) => setFamilyForm((p) => ({ ...p, description: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setFamilyOpen(false)}>取消</Button>
            <Button size="sm" disabled={!familyForm.familyCode.trim() || !familyForm.familyName.trim() || createFamilyMutation.isPending} onClick={() => createFamilyMutation.mutate()}>保存职族</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增职级 */}
      <Dialog open={levelOpen} onOpenChange={setLevelOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增职级</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">职级编码 *</label>
                <Input value={levelForm.levelCode} onChange={(e) => setLevelForm((p) => ({ ...p, levelCode: e.target.value }))} placeholder="P6" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">职级名称 *</label>
                <Input value={levelForm.levelName} onChange={(e) => setLevelForm((p) => ({ ...p, levelName: e.target.value }))} placeholder="资深工程师" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">序列</label>
                <Input value={levelForm.levelSeries} onChange={(e) => setLevelForm((p) => ({ ...p, levelSeries: e.target.value }))} placeholder="P / M" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">排序权重</label>
                <Input type="number" min={1} value={levelForm.levelRank} onChange={(e) => setLevelForm((p) => ({ ...p, levelRank: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setLevelOpen(false)}>取消</Button>
            <Button size="sm" disabled={!levelForm.levelCode.trim() || !levelForm.levelName.trim() || createLevelMutation.isPending} onClick={() => createLevelMutation.mutate()}>保存职级</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增编制 */}
      <Dialog open={headcountOpen} onOpenChange={setHeadcountOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增部门编制预算</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">归属部门 *</label>
              <UnifiedOrgPicker
                mode="dept"
                value={headcountForm.targetId}
                onChange={(val, items) => setHeadcountForm((p) => ({ ...p, targetId: typeof val === 'number' ? val : undefined, targetName: items[0]?.name ?? '' }))}
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">核定编制人数 *</label>
                <Input type="number" min={1} value={headcountForm.approvedCount} onChange={(e) => setHeadcountForm((p) => ({ ...p, approvedCount: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">生效日期</label>
                <Input type="date" value={headcountForm.effectiveDate} onChange={(e) => setHeadcountForm((p) => ({ ...p, effectiveDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setHeadcountOpen(false)}>取消</Button>
            <Button size="sm" disabled={!headcountForm.targetId || createHeadcountMutation.isPending} onClick={() => createHeadcountMutation.mutate()}>保存编制</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增技能 */}
      <Dialog open={skillOpen} onOpenChange={setSkillOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增技能定义</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">技能编码 *</label>
                <Input value={skillForm.skillCode} onChange={(e) => setSkillForm((p) => ({ ...p, skillCode: e.target.value }))} placeholder="JAVA-SPRING" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">技能名称 *</label>
                <Input value={skillForm.skillName} onChange={(e) => setSkillForm((p) => ({ ...p, skillName: e.target.value }))} placeholder="Java 微服务架构" />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">分类</label>
              <Input value={skillForm.skillCategory} onChange={(e) => setSkillForm((p) => ({ ...p, skillCategory: e.target.value }))} placeholder="后端技术 / 管理能力" />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">描述</label>
              <Textarea value={skillForm.description} onChange={(e) => setSkillForm((p) => ({ ...p, description: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSkillOpen(false)}>取消</Button>
            <Button size="sm" disabled={!skillForm.skillCode.trim() || !skillForm.skillName.trim() || createSkillMutation.isPending} onClick={() => createSkillMutation.mutate()}>保存技能</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

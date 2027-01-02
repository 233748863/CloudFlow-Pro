import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCheck,
  IconEdit,
  IconEye,
  IconFileText,
  IconPlus,
  IconRefresh,
  IconScale,
  IconSearch,
  IconSend,
  IconSignature,
  IconTemplate,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { SignaturePadModal } from '@/components/patterns/workflow/SignaturePadModal';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  formatMoney,
  getStatusMeta,
  type StatusMeta,
} from '@/services/oa/common';
import {
  oaContractApi,
  type ContractFulfilmentTermVO,
  type ContractTemplateVO,
  type ContractThresholdVO,
  type ContractVO,
} from '@/services/oa/contract';
import { listDefinitions } from '@/services/workflow';
import { ApprovalStatusBadge } from '@/components/patterns/workflow';

const CONTRACT_STATUS_FALLBACK: Record<string, StatusMeta> = {
  SIGNED: { label: '已签署', tone: 'success' },
  SEALING: { label: '用印中', tone: 'info' },
  SEALED: { label: '已用印', tone: 'success' },
  EXECUTING: { label: '履约中', tone: 'info' },
  PENDING: { label: '待执行', tone: 'warning' },
  EXPIRED: { label: '已过期', tone: 'danger' },
  TERMINATED: { label: '已终止', tone: 'danger' },
  WAIVED: { label: '已豁免', tone: 'neutral' },
  INACTIVE: { label: '已停用', tone: 'neutral' },
};

const CONTRACT_TYPE_OPTIONS = [
  { value: 'SALES', label: '销售合同' },
  { value: 'PURCHASE', label: '采购合同' },
  { value: 'SERVICE', label: '服务合同' },
  { value: 'RENT', label: '租赁合同' },
  { value: 'NDA', label: '保密协议' },
  { value: 'OTHER', label: '其他合同' },
] as const;

const CONTRACT_STATUS_OPTIONS = [
  { value: 'ALL', label: '全部状态' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING', label: '待执行' },
  { value: 'APPROVING', label: '审批中' },
  { value: 'APPROVED', label: '已通过' },
  { value: 'SEALING', label: '用印中' },
  { value: 'SEALED', label: '已用印' },
  { value: 'SIGNED', label: '已签署' },
  { value: 'ACTIVE', label: '生效中' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'EXPIRED', label: '已过期' },
  { value: 'TERMINATED', label: '已终止' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELLED', label: '已取消' },
] as const;

const RISK_LEVEL_OPTIONS = [
  { value: 'LOW', label: '低风险' },
  { value: 'MEDIUM', label: '中风险' },
  { value: 'HIGH', label: '高风险' },
  { value: 'CRITICAL', label: '严重风险' },
] as const;

const TERM_KIND_OPTIONS = [
  { value: 'MILESTONE', label: '里程碑' },
  { value: 'PAYMENT', label: '收付款' },
  { value: 'BOTH', label: '里程碑+收付款' },
] as const;

const ENABLE_STATUS_OPTIONS = [
  { value: 'ACTIVE', label: '启用' },
  { value: 'INACTIVE', label: '停用' },
] as const;

const APPROVAL_LEVEL_OPTIONS = [
  { value: 'T1', label: 'T1 一级阈值' },
  { value: 'T2', label: 'T2 二级阈值' },
  { value: 'T3', label: 'T3 三级阈值' },
  { value: 'L1', label: 'L1 部门负责人' },
  { value: 'L2', label: 'L2 法务+财务复核' },
  { value: 'L3', label: 'L3 分管副总裁' },
  { value: 'L4', label: 'L4 总经理/CEO' },
] as const;

const APPROVER_ROLE_LABELS: Record<string, string> = {
  DEPT_MGR: '部门负责人',
  VP: '分管副总裁',
  CEO: '总经理 / CEO',
  LEGAL: '法务复核',
  FINANCE: '财务复核',
};

function toBadgeTone(tone?: string): BadgeTone {
  if (tone === 'brand') return 'purple';
  if (
    tone === 'neutral'
    || tone === 'info'
    || tone === 'success'
    || tone === 'warning'
    || tone === 'danger'
    || tone === 'purple'
  ) {
    return tone;
  }
  return 'neutral';
}

function getOptionLabel(
  options: ReadonlyArray<{ value: string; label: string }>,
  value?: string | null,
  fallback = '-',
): string {
  if (!value) return fallback;
  return options.find((item) => item.value === value)?.label ?? value;
}

function riskBadgeTone(level?: string): BadgeTone {
  const upper = (level || '').toUpperCase();
  if (upper === 'CRITICAL' || upper === 'HIGH') return 'danger';
  if (upper === 'MEDIUM') return 'warning';
  if (upper === 'LOW') return 'success';
  return 'neutral';
}

function termKindBadge(kind?: string): { label: string; tone: BadgeTone } {
  const upper = (kind || '').toUpperCase();
  if (upper === 'MILESTONE') return { label: '里程碑', tone: 'info' };
  if (upper === 'PAYMENT') return { label: '收付款', tone: 'success' };
  if (upper === 'BOTH') return { label: '里程碑+收付款', tone: 'purple' };
  return { label: kind || '未分类', tone: 'neutral' };
}

interface ContractFormState {
  contractId?: number;
  contractNo: string;
  contractName: string;
  contractType: string;
  counterpartyName: string;
  amount: string;
  currency: string;
  startDate: string;
  endDate: string;
  ownerName: string;
  deptName: string;
  riskLevel: string;
  remark: string;
}

const EMPTY_CONTRACT_FORM: ContractFormState = {
  contractNo: '',
  contractName: '',
  contractType: 'SALES',
  counterpartyName: '',
  amount: '',
  currency: 'CNY',
  startDate: '',
  endDate: '',
  ownerName: '',
  deptName: '',
  riskLevel: 'LOW',
  remark: '',
};

interface TermFormState {
  termKind: 'MILESTONE' | 'PAYMENT' | 'BOTH';
  termName: string;
  plannedDate: string;
  plannedAmount: string;
  paymentRatio: string;
  remark: string;
}

const EMPTY_TERM_FORM: TermFormState = {
  termKind: 'BOTH',
  termName: '',
  plannedDate: '',
  plannedAmount: '',
  paymentRatio: '',
  remark: '',
};

interface TemplateFormState {
  templateId?: number;
  templateCode: string;
  templateName: string;
  contractType: string;
  status: string;
  content: string;
  version?: number;
}

const EMPTY_TEMPLATE_FORM: TemplateFormState = {
  templateCode: '',
  templateName: '',
  contractType: 'SALES',
  status: 'ACTIVE',
  content: '',
};

interface ThresholdFormState {
  id?: number;
  contractType: string;
  minAmount: string;
  maxAmount: string;
  approvalLevel: string;
  processKey: string;
  status: string;
  remark: string;
  version?: number;
}

const EMPTY_THRESHOLD_FORM: ThresholdFormState = {
  contractType: 'SALES',
  minAmount: '0',
  maxAmount: '',
  approvalLevel: 'T1',
  processKey: 'DEPT_MGR',
  status: 'ACTIVE',
  remark: '',
};

export default function ContractCenterPage({ defaultTab = 'contracts' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = useRouteTab(defaultTab, ['contracts', 'templates', 'thresholds']);

  // Contract tab state
  const [contractKeyword, setContractKeyword] = React.useState('');
  const [contractStatus, setContractStatus] = React.useState('ALL');
  const [contractTypeFilter, setContractTypeFilter] = React.useState('ALL');
  const [contractPage, setContractPage] = React.useState(1);
  const [contractPageSize, setContractPageSize] = React.useState(20);
  const [selectedContractId, setSelectedContractId] = React.useState<number | null>(null);

  // Contract dialogs
  const [contractDialogOpen, setContractDialogOpen] = React.useState(false);
  const [contractForm, setContractForm] = React.useState<ContractFormState>(EMPTY_CONTRACT_FORM);
  const [signDialogTarget, setSignDialogTarget] = React.useState<ContractVO | null>(null);
  const [signRemark, setSignRemark] = React.useState('');
  const [contractSigPadOpen, setContractSigPadOpen] = React.useState(false);
  const [contractSigFileId, setContractSigFileId] = React.useState<string | null>(null);

  // Fulfilment term dialogs
  const [termDialogOpen, setTermDialogOpen] = React.useState(false);
  const [termForm, setTermForm] = React.useState<TermFormState>(EMPTY_TERM_FORM);
  const [completeTermTarget, setCompleteTermTarget] = React.useState<ContractFulfilmentTermVO | null>(null);
  const [completeActualDate, setCompleteActualDate] = React.useState('');
  const [completeActualAmount, setCompleteActualAmount] = React.useState('');
  const [completeRemark, setCompleteRemark] = React.useState('');

  // Template tab state
  const [templateKeyword, setTemplateKeyword] = React.useState('');
  const [templateTypeFilter, setTemplateTypeFilter] = React.useState('ALL');
  const [templatePage, setTemplatePage] = React.useState(1);
  const [templatePageSize, setTemplatePageSize] = React.useState(20);
  const [templateDialogOpen, setTemplateDialogOpen] = React.useState(false);
  const [templateForm, setTemplateForm] = React.useState<TemplateFormState>(EMPTY_TEMPLATE_FORM);

  // Threshold tab state
  const [thresholdTypeFilter, setThresholdTypeFilter] = React.useState('ALL');
  const [thresholdStatusFilter, setThresholdStatusFilter] = React.useState('ALL');
  const [thresholdPage, setThresholdPage] = React.useState(1);
  const [thresholdPageSize, setThresholdPageSize] = React.useState(20);
  const [thresholdDialogOpen, setThresholdDialogOpen] = React.useState(false);
  const [thresholdForm, setThresholdForm] = React.useState<ThresholdFormState>(EMPTY_THRESHOLD_FORM);

  // Queries
  const contractsQuery = useQuery({
    queryKey: ['oa-contracts', contractKeyword, contractStatus, contractTypeFilter, contractPage, contractPageSize],
    queryFn: () =>
      oaContractApi.list({
        pageNum: contractPage,
        pageSize: contractPageSize,
        keyword: contractKeyword.trim() || undefined,
        contractName: contractKeyword.trim() || undefined,
        status: contractStatus === 'ALL' ? undefined : contractStatus,
        contractType: contractTypeFilter === 'ALL' ? undefined : contractTypeFilter,
      }),
    enabled: tab === 'contracts',
  });

  const drawerQuery = useQuery({
    queryKey: ['oa-contract-drawer', selectedContractId],
    queryFn: () => oaContractApi.getDrawer(selectedContractId as number),
    enabled: selectedContractId !== null,
  });

  const templatesQuery = useQuery({
    queryKey: ['oa-contract-templates', templateKeyword, templateTypeFilter, templatePage, templatePageSize],
    queryFn: () =>
      oaContractApi.listTemplates({
        pageNum: templatePage,
        pageSize: templatePageSize,
        keyword: templateKeyword.trim() || undefined,
        contractType: templateTypeFilter === 'ALL' ? undefined : templateTypeFilter,
      }),
    enabled: tab === 'templates',
  });

  const thresholdsQuery = useQuery({
    queryKey: ['oa-contract-thresholds', thresholdTypeFilter, thresholdStatusFilter, thresholdPage, thresholdPageSize],
    queryFn: () =>
      oaContractApi.listThresholds({
        pageNum: thresholdPage,
        pageSize: thresholdPageSize,
        contractType: thresholdTypeFilter === 'ALL' ? undefined : thresholdTypeFilter,
        status: thresholdStatusFilter === 'ALL' ? undefined : thresholdStatusFilter,
      }),
    enabled: tab === 'thresholds',
  });

  const activeWorkflowDefsQuery = useQuery({
    queryKey: ['workflow', 'definitions', 'active-for-contract'],
    queryFn: () => listDefinitions({ status: 'ACTIVE', pageNum: 1, pageSize: 100 }),
    enabled: thresholdDialogOpen,
    staleTime: 60_000,
  });

  const invalidateContracts = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa-contracts'] });
    if (selectedContractId !== null) {
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-drawer', selectedContractId] });
    }
  };

  // Contract mutations
  const saveContractMutation = useMutation({
    mutationFn: async (form: ContractFormState) => {
      const payload: Partial<ContractVO> = {
        contractId: form.contractId,
        contractNo: form.contractNo.trim() || undefined,
        contractName: form.contractName.trim(),
        contractType: form.contractType,
        counterpartyName: form.counterpartyName.trim() || undefined,
        amount: form.amount ? Number(form.amount) : 0,
        currency: form.currency || 'CNY',
        startDate: form.startDate || undefined,
        endDate: form.endDate || undefined,
        ownerName: form.ownerName.trim() || undefined,
        deptName: form.deptName.trim() || undefined,
        riskLevel: form.riskLevel,
        remark: form.remark.trim() || undefined,
      };
      if (form.contractId) {
        return oaContractApi.update(payload);
      }
      return oaContractApi.create(payload);
    },
    onSuccess: () => {
      toast.success(contractForm.contractId ? '合同已更新' : '合同已创建');
      setContractDialogOpen(false);
      invalidateContracts();
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存合同失败')),
  });

  const submitContractMutation = useMutation({
    mutationFn: (id: number) => oaContractApi.submit(id),
    onSuccess: () => {
      toast.success('已提交合同审批');
      invalidateContracts();
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交审批失败')),
  });

  const signContractMutation = useMutation({
    mutationFn: ({ id, remark }: { id: number; remark: string }) =>
      oaContractApi.sign(id, { remark: remark.trim() || undefined }),
    onSuccess: () => {
      toast.success('合同已完成签署');
      setSignDialogTarget(null);
      setSignRemark('');
      invalidateContracts();
    },
    onError: (err) => toast.error(getErrorMessage(err, '签署失败')),
  });

  const cancelContractMutation = useMutation({
    mutationFn: (id: number) => oaContractApi.cancel(id),
    onSuccess: () => {
      toast.success('合同已取消');
      invalidateContracts();
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消合同失败')),
  });

  const deleteContractMutation = useMutation({
    mutationFn: (id: number) => oaContractApi.remove([id]),
    onSuccess: (_res, id) => {
      toast.success('合同已删除');
      if (selectedContractId === id) {
        setSelectedContractId(null);
      }
      invalidateContracts();
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除合同失败')),
  });

  // Fulfilment term mutations
  const createTermMutation = useMutation({
    mutationFn: (form: TermFormState) => {
      if (!selectedContractId) throw new Error('未选择合同');
      return oaContractApi.createFulfilmentTerm(selectedContractId, {
        contractId: selectedContractId,
        termKind: form.termKind,
        termName: form.termName.trim(),
        plannedDate: form.plannedDate || undefined,
        plannedAmount: form.plannedAmount ? Number(form.plannedAmount) : undefined,
        paymentRatio: form.paymentRatio ? Number(form.paymentRatio) : undefined,
        remark: form.remark.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('履约与收付款条款已添加');
      setTermDialogOpen(false);
      setTermForm(EMPTY_TERM_FORM);
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-drawer', selectedContractId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '新增条款失败')),
  });

  const completeTermMutation = useMutation({
    mutationFn: ({
      contractId,
      termId,
      actualDate,
      actualAmount,
      remark,
    }: {
      contractId: number;
      termId: number;
      actualDate: string;
      actualAmount: string;
      remark: string;
    }) =>
      oaContractApi.completeFulfilmentTerm(contractId, termId, {
        actualDate: actualDate || undefined,
        actualAmount: actualAmount ? Number(actualAmount) : undefined,
        remark: remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('履约条款已确认完成');
      setCompleteTermTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-drawer', selectedContractId] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '完成条款失败')),
  });

  // Template mutations
  const saveTemplateMutation = useMutation({
    mutationFn: (form: TemplateFormState) => {
      const payload: Partial<ContractTemplateVO> = {
        templateId: form.templateId,
        id: form.templateId,
        templateCode: form.templateCode.trim() || undefined,
        templateName: form.templateName.trim(),
        category: form.contractType,
        contractType: form.contractType,
        status: form.status,
        content: form.content.trim() || undefined,
        version: form.version,
      };
      if (form.templateId) {
        return oaContractApi.updateTemplate(payload);
      }
      return oaContractApi.createTemplate(payload);
    },
    onSuccess: () => {
      toast.success(templateForm.templateId ? '合同模板已更新' : '合同模板已创建');
      setTemplateDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存模板失败')),
  });

  const deleteTemplateMutation = useMutation({
    mutationFn: (id: number) => oaContractApi.deleteTemplate(id),
    onSuccess: () => {
      toast.success('合同模板已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-templates'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除模板失败')),
  });

  // Threshold mutations
  const saveThresholdMutation = useMutation({
    mutationFn: (form: ThresholdFormState) => {
      const payload: Partial<ContractThresholdVO> = {
        id: form.id,
        contractType: form.contractType,
        minAmount: form.minAmount !== '' ? Number(form.minAmount) : 0,
        maxAmount: form.maxAmount !== '' ? Number(form.maxAmount) : undefined,
        approvalLevel: form.approvalLevel,
        processKey: form.processKey.trim() || undefined,
        status: form.status,
        remark: form.remark.trim() || undefined,
        version: form.version,
      };
      if (form.id) {
        return oaContractApi.updateThreshold(payload);
      }
      return oaContractApi.createThreshold(payload);
    },
    onSuccess: () => {
      toast.success(thresholdForm.id ? '审批阈值已更新' : '审批阈值已创建');
      setThresholdDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-thresholds'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存审批阈值失败')),
  });

  const deleteThresholdMutation = useMutation({
    mutationFn: (id: number) => oaContractApi.deleteThreshold(id),
    onSuccess: () => {
      toast.success('审批阈值已删除');
      void queryClient.invalidateQueries({ queryKey: ['oa-contract-thresholds'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除审批阈值失败')),
  });

  // Handlers
  const openCreateContract = () => {
    setContractForm(EMPTY_CONTRACT_FORM);
    setContractDialogOpen(true);
  };

  const openEditContract = (row: ContractVO) => {
    setContractForm({
      contractId: row.contractId,
      contractNo: row.contractNo ?? '',
      contractName: row.contractName ?? '',
      contractType: row.contractType ?? 'SALES',
      counterpartyName: row.counterpartyName ?? row.customerName ?? '',
      amount: row.amount !== undefined && row.amount !== null ? String(row.amount) : '',
      currency: row.currency ?? 'CNY',
      startDate: row.startDate ?? '',
      endDate: row.endDate ?? '',
      ownerName: row.ownerName ?? '',
      deptName: row.deptName ?? '',
      riskLevel: row.riskLevel ?? 'LOW',
      remark: row.remark ?? '',
    });
    setContractDialogOpen(true);
  };

  const openCreateTemplate = () => {
    setTemplateForm(EMPTY_TEMPLATE_FORM);
    setTemplateDialogOpen(true);
  };

  const openEditTemplate = (row: ContractTemplateVO) => {
    setTemplateForm({
      templateId: row.templateId ?? row.id,
      templateCode: row.templateCode ?? '',
      templateName: row.templateName ?? '',
      contractType: row.contractType ?? row.category ?? 'SALES',
      status: row.status ?? 'ACTIVE',
      content: row.content ?? '',
      version: row.version,
    });
    setTemplateDialogOpen(true);
  };

  const openCreateThreshold = () => {
    setThresholdForm(EMPTY_THRESHOLD_FORM);
    setThresholdDialogOpen(true);
  };

  const openEditThreshold = (row: ContractThresholdVO) => {
    setThresholdForm({
      id: row.id,
      contractType: row.contractType ?? row.businessUnit ?? 'SALES',
      minAmount: row.minAmount !== undefined && row.minAmount !== null ? String(row.minAmount) : '0',
      maxAmount: row.maxAmount !== undefined && row.maxAmount !== null ? String(row.maxAmount) : '',
      approvalLevel: row.approvalLevel ?? row.amountTier ?? 'T1',
      processKey: row.processKey ?? row.approverRole ?? 'DEPT_MGR',
      status: row.status ?? 'ACTIVE',
      remark: row.remark ?? '',
      version: row.version,
    });
    setThresholdDialogOpen(true);
  };

  const openCompleteTerm = (term: ContractFulfilmentTermVO) => {
    setCompleteTermTarget(term);
    setCompleteActualDate(new Date().toISOString().slice(0, 10));
    setCompleteActualAmount(
      term.plannedAmount !== undefined && term.plannedAmount !== null ? String(term.plannedAmount) : '',
    );
    setCompleteRemark('');
  };

  // Summary KPIs
  const contractItems = contractsQuery.data?.items ?? [];
  const contractStats = React.useMemo(() => {
    const totalAmount = contractItems.reduce((acc, item) => acc + Number(item.amount ?? 0), 0);
    const approvingCount = contractItems.filter((item) =>
      ['APPROVING', 'PENDING', 'SUBMITTED'].includes((item.status || '').toUpperCase()),
    ).length;
    const activeCount = contractItems.filter((item) =>
      ['ACTIVE', 'SIGNED', 'EXECUTING'].includes((item.status || '').toUpperCase()),
    ).length;
    return {
      totalCount: contractsQuery.data?.total ?? contractItems.length,
      totalAmount,
      approvingCount,
      activeCount,
    };
  }, [contractItems, contractsQuery.data?.total]);

  // Columns
  const contractColumns: DataTableColumn<ContractVO>[] = [
    {
      key: 'contractName',
      title: '合同名称 / 编号',
      width: 240,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.contractName}</div>
          <div className="truncate text-[11px] text-muted-foreground tabular-nums">
            {row.contractNo || `#${row.contractId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'contractType',
      title: '合同类型',
      width: 100,
      render: (row) => (
        <Badge tone="neutral">{getOptionLabel(CONTRACT_TYPE_OPTIONS, row.contractType)}</Badge>
      ),
    },
    {
      key: 'counterpartyName',
      title: '相对方单位',
      width: 170,
      render: (row) => (
        <span className="block truncate text-foreground">
          {row.counterpartyName || row.customerName || '-'}
        </span>
      ),
    },
    {
      key: 'amount',
      title: '合同金额',
      align: 'right',
      width: 130,
      render: (row) => (
        <span className="font-medium text-foreground tabular-nums">
          {formatMoney(row.amount, row.currency === 'USD' ? '$' : '¥')}
        </span>
      ),
    },
    {
      key: 'period',
      title: '有效期',
      width: 175,
      render: (row) => (
        <span className="text-xs text-muted-foreground tabular-nums">
          {row.startDate || '-'} ~ {row.endDate || '-'}
        </span>
      ),
    },
    {
      key: 'owner',
      title: '负责人 / 部门',
      width: 140,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.ownerName || '-'}</div>
          {row.deptName ? (
            <div className="truncate text-[11px] text-muted-foreground">{row.deptName}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'riskLevel',
      title: '风险',
      width: 80,
      render: (row) => (
        <Badge tone={riskBadgeTone(row.riskLevel)}>
          {getOptionLabel(RISK_LEVEL_OPTIONS, row.riskLevel, '未评估')}
        </Badge>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, CONTRACT_STATUS_FALLBACK);
        return (
          <Badge tone={toBadgeTone(meta.tone)} dot>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 220,
      render: (row) => {
        const st = (row.status || '').toUpperCase();
        const canEdit = st === 'DRAFT' || st === 'REJECTED' || st === '';
        const canSubmit = st === 'DRAFT' || st === 'REJECTED';
        const canSign = st === 'APPROVED';
        const canCancel = st === 'DRAFT' || st === 'APPROVING' || st === 'APPROVED';
        const canDelete = st === 'DRAFT' || st === 'CANCELLED' || st === 'REJECTED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(event) => event.stopPropagation()}
          >
            <Button
              size="xs"
              variant="ghost"
              onClick={() => setSelectedContractId(row.contractId)}
              title="查看详情与履约计划"
            >
              <IconEye className="size-3.5" stroke={1.75} />
              详情
            </Button>
            {canEdit ? (
              <Button size="xs" variant="ghost" onClick={() => openEditContract(row)}>
                <IconEdit className="size-3.5" stroke={1.75} />
              </Button>
            ) : null}
            {canSubmit ? (
              <Button
                size="xs"
                variant="outline"
                disabled={submitContractMutation.isPending}
                onClick={() => submitContractMutation.mutate(row.contractId)}
              >
                <IconSend className="size-3.5" stroke={1.75} />
                提交
              </Button>
            ) : null}
            {canSign ? (
              <Button
                size="xs"
                variant="default"
                onClick={() => {
                  setSignDialogTarget(row);
                  setSignRemark('');
                }}
              >
                <IconSignature className="size-3.5" stroke={1.75} />
                签署
              </Button>
            ) : null}
            {canCancel ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={cancelContractMutation.isPending}
                onClick={() => cancelContractMutation.mutate(row.contractId)}
                title="取消合同"
              >
                <IconBan className="size-3.5 text-muted-foreground" stroke={1.75} />
              </Button>
            ) : null}
            {canDelete ? (
              <Button
                size="xs"
                variant="ghost"
                disabled={deleteContractMutation.isPending}
                onClick={() => deleteContractMutation.mutate(row.contractId)}
                title="删除合同"
              >
                <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const templateColumns: DataTableColumn<ContractTemplateVO>[] = [
    {
      key: 'templateCode',
      title: '模板编码',
      width: 140,
      render: (row) => (
        <span className="font-mono text-xs text-muted-foreground">
          {row.templateCode || `TPL-${row.templateId ?? row.id}`}
        </span>
      ),
    },
    {
      key: 'templateName',
      title: '模板名称',
      width: 220,
      render: (row) => <span className="font-medium text-foreground">{row.templateName}</span>,
    },
    {
      key: 'contractType',
      title: '适用合同类型',
      width: 120,
      render: (row) => (
        <Badge tone="info">{getOptionLabel(CONTRACT_TYPE_OPTIONS, row.contractType)}</Badge>
      ),
    },
    {
      key: 'content',
      title: '正文摘要',
      render: (row) => (
        <span className="block max-w-[360px] truncate text-xs text-muted-foreground">
          {row.content || '暂无模板正文内容'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, CONTRACT_STATUS_FALLBACK);
        return (
          <Badge tone={toBadgeTone(meta.tone)} dot>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 130,
      render: (row) => {
        const id = row.templateId ?? row.id ?? 0;
        return (
          <div className="flex items-center justify-end gap-1">
            <Button size="xs" variant="ghost" onClick={() => openEditTemplate(row)}>
              <IconEdit className="size-3.5" stroke={1.75} />
              编辑
            </Button>
            <Button
              size="xs"
              variant="ghost"
              disabled={deleteTemplateMutation.isPending}
              onClick={() => deleteTemplateMutation.mutate(id)}
            >
              <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
            </Button>
          </div>
        );
      },
    },
  ];

  const thresholdColumns: DataTableColumn<ContractThresholdVO>[] = [
    {
      key: 'contractType',
      title: '合同类型',
      width: 120,
      render: (row) => (
        <Badge tone="info">{getOptionLabel(CONTRACT_TYPE_OPTIONS, row.contractType, '全部类型')}</Badge>
      ),
    },
    {
      key: 'range',
      title: '金额区间',
      width: 220,
      render: (row) => (
        <span className="font-medium text-foreground tabular-nums">
          {formatMoney(row.minAmount)} ~ {row.maxAmount ? formatMoney(row.maxAmount) : '无上限'}
        </span>
      ),
    },
    {
      key: 'approvalLevel',
      title: '审批层级',
      width: 150,
      render: (row) => (
        <Badge tone="purple">{getOptionLabel(APPROVAL_LEVEL_OPTIONS, row.approvalLevel)}</Badge>
      ),
    },
    {
      key: 'processKey',
      title: '审批角色 / 流程',
      width: 180,
      render: (row) => {
        const raw = row.processKey || row.approverRole || '';
        const label = APPROVER_ROLE_LABELS[raw.toUpperCase()] ?? raw;
        return <span className="text-xs text-muted-foreground">{label || '-'}</span>;
      },
    },
    {
      key: 'status',
      title: '状态',
      width: 90,
      render: (row) => {
        const meta = getStatusMeta(row.status, CONTRACT_STATUS_FALLBACK);
        return (
          <Badge tone={toBadgeTone(meta.tone)} dot>
            {meta.label}
          </Badge>
        );
      },
    },
    {
      key: 'remark',
      title: '说明',
      render: (row) => (
        <span className="block max-w-[240px] truncate text-xs text-muted-foreground">
          {row.remark || '-'}
        </span>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      align: 'right',
      width: 130,
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button size="xs" variant="ghost" onClick={() => openEditThreshold(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
            编辑
          </Button>
          <Button
            size="xs"
            variant="ghost"
            disabled={deleteThresholdMutation.isPending}
            onClick={() => deleteThresholdMutation.mutate(row.id)}
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const drawerContract = drawerQuery.data?.contract;
  const drawerTerms = drawerQuery.data?.fulfilmentTerms ?? [];
  const termSummary = React.useMemo(() => {
    const completed = drawerTerms.filter(
      (item) => (item.status || '').toUpperCase() === 'COMPLETED',
    ).length;
    const plannedTotal = drawerTerms.reduce((acc, item) => acc + Number(item.plannedAmount ?? 0), 0);
    const actualTotal = drawerTerms.reduce((acc, item) => acc + Number(item.actualAmount ?? 0), 0);
    return { total: drawerTerms.length, completed, plannedTotal, actualTotal };
  }, [drawerTerms]);

  const handleRefresh = () => {
    if (tab === 'contracts') {
      void contractsQuery.refetch();
    } else if (tab === 'templates') {
      void templatesQuery.refetch();
    } else {
      void thresholdsQuery.refetch();
    }
  };

  const primaryAction = () => {
    if (tab === 'contracts') {
      return (
        <Button size="sm" onClick={openCreateContract}>
          <IconPlus className="size-3.5" stroke={2} />
          新建合同
        </Button>
      );
    }
    if (tab === 'templates') {
      return (
        <Button size="sm" onClick={openCreateTemplate}>
          <IconPlus className="size-3.5" stroke={2} />
          新建模板
        </Button>
      );
    }
    return (
      <Button size="sm" onClick={openCreateThreshold}>
        <IconPlus className="size-3.5" stroke={2} />
        新增审批阈值
      </Button>
    );
  };

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="合同管理中心"
        badge={<Badge tone="info">OA 合同</Badge>}
        actions={
          <>
            <Button size="sm" variant="outline" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {primaryAction()}
          </>
        }
      />

      <Tabs
        value={tab}
        onValueChange={(v) => setTab(String(v))}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          <TabsTrigger value="contracts">
            <IconFileText className="size-3.5" stroke={1.75} />
            合同台账
          </TabsTrigger>
          <TabsTrigger value="templates">
            <IconTemplate className="size-3.5" stroke={1.75} />
            合同模板
          </TabsTrigger>
          <TabsTrigger value="thresholds">
            <IconScale className="size-3.5" stroke={1.75} />
            金额审批阈值
          </TabsTrigger>
        </TabsList>

        {/* Tab 1: 合同台账 */}
        <TabsContent value="contracts" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <Card>
              <CardContent className="flex items-center justify-between py-2.5">
                <div>
                  <div className="text-[11px] text-muted-foreground">合同总数</div>
                  <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                    {contractStats.totalCount}
                  </div>
                </div>
                <Badge tone="neutral">本页 {contractItems.length}</Badge>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="flex items-center justify-between py-2.5">
                <div>
                  <div className="text-[11px] text-muted-foreground">本页合同总额</div>
                  <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                    {formatMoney(contractStats.totalAmount)}
                  </div>
                </div>
                <Badge tone="info">汇总</Badge>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="flex items-center justify-between py-2.5">
                <div>
                  <div className="text-[11px] text-muted-foreground">审批中</div>
                  <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                    {contractStats.approvingCount}
                  </div>
                </div>
                <Badge tone="warning">待推进</Badge>
              </CardContent>
            </Card>
            <Card>
              <CardContent className="flex items-center justify-between py-2.5">
                <div>
                  <div className="text-[11px] text-muted-foreground">已签署 / 生效中</div>
                  <div className="mt-0.5 text-lg font-semibold text-foreground tabular-nums">
                    {contractStats.activeCount}
                  </div>
                </div>
                <Badge tone="success">履约中</Badge>
              </CardContent>
            </Card>
          </div>

          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-64">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={contractKeyword}
                onChange={(e) => {
                  setContractKeyword(e.target.value);
                  setContractPage(1);
                }}
                placeholder="搜索合同名称、编号或相对方..."
                className="pl-8"
              />
            </div>

            <div className="w-36">
              <Select
                value={contractTypeFilter}
                onValueChange={(v) => {
                  setContractTypeFilter(String(v ?? 'ALL'));
                  setContractPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部类型'
                        : getOptionLabel(CONTRACT_TYPE_OPTIONS, String(val ?? ''), '全部类型')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部类型</SelectItem>
                  {CONTRACT_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="w-36">
              <Select
                value={contractStatus}
                onValueChange={(v) => {
                  setContractStatus(String(v ?? 'ALL'));
                  setContractPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CONTRACT_STATUS_OPTIONS, String(val ?? 'ALL'), '全部状态')}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CONTRACT_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={contractColumns}
            data={contractItems}
            rowKey={(row) => row.contractId}
            loading={contractsQuery.isLoading}
            pageNum={contractPage}
            pageSize={contractPageSize}
            total={contractsQuery.data?.total ?? 0}
            onPageChange={setContractPage}
            onPageSizeChange={(size) => {
              setContractPageSize(size);
              setContractPage(1);
            }}
            onRowClick={(row) => setSelectedContractId(row.contractId)}
            activeRowKey={selectedContractId}
            emptyTitle="暂无合同记录"
            emptyDescription="点击右上角「新建合同」创建第一份合同台账"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 2: 合同模板 */}
        <TabsContent value="templates" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="relative w-64">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={templateKeyword}
                onChange={(e) => {
                  setTemplateKeyword(e.target.value);
                  setTemplatePage(1);
                }}
                placeholder="搜索模板编码或名称..."
                className="pl-8"
              />
            </div>

            <div className="w-36">
              <Select
                value={templateTypeFilter}
                onValueChange={(v) => {
                  setTemplateTypeFilter(String(v ?? 'ALL'));
                  setTemplatePage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部类型'
                        : getOptionLabel(CONTRACT_TYPE_OPTIONS, String(val ?? ''), '全部类型')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部类型</SelectItem>
                  {CONTRACT_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={templateColumns}
            data={templatesQuery.data?.items ?? []}
            rowKey={(row, idx) => row.templateId ?? row.id ?? idx}
            loading={templatesQuery.isLoading}
            pageNum={templatePage}
            pageSize={templatePageSize}
            total={templatesQuery.data?.total ?? 0}
            onPageChange={setTemplatePage}
            onPageSizeChange={(size) => {
              setTemplatePageSize(size);
              setTemplatePage(1);
            }}
            emptyTitle="暂无合同模板"
            emptyDescription="维护标准化合同范本以便业务快速起草"
            className="min-h-0 flex-1"
          />
        </TabsContent>

        {/* Tab 3: 金额审批阈值 */}
        <TabsContent value="thresholds" className="flex min-h-0 flex-1 flex-col gap-3 p-4">
          <div className="flex flex-wrap items-center gap-2 rounded-[8px] border border-border bg-card px-3 py-2">
            <div className="w-36">
              <Select
                value={thresholdTypeFilter}
                onValueChange={(v) => {
                  setThresholdTypeFilter(String(v ?? 'ALL'));
                  setThresholdPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部合同类型'
                        : getOptionLabel(CONTRACT_TYPE_OPTIONS, String(val ?? ''), '全部合同类型')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部合同类型</SelectItem>
                  {CONTRACT_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="w-32">
              <Select
                value={thresholdStatusFilter}
                onValueChange={(v) => {
                  setThresholdStatusFilter(String(v ?? 'ALL'));
                  setThresholdPage(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) =>
                      val === 'ALL'
                        ? '全部状态'
                        : getOptionLabel(ENABLE_STATUS_OPTIONS, String(val ?? ''), '全部状态')
                    }
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  {ENABLE_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>

          <DataTablePro
            columns={thresholdColumns}
            data={thresholdsQuery.data?.items ?? []}
            rowKey={(row) => row.id}
            loading={thresholdsQuery.isLoading}
            pageNum={thresholdPage}
            pageSize={thresholdPageSize}
            total={thresholdsQuery.data?.total ?? 0}
            onPageChange={setThresholdPage}
            onPageSizeChange={(size) => {
              setThresholdPageSize(size);
              setThresholdPage(1);
            }}
            emptyTitle="暂无金额审批阈值"
            emptyDescription="配置不同合同金额区间对应的审批流级别"
            className="min-h-0 flex-1"
          />
        </TabsContent>
      </Tabs>

      {/* 合同详情 + 统一履约与收付款计划抽屉 */}
      <DetailDrawer
        open={selectedContractId !== null}
        onOpenChange={(open) => {
          if (!open) setSelectedContractId(null);
        }}
        size="xl"
        approvalInstanceId={drawerContract?.instanceId}
        onApprovalActionCompleted={() => void drawerQuery.refetch()}
        title={drawerContract?.contractName ?? '合同详情'}
        description={
          drawerContract
            ? `${drawerContract.contractNo || `#${drawerContract.contractId}`} · ${drawerContract.counterpartyName || drawerContract.customerName || '未填相对方'}`
            : '加载合同与履约计划...'
        }
        headerExtra={
          drawerContract ? (
            drawerContract.instanceId ? (
              <ApprovalStatusBadge
                instanceId={drawerContract.instanceId}
                status={drawerContract.status}
                onActionCompleted={() => void drawerQuery.refetch()}
              />
            ) : (
              <Badge
                tone={toBadgeTone(getStatusMeta(drawerContract.status, CONTRACT_STATUS_FALLBACK).tone)}
                dot
              >
                {getStatusMeta(drawerContract.status, CONTRACT_STATUS_FALLBACK).label}
              </Badge>
            )
          ) : null
        }
        footer={
          drawerContract ? (
            <>
              <Button
                size="sm"
                variant="outline"
                onClick={() => void drawerQuery.refetch()}
                disabled={drawerQuery.isFetching}
              >
                <IconRefresh className="size-3.5" stroke={1.75} />
                刷新
              </Button>
              {['DRAFT', 'REJECTED'].includes((drawerContract.status || '').toUpperCase()) ? (
                <>
                  <Button size="sm" variant="outline" onClick={() => openEditContract(drawerContract)}>
                    <IconEdit className="size-3.5" stroke={1.75} />
                    编辑
                  </Button>
                  <Button
                    size="sm"
                    disabled={submitContractMutation.isPending}
                    onClick={() => submitContractMutation.mutate(drawerContract.contractId)}
                  >
                    <IconSend className="size-3.5" stroke={1.75} />
                    提交审批
                  </Button>
                </>
              ) : null}
              {(drawerContract.status || '').toUpperCase() === 'APPROVED' ? (
                <Button
                  size="sm"
                  onClick={() => {
                    setSignDialogTarget(drawerContract);
                    setSignRemark('');
                  }}
                >
                  <IconSignature className="size-3.5" stroke={1.75} />
                  签署合同
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {drawerQuery.isLoading ? (
          <div className="space-y-3">
            <div className="h-24 animate-pulse rounded-[8px] bg-muted/50" />
            <div className="h-44 animate-pulse rounded-[8px] bg-muted/50" />
          </div>
        ) : drawerContract ? (
          <div className="space-y-4">
            {/* 基本信息 */}
            <Card>
              <CardContent className="grid grid-cols-2 gap-x-4 gap-y-2.5 text-xs sm:grid-cols-3">
                <div>
                  <div className="text-muted-foreground">合同类型</div>
                  <div className="mt-0.5 font-medium text-foreground">
                    {getOptionLabel(CONTRACT_TYPE_OPTIONS, drawerContract.contractType)}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">合同金额</div>
                  <div className="mt-0.5 font-semibold text-foreground tabular-nums">
                    {formatMoney(drawerContract.amount, drawerContract.currency === 'USD' ? '$' : '¥')}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">风险等级</div>
                  <div className="mt-0.5">
                    <Badge tone={riskBadgeTone(drawerContract.riskLevel)}>
                      {getOptionLabel(RISK_LEVEL_OPTIONS, drawerContract.riskLevel, '未评估')}
                    </Badge>
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">有效期</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {drawerContract.startDate || '-'} ~ {drawerContract.endDate || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">负责人 / 部门</div>
                  <div className="mt-0.5 text-foreground">
                    {drawerContract.ownerName || '-'}
                    {drawerContract.deptName ? ` / ${drawerContract.deptName}` : ''}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">签署留痕</div>
                  <div className="mt-0.5 text-foreground tabular-nums">
                    {drawerContract.signedAt || '未签署'}
                    {drawerContract.signedIp ? ` (${drawerContract.signedIp})` : ''}
                  </div>
                </div>
                {drawerContract.remark ? (
                  <div className="col-span-2 sm:col-span-3">
                    <div className="text-muted-foreground">备注</div>
                    <div className="mt-0.5 text-foreground">{drawerContract.remark}</div>
                  </div>
                ) : null}
              </CardContent>
            </Card>

            {/* 履约与收付款计划 */}
            <div className="space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="text-[13px] font-semibold text-foreground">
                    履约与收付款计划
                  </span>
                  <Badge tone="info" count={termSummary.total} />
                  <span className="text-xs text-muted-foreground tabular-nums">
                    已完成 {termSummary.completed}/{termSummary.total} · 计划 {formatMoney(termSummary.plannedTotal)} · 实际 {formatMoney(termSummary.actualTotal)}
                  </span>
                </div>
                <Button
                  size="xs"
                  onClick={() => {
                    setTermForm(EMPTY_TERM_FORM);
                    setTermDialogOpen(true);
                  }}
                >
                  <IconPlus className="size-3.5" stroke={2} />
                  新增条款
                </Button>
              </div>

              {drawerTerms.length === 0 ? (
                <div className="rounded-[8px] border border-dashed border-border bg-muted/20 px-4 py-8 text-center text-xs text-muted-foreground">
                  暂无履约与收付款条款，点击右上角「新增条款」添加里程碑或收付款节点
                </div>
              ) : (
                <div className="space-y-2">
                  {drawerTerms.map((term, idx) => {
                    const tid = term.termId ?? term.id ?? idx;
                    const kind = termKindBadge(term.termKind);
                    const stMeta = getStatusMeta(term.status, CONTRACT_STATUS_FALLBACK);
                    const isDone = (term.status || '').toUpperCase() === 'COMPLETED';
                    return (
                      <div
                        key={tid}
                        className="flex flex-col gap-2 rounded-[8px] border border-border bg-card p-3 sm:flex-row sm:items-center sm:justify-between"
                      >
                        <div className="min-w-0 flex-1 space-y-1">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <Badge tone={kind.tone}>{kind.label}</Badge>
                            <span className="font-medium text-foreground">{term.termName}</span>
                            <Badge tone={toBadgeTone(stMeta.tone)} dot>
                              {stMeta.label}
                            </Badge>
                          </div>
                          <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground tabular-nums">
                            <span>计划日期: {term.plannedDate || '-'}</span>
                            {term.actualDate ? <span>完成日期: {term.actualDate}</span> : null}
                            {term.plannedAmount !== undefined && term.plannedAmount !== null ? (
                              <span>计划金额: {formatMoney(term.plannedAmount)}</span>
                            ) : null}
                            {term.actualAmount !== undefined && term.actualAmount !== null ? (
                              <span>实收/付: {formatMoney(term.actualAmount)}</span>
                            ) : null}
                            {term.paymentRatio !== undefined && term.paymentRatio !== null ? (
                              <span>比例: {term.paymentRatio}%</span>
                            ) : null}
                          </div>
                          {term.remark ? (
                            <div className="text-xs text-muted-foreground">{term.remark}</div>
                          ) : null}
                        </div>
                        <div className="flex shrink-0 items-center gap-1.5">
                          {!isDone ? (
                            <Button
                              size="xs"
                              variant="outline"
                              onClick={() => openCompleteTerm(term)}
                            >
                              <IconCheck className="size-3.5" stroke={2} />
                              完成履约
                            </Button>
                          ) : null}
                        </div>
                      </div>
                    );
                  })}
                </div>
              )}
            </div>
          </div>
        ) : (
          <div className="py-10 text-center text-xs text-muted-foreground">未找到合同详情</div>
        )}
      </DetailDrawer>

      {/* 新建 / 编辑合同弹窗 */}
      <Dialog open={contractDialogOpen} onOpenChange={setContractDialogOpen}>
        <DialogContent className="w-[620px]">
          <DialogHeader>
            <DialogTitle>{contractForm.contractId ? '编辑合同' : '新建合同'}</DialogTitle>
            <DialogDescription>填写合同主体、金额与有效期信息</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">合同名称 *</label>
              <Input
                value={contractForm.contractName}
                onChange={(e) => setContractForm((p) => ({ ...p, contractName: e.target.value }))}
                placeholder="例如：2026年度云服务框架协议"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">合同编号</label>
              <Input
                value={contractForm.contractNo}
                onChange={(e) => setContractForm((p) => ({ ...p, contractNo: e.target.value }))}
                placeholder="留空则由系统自动生成"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">合同类型</label>
              <Select
                value={contractForm.contractType}
                onValueChange={(v) => setContractForm((p) => ({ ...p, contractType: String(v ?? 'SALES') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CONTRACT_TYPE_OPTIONS, String(val ?? 'SALES'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CONTRACT_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">相对方单位 *</label>
              <Input
                value={contractForm.counterpartyName}
                onChange={(e) => setContractForm((p) => ({ ...p, counterpartyName: e.target.value }))}
                placeholder="客户或供应商全称"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">合同金额 *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={contractForm.amount}
                onChange={(e) => setContractForm((p) => ({ ...p, amount: e.target.value }))}
                placeholder="0.00"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">风险等级</label>
              <Select
                value={contractForm.riskLevel}
                onValueChange={(v) => setContractForm((p) => ({ ...p, riskLevel: String(v ?? 'LOW') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(RISK_LEVEL_OPTIONS, String(val ?? 'LOW'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {RISK_LEVEL_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">生效日期</label>
              <Input
                type="date"
                value={contractForm.startDate}
                onChange={(e) => setContractForm((p) => ({ ...p, startDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">到期日期</label>
              <Input
                type="date"
                value={contractForm.endDate}
                onChange={(e) => setContractForm((p) => ({ ...p, endDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">负责人</label>
              <Input
                value={contractForm.ownerName}
                onChange={(e) => setContractForm((p) => ({ ...p, ownerName: e.target.value }))}
                placeholder="经办人姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">所属部门</label>
              <Input
                value={contractForm.deptName}
                onChange={(e) => setContractForm((p) => ({ ...p, deptName: e.target.value }))}
                placeholder="经办部门"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">备注</label>
              <Textarea
                value={contractForm.remark}
                onChange={(e) => setContractForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="补充合同关键条款或背景说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setContractDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveContractMutation.isPending}
              onClick={() => {
                if (!contractForm.contractName.trim()) {
                  toast.warning('请填写合同名称');
                  return;
                }
                if (!contractForm.counterpartyName.trim()) {
                  toast.warning('请填写相对方单位');
                  return;
                }
                saveContractMutation.mutate(contractForm);
              }}
            >
              {saveContractMutation.isPending ? '保存中...' : '保存'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 签署确认弹窗 */}
      <Dialog
        open={signDialogTarget !== null}
        onOpenChange={(open) => {
          if (!open) {
            setSignDialogTarget(null);
            setContractSigFileId(null);
          }
        }}
      >
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>合同签署确认</DialogTitle>
            <DialogDescription>
              确认签署「{signDialogTarget?.contractName}」，支持移动端手写电子签章存证并记录签署留痕
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-[10px] border border-border bg-muted/20 p-3">
              <div className="text-xs">
                <div className="font-medium text-foreground">手写电子签章</div>
                <div className="text-[11px] text-muted-foreground">
                  {contractSigFileId ? `已存档手写签章（编号 #${contractSigFileId}）` : '可选：触控手写签字并写入合同签署留痕'}
                </div>
              </div>
              <Button
                type="button"
                size="sm"
                variant={contractSigFileId ? 'secondary' : 'outline'}
                onClick={() => setContractSigPadOpen(true)}
              >
                <IconSignature className="mr-1.5 size-3.5" stroke={1.75} />
                {contractSigFileId ? '重新手写签章' : '打开手写签字板'}
              </Button>
            </div>
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-foreground">签署备注</label>
              <Textarea
                value={signRemark}
                onChange={(e) => setSignRemark(e.target.value)}
                placeholder="可选：填写用印编号、归档说明或签署地点"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSignDialogTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={signContractMutation.isPending}
              onClick={() => {
                if (!signDialogTarget) return;
                const finalRemark = contractSigFileId
                  ? `${signRemark.trim() ? `${signRemark.trim()} | ` : ''}电子签章存证#${contractSigFileId}`
                  : signRemark;
                signContractMutation.mutate({
                  id: signDialogTarget.contractId,
                  remark: finalRemark,
                });
                setContractSigFileId(null);
              }}
            >
              确认签署
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <SignaturePadModal
        open={contractSigPadOpen}
        onOpenChange={setContractSigPadOpen}
        title={`合同电子签章 · ${signDialogTarget?.contractName ?? ''}`}
        onConfirm={(sig) => {
          setContractSigFileId(sig.fileId);
          toast.success('手写电子签章已存档');
        }}
      />

      {/* 新增履约与收付款条款弹窗 */}
      <Dialog open={termDialogOpen} onOpenChange={setTermDialogOpen}>
        <DialogContent className="w-[500px]">
          <DialogHeader>
            <DialogTitle>新增履约与收付款条款</DialogTitle>
            <DialogDescription>支持里程碑交付、收付款计划或双重合一节点</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">条款类型</label>
              <Select
                value={termForm.termKind}
                onValueChange={(v) =>
                  setTermForm((p) => ({
                    ...p,
                    termKind: String(v ?? 'BOTH') as TermFormState['termKind'],
                  }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(TERM_KIND_OPTIONS, String(val ?? 'BOTH'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {TERM_KIND_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">条款名称 *</label>
              <Input
                value={termForm.termName}
                onChange={(e) => setTermForm((p) => ({ ...p, termName: e.target.value }))}
                placeholder="例如：首期款支付 / 终验交付"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">计划日期</label>
              <Input
                type="date"
                value={termForm.plannedDate}
                onChange={(e) => setTermForm((p) => ({ ...p, plannedDate: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">收付款比例 (%)</label>
              <Input
                type="number"
                min="0"
                max="100"
                step="0.1"
                value={termForm.paymentRatio}
                onChange={(e) => setTermForm((p) => ({ ...p, paymentRatio: e.target.value }))}
                placeholder="例如：30"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">计划金额</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={termForm.plannedAmount}
                onChange={(e) => setTermForm((p) => ({ ...p, plannedAmount: e.target.value }))}
                placeholder="里程碑类条款可留空"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">验收/付款条件说明</label>
              <Textarea
                value={termForm.remark}
                onChange={(e) => setTermForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写交付物标准或开票付款前置条件"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTermDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={createTermMutation.isPending}
              onClick={() => {
                if (!termForm.termName.trim()) {
                  toast.warning('请填写条款名称');
                  return;
                }
                createTermMutation.mutate(termForm);
              }}
            >
              确认添加
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 完成履约条款弹窗 */}
      <Dialog
        open={completeTermTarget !== null}
        onOpenChange={(open) => {
          if (!open) setCompleteTermTarget(null);
        }}
      >
        <DialogContent className="w-[460px]">
          <DialogHeader>
            <DialogTitle>确认条款履约完成</DialogTitle>
            <DialogDescription>条款：{completeTermTarget?.termName}</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">实际完成日期</label>
              <Input
                type="date"
                value={completeActualDate}
                onChange={(e) => setCompleteActualDate(e.target.value)}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">实际金额</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={completeActualAmount}
                onChange={(e) => setCompleteActualAmount(e.target.value)}
                placeholder="0.00"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">履约确认备注</label>
              <Textarea
                value={completeRemark}
                onChange={(e) => setCompleteRemark(e.target.value)}
                placeholder="填写交付回单号、付款凭证号或验收结论"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCompleteTermTarget(null)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={completeTermMutation.isPending}
              onClick={() => {
                if (!completeTermTarget || !selectedContractId) return;
                const tid = completeTermTarget.termId ?? completeTermTarget.id;
                if (!tid) return;
                completeTermMutation.mutate({
                  contractId: selectedContractId,
                  termId: tid,
                  actualDate: completeActualDate,
                  actualAmount: completeActualAmount,
                  remark: completeRemark,
                });
              }}
            >
              确认完成
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑合同模板弹窗 */}
      <Dialog open={templateDialogOpen} onOpenChange={setTemplateDialogOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>{templateForm.templateId ? '编辑合同模板' : '新建合同模板'}</DialogTitle>
            <DialogDescription>维护标准合同范本供合同起草复用</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">模板编码</label>
              <Input
                value={templateForm.templateCode}
                onChange={(e) => setTemplateForm((p) => ({ ...p, templateCode: e.target.value }))}
                placeholder="例如：TPL-SALES-001"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">适用合同类型</label>
              <Select
                value={templateForm.contractType}
                onValueChange={(v) => setTemplateForm((p) => ({ ...p, contractType: String(v ?? 'SALES') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CONTRACT_TYPE_OPTIONS, String(val ?? 'SALES'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CONTRACT_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">模板名称 *</label>
              <Input
                value={templateForm.templateName}
                onChange={(e) => setTemplateForm((p) => ({ ...p, templateName: e.target.value }))}
                placeholder="例如：标准软件销售合同范本"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">状态</label>
              <Select
                value={templateForm.status}
                onValueChange={(v) => setTemplateForm((p) => ({ ...p, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(ENABLE_STATUS_OPTIONS, String(val ?? 'ACTIVE'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {ENABLE_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">模板正文 / 标准条款</label>
              <Textarea
                className="min-h-36"
                value={templateForm.content}
                onChange={(e) => setTemplateForm((p) => ({ ...p, content: e.target.value }))}
                placeholder="输入模板标准正文内容或占位变量..."
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTemplateDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveTemplateMutation.isPending}
              onClick={() => {
                if (!templateForm.templateName.trim()) {
                  toast.warning('请填写模板名称');
                  return;
                }
                saveTemplateMutation.mutate(templateForm);
              }}
            >
              保存模板
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建 / 编辑金额审批阈值弹窗 */}
      <Dialog open={thresholdDialogOpen} onOpenChange={setThresholdDialogOpen}>
        <DialogContent className="w-[520px]">
          <DialogHeader>
            <DialogTitle>{thresholdForm.id ? '编辑金额审批阈值' : '新增金额审批阈值'}</DialogTitle>
            <DialogDescription>根据合同类型与金额区间自动路由至对应审批流程</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">合同类型</label>
              <Select
                value={thresholdForm.contractType}
                onValueChange={(v) =>
                  setThresholdForm((p) => ({ ...p, contractType: String(v ?? 'SALES') }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(CONTRACT_TYPE_OPTIONS, String(val ?? 'SALES'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {CONTRACT_TYPE_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">审批级别</label>
              <Select
                value={thresholdForm.approvalLevel}
                onValueChange={(v) =>
                  setThresholdForm((p) => ({ ...p, approvalLevel: String(v ?? 'L1') }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(APPROVAL_LEVEL_OPTIONS, String(val ?? 'L1'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {APPROVAL_LEVEL_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">最小金额 (元) *</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={thresholdForm.minAmount}
                onChange={(e) => setThresholdForm((p) => ({ ...p, minAmount: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">最大金额 (元，留空为不限)</label>
              <Input
                type="number"
                min="0"
                step="0.01"
                value={thresholdForm.maxAmount}
                onChange={(e) => setThresholdForm((p) => ({ ...p, maxAmount: e.target.value }))}
                placeholder="不限"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">绑定审批流程定义 (processKey)</label>
              <Select
                value={thresholdForm.processKey || ''}
                onValueChange={(v) => setThresholdForm((p) => ({ ...p, processKey: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择已发布审批流程…" />
                </SelectTrigger>
                <SelectContent>
                  {(activeWorkflowDefsQuery.data?.items ?? []).map((def) => (
                    <SelectItem key={def.definitionId} value={def.processKey}>
                      {def.processName} ({def.processKey})
                    </SelectItem>
                  ))}
                  {thresholdForm.processKey &&
                  !(activeWorkflowDefsQuery.data?.items ?? []).some((d) => d.processKey === thresholdForm.processKey) ? (
                    <SelectItem value={thresholdForm.processKey}>{thresholdForm.processKey}</SelectItem>
                  ) : null}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-foreground">状态</label>
              <Select
                value={thresholdForm.status}
                onValueChange={(v) => setThresholdForm((p) => ({ ...p, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {(val) => getOptionLabel(ENABLE_STATUS_OPTIONS, String(val ?? 'ACTIVE'))}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {ENABLE_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-foreground">说明</label>
              <Textarea
                value={thresholdForm.remark}
                onChange={(e) => setThresholdForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="规则适用范围或审批节点补充说明"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setThresholdDialogOpen(false)}>
              取消
            </Button>
            <Button
              size="sm"
              disabled={saveThresholdMutation.isPending}
              onClick={() => {
                if (thresholdForm.minAmount === '' || Number(thresholdForm.minAmount) < 0) {
                  toast.warning('请填写有效的最小金额');
                  return;
                }
                if (
                  thresholdForm.maxAmount !== ''
                  && Number(thresholdForm.maxAmount) < Number(thresholdForm.minAmount)
                ) {
                  toast.warning('最大金额不能小于最小金额');
                  return;
                }
                saveThresholdMutation.mutate(thresholdForm);
              }}
            >
              保存阈值
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

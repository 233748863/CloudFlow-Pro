import * as React from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useAuth } from '@/context/AuthContext';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowBackUp,
  IconBan,
  IconBell,
  IconCertificate,
  IconCheck,
  IconEdit,
  IconEye,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconShieldCheck,
  IconTrash,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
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
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { getStatusMeta, type BadgeTone as OaBadgeTone, type StatusMeta } from '@/services/oa/common';
import {
  oaSealLicenseApi,
  type OaLicenseBorrowVO,
  type OaLicenseVO,
  type OaSealApplicationVO,
  type OaSealVO,
} from '@/services/oa/sealLicense';

type CenterTab = 'overview' | 'sealApps' | 'licenseBorrows' | 'seals' | 'licenses';

const ASSET_STATUS_META: Record<string, StatusMeta> = {
  AVAILABLE: { label: '在库可用', tone: 'success' },
  IDLE: { label: '在库可用', tone: 'success' },
  NORMAL: { label: '正常在库', tone: 'success' },
  BORROWED: { label: '已借出', tone: 'warning' },
  IN_USE: { label: '使用中', tone: 'brand' },
  DISABLED: { label: '停用', tone: 'neutral' },
  EXPIRED: { label: '已过期', tone: 'danger' },
  LOST: { label: '遗失', tone: 'danger' },
};

const USE_MODE_LABELS: Record<string, string> = {
  ON_SITE: '现场用印',
  BORROW_OUT: '外借用印',
  ELECTRONIC: '电子签章',
};

const SEAL_TYPE_LABELS: Record<string, string> = {
  COMPANY: '公司公章',
  OFFICIAL: '公司公章',
  LEGAL: '法人章',
  FINANCE: '财务专用章',
  CONTRACT: '合同专用章',
  HR: '人事专用章',
  INVOICE: '发票专用章',
  OTHER: '其他印章',
};

const LICENSE_TYPE_LABELS: Record<string, string> = {
  BUSINESS: '营业执照',
  PERMIT: '行政许可',
  QUALIFICATION: '行业资质',
  TAX: '税务登记证',
  ORG_CODE: '组织机构证',
  OTHER: '其他证照',
};

function toBadgeTone(tone?: OaBadgeTone): BadgeTone {
  if (!tone) return 'neutral';
  return tone === 'brand' ? 'purple' : tone;
}

function normalizeStatus(status?: string | null): string {
  return (status || '').toUpperCase();
}

function canEditOrSubmit(status?: string | null): boolean {
  const s = normalizeStatus(status);
  return s === 'DRAFT' || s === 'REJECTED';
}

function canCancel(status?: string | null): boolean {
  const s = normalizeStatus(status);
  return s === 'DRAFT' || s === 'PENDING' || s === 'APPROVING' || s === 'SUBMITTED' || s === 'APPROVED';
}

function canConfirmBorrow(status?: string | null): boolean {
  const s = normalizeStatus(status);
  return s === 'APPROVED' || s === 'PENDING_HANDOVER';
}

function canConfirmReturn(status?: string | null): boolean {
  const s = normalizeStatus(status);
  return s === 'BORROWED' || s === 'IN_USE' || s === 'OVERDUE';
}

function canDeleteDraft(status?: string | null): boolean {
  const s = normalizeStatus(status);
  return s === 'DRAFT' || s === 'CANCELLED' || s === 'REJECTED';
}

interface OverviewRow {
  rowKey: string;
  bizType: 'SEAL' | 'LICENSE';
  bizId: number;
  code: string;
  assetName: string;
  applicantName: string;
  deptName: string;
  expectedReturnTime: string;
  actualBorrowTime: string;
  status: string;
  raw: Record<string, unknown>;
}

interface RemarkActionState {
  title: string;
  description: string;
  confirmText: string;
  placeholder?: string;
  onConfirm: (remark: string) => Promise<void>;
}

type DrawerTarget =
  | { kind: 'sealApp'; item: OaSealApplicationVO }
  | { kind: 'licenseBorrow'; item: OaLicenseBorrowVO }
  | { kind: 'seal'; item: OaSealVO }
  | { kind: 'license'; item: OaLicenseVO };

export default function SealLicenseCenterPage({ defaultTab = 'overview' }: { defaultTab?: CenterTab } = {}) {
  const queryClient = useQueryClient();
  const { hasPermission } = useAuth();
  const canManageLedger = hasPermission(['oa:seal:add', 'oa:seal:edit', 'oa:license:add', 'oa:license:edit', 'oa:borrow:list']);
  const allowedTabs = React.useMemo<readonly CenterTab[]>(
    () =>
      canManageLedger
        ? (['overview', 'sealApps', 'licenseBorrows', 'seals', 'licenses'] as const)
        : (['sealApps', 'licenseBorrows'] as const),
    [canManageLedger],
  );
  const [tab, setTab] = useRouteTab<CenterTab>(defaultTab, allowedTabs);
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('ALL');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  const [drawerTarget, setDrawerTarget] = React.useState<DrawerTarget | null>(null);
  const [remarkAction, setRemarkAction] = React.useState<RemarkActionState | null>(null);
  const [remarkText, setRemarkText] = React.useState('');

  // 用印申请表单
  const [sealAppDialogOpen, setSealAppDialogOpen] = React.useState(false);
  const [editingSealApp, setEditingSealApp] = React.useState<OaSealApplicationVO | null>(null);
  const [sealAppForm, setSealAppForm] = React.useState({
    sealId: '',
    useMode: 'ON_SITE',
    documentName: '',
    documentCount: '1',
    useReason: '',
    plannedUseTime: '',
    expectedReturnTime: '',
    remark: '',
  });

  // 证照借用表单
  const [licenseBorrowDialogOpen, setLicenseBorrowDialogOpen] = React.useState(false);
  const [editingLicenseBorrow, setEditingLicenseBorrow] = React.useState<OaLicenseBorrowVO | null>(null);
  const [licenseBorrowForm, setLicenseBorrowForm] = React.useState({
    licenseId: '',
    purpose: '',
    plannedBorrowTime: '',
    expectedReturnTime: '',
    remark: '',
  });

  // 印章台账表单
  const [sealDialogOpen, setSealDialogOpen] = React.useState(false);
  const [editingSeal, setEditingSeal] = React.useState<OaSealVO | null>(null);
  const [sealForm, setSealForm] = React.useState({
    sealNo: '',
    sealName: '',
    sealType: 'OFFICIAL',
    custodianName: '',
    storageLocation: '',
    status: 'AVAILABLE',
    expiryDate: '',
    remark: '',
  });

  // 证照台账表单
  const [licenseDialogOpen, setLicenseDialogOpen] = React.useState(false);
  const [editingLicense, setEditingLicense] = React.useState<OaLicenseVO | null>(null);
  const [licenseForm, setLicenseForm] = React.useState({
    licenseNo: '',
    licenseName: '',
    licenseType: 'BUSINESS',
    custodianName: '',
    storageLocation: '',
    status: 'AVAILABLE',
    expiryDate: '',
    remark: '',
  });

  const queryParams = React.useMemo(
    () => ({
      pageNum,
      pageSize,
      keyword: keyword.trim() || undefined,
      status: statusFilter === 'ALL' ? undefined : statusFilter,
    }),
    [pageNum, pageSize, keyword, statusFilter],
  );

  const summaryQuery = useQuery({
    queryKey: ['oa-seal-license-summary'],
    queryFn: () => oaSealLicenseApi.getBorrowSummary(),
  });

  const availableSealsQuery = useQuery({
    queryKey: ['oa-seals-available'],
    queryFn: () => oaSealLicenseApi.listAvailableSeals(),
  });

  const availableLicensesQuery = useQuery({
    queryKey: ['oa-licenses-available'],
    queryFn: () => oaSealLicenseApi.listAvailableLicenses(),
  });

  const sealAppsQuery = useQuery({
    queryKey: ['oa-seal-apps', tab === 'sealApps' ? queryParams : { pageNum: 1, pageSize: 20 }],
    queryFn: () => oaSealLicenseApi.listSealApps(tab === 'sealApps' ? queryParams : { pageNum: 1, pageSize: 20 }),
    enabled: tab === 'sealApps' || tab === 'overview',
  });

  const licenseBorrowsQuery = useQuery({
    queryKey: ['oa-license-borrows', tab === 'licenseBorrows' ? queryParams : { pageNum: 1, pageSize: 20 }],
    queryFn: () =>
      oaSealLicenseApi.listLicenseBorrows(tab === 'licenseBorrows' ? queryParams : { pageNum: 1, pageSize: 20 }),
    enabled: tab === 'licenseBorrows' || tab === 'overview',
  });

  const sealsQuery = useQuery({
    queryKey: ['oa-seals', queryParams],
    queryFn: () => oaSealLicenseApi.listSeals(queryParams),
    enabled: tab === 'seals',
  });

  const licensesQuery = useQuery({
    queryKey: ['oa-licenses', queryParams],
    queryFn: () => oaSealLicenseApi.listLicenses(queryParams),
    enabled: tab === 'licenses',
  });

  const invalidateAll = React.useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['oa-seal-license-summary'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-seals-available'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-licenses-available'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-seal-apps'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-license-borrows'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-seals'] });
    void queryClient.invalidateQueries({ queryKey: ['oa-licenses'] });
  }, [queryClient]);

  const runActionMutation = useMutation({
    mutationFn: async (fn: () => Promise<unknown>) => fn(),
    onSuccess: () => {
      invalidateAll();
    },
    onError: (err) => {
      toast.error(getErrorMessage(err, '操作失败'));
    },
  });

  const executeWithToast = (fn: () => Promise<unknown>, successMessage: string, closeDrawer = false) => {
    runActionMutation.mutate(fn, {
      onSuccess: () => {
        toast.success(successMessage);
        if (closeDrawer) setDrawerTarget(null);
      },
    });
  };

  const openRemarkDialog = (config: RemarkActionState) => {
    setRemarkText('');
    setRemarkAction(config);
  };

  // 构建总览行
  const overviewRows = React.useMemo<OverviewRow[]>(() => {
    const rawItems = summaryQuery.data?.items;
    const kw = keyword.trim().toLowerCase();
    const statusTarget = statusFilter === 'ALL' ? '' : statusFilter.toUpperCase();

    let rows: OverviewRow[] = [];
    if (Array.isArray(rawItems) && rawItems.length > 0) {
      rows = rawItems.map((item, idx) => {
        const bizRaw = String(item.bizType ?? item.type ?? (item.licenseId ? 'LICENSE' : 'SEAL')).toUpperCase();
        const bizType: 'SEAL' | 'LICENSE' = bizRaw.includes('LICENSE') ? 'LICENSE' : 'SEAL';
        const bizId = Number(item.bizId ?? item.applicationId ?? item.borrowId ?? item.id ?? idx);
        return {
          rowKey: `${bizType}-${bizId}-${idx}`,
          bizType,
          bizId,
          code: String(item.bizNo ?? item.applicationNo ?? item.borrowNo ?? `#${bizId}`),
          assetName: String(item.assetName ?? item.sealName ?? item.licenseName ?? '-'),
          applicantName: String(item.applicantName ?? '-'),
          deptName: String(item.deptName ?? '-'),
          expectedReturnTime: String(item.expectedReturnTime ?? '-'),
          actualBorrowTime: String(item.actualBorrowTime ?? item.plannedUseTime ?? item.plannedBorrowTime ?? '-'),
          status: String(item.status ?? ''),
          raw: item,
        };
      });
    } else {
      const sealRows: OverviewRow[] = (sealAppsQuery.data?.items ?? [])
        .filter((i) => ['APPROVED', 'BORROWED', 'IN_USE', 'OVERDUE'].includes(normalizeStatus(i.status)))
        .map((i) => ({
          rowKey: `SEAL-${i.applicationId}`,
          bizType: 'SEAL',
          bizId: i.applicationId,
          code: i.applicationNo || `YS-${i.applicationId}`,
          assetName: i.sealName || '-',
          applicantName: i.applicantName || '-',
          deptName: i.deptName || '-',
          expectedReturnTime: i.expectedReturnTime || '-',
          actualBorrowTime: i.actualBorrowTime || i.plannedUseTime || '-',
          status: i.status || '',
          raw: i as unknown as Record<string, unknown>,
        }));
      const licRows: OverviewRow[] = (licenseBorrowsQuery.data?.items ?? [])
        .filter((i) => ['APPROVED', 'BORROWED', 'IN_USE', 'OVERDUE'].includes(normalizeStatus(i.status)))
        .map((i) => ({
          rowKey: `LICENSE-${i.borrowId}`,
          bizType: 'LICENSE',
          bizId: i.borrowId,
          code: i.borrowNo || `ZZ-${i.borrowId}`,
          assetName: i.licenseName || '-',
          applicantName: i.applicantName || '-',
          deptName: i.deptName || '-',
          expectedReturnTime: i.expectedReturnTime || '-',
          actualBorrowTime: i.actualBorrowTime || i.plannedBorrowTime || '-',
          status: i.status || '',
          raw: i as unknown as Record<string, unknown>,
        }));
      rows = [...sealRows, ...licRows];
    }

    return rows.filter((row) => {
      if (statusTarget && normalizeStatus(row.status) !== statusTarget) return false;
      if (!kw) return true;
      return (
        row.code.toLowerCase().includes(kw) ||
        row.assetName.toLowerCase().includes(kw) ||
        row.applicantName.toLowerCase().includes(kw)
      );
    });
  }, [summaryQuery.data?.items, sealAppsQuery.data?.items, licenseBorrowsQuery.data?.items, keyword, statusFilter]);

  // 打开用印申请弹窗
  const openSealAppForm = (item?: OaSealApplicationVO) => {
    if (item) {
      setEditingSealApp(item);
      setSealAppForm({
        sealId: item.sealId ? String(item.sealId) : '',
        useMode: item.useMode || 'ON_SITE',
        documentName: item.documentName || '',
        documentCount: item.documentCount ? String(item.documentCount) : '1',
        useReason: item.useReason || '',
        plannedUseTime: item.plannedUseTime || '',
        expectedReturnTime: item.expectedReturnTime || '',
        remark: item.remark || '',
      });
    } else {
      setEditingSealApp(null);
      setSealAppForm({
        sealId: '',
        useMode: 'ON_SITE',
        documentName: '',
        documentCount: '1',
        useReason: '',
        plannedUseTime: '',
        expectedReturnTime: '',
        remark: '',
      });
    }
    setSealAppDialogOpen(true);
  };

  const handleSaveSealApp = () => {
    if (!sealAppForm.sealId) {
      toast.warning('请选择需要使用的印章');
      return;
    }
    if (!sealAppForm.documentName.trim()) {
      toast.warning('请输入用印文件名称');
      return;
    }
    const payload: Partial<OaSealApplicationVO> = {
      ...(editingSealApp ? { applicationId: editingSealApp.applicationId } : {}),
      sealId: Number(sealAppForm.sealId),
      useMode: sealAppForm.useMode,
      documentName: sealAppForm.documentName.trim(),
      documentCount: Math.max(1, Number(sealAppForm.documentCount) || 1),
      useReason: sealAppForm.useReason.trim() || undefined,
      plannedUseTime: sealAppForm.plannedUseTime || undefined,
      expectedReturnTime: sealAppForm.expectedReturnTime || undefined,
      remark: sealAppForm.remark.trim() || undefined,
    };
    runActionMutation.mutate(
      () => (editingSealApp ? oaSealLicenseApi.updateSealApp(payload) : oaSealLicenseApi.createSealApp(payload)),
      {
        onSuccess: () => {
          toast.success(editingSealApp ? '用印申请已更新' : '用印申请已保存草稿');
          setSealAppDialogOpen(false);
        },
      },
    );
  };

  // 打开证照借用弹窗
  const openLicenseBorrowForm = (item?: OaLicenseBorrowVO) => {
    if (item) {
      setEditingLicenseBorrow(item);
      setLicenseBorrowForm({
        licenseId: item.licenseId ? String(item.licenseId) : '',
        purpose: item.purpose || '',
        plannedBorrowTime: item.plannedBorrowTime || '',
        expectedReturnTime: item.expectedReturnTime || '',
        remark: item.remark || '',
      });
    } else {
      setEditingLicenseBorrow(null);
      setLicenseBorrowForm({
        licenseId: '',
        purpose: '',
        plannedBorrowTime: '',
        expectedReturnTime: '',
        remark: '',
      });
    }
    setLicenseBorrowDialogOpen(true);
  };

  const handleSaveLicenseBorrow = () => {
    if (!licenseBorrowForm.licenseId) {
      toast.warning('请选择借用证照');
      return;
    }
    if (!licenseBorrowForm.purpose.trim()) {
      toast.warning('请填写借用事由');
      return;
    }
    const payload: Partial<OaLicenseBorrowVO> = {
      ...(editingLicenseBorrow ? { borrowId: editingLicenseBorrow.borrowId } : {}),
      licenseId: Number(licenseBorrowForm.licenseId),
      purpose: licenseBorrowForm.purpose.trim(),
      plannedBorrowTime: licenseBorrowForm.plannedBorrowTime || undefined,
      expectedReturnTime: licenseBorrowForm.expectedReturnTime || undefined,
      remark: licenseBorrowForm.remark.trim() || undefined,
    };
    runActionMutation.mutate(
      () =>
        editingLicenseBorrow
          ? oaSealLicenseApi.updateLicenseBorrow(payload)
          : oaSealLicenseApi.createLicenseBorrow(payload),
      {
        onSuccess: () => {
          toast.success(editingLicenseBorrow ? '证照借用单已更新' : '证照借用单已保存草稿');
          setLicenseBorrowDialogOpen(false);
        },
      },
    );
  };

  // 印章台账弹窗
  const openSealForm = (item?: OaSealVO) => {
    if (item) {
      setEditingSeal(item);
      setSealForm({
        sealNo: item.sealNo || '',
        sealName: item.sealName || '',
        sealType: item.sealType || 'OFFICIAL',
        custodianName: item.custodianName || '',
        storageLocation: item.storageLocation || '',
        status: item.status || 'AVAILABLE',
        expiryDate: item.expiryDate || '',
        remark: item.remark || '',
      });
    } else {
      setEditingSeal(null);
      setSealForm({
        sealNo: '',
        sealName: '',
        sealType: 'OFFICIAL',
        custodianName: '',
        storageLocation: '',
        status: 'AVAILABLE',
        expiryDate: '',
        remark: '',
      });
    }
    setSealDialogOpen(true);
  };

  const handleSaveSeal = () => {
    if (!sealForm.sealName.trim()) {
      toast.warning('请输入印章名称');
      return;
    }
    const payload: Partial<OaSealVO> = {
      ...(editingSeal ? { sealId: editingSeal.sealId, version: editingSeal.version } : {}),
      sealNo: sealForm.sealNo.trim() || undefined,
      sealName: sealForm.sealName.trim(),
      sealType: sealForm.sealType,
      custodianName: sealForm.custodianName.trim() || undefined,
      storageLocation: sealForm.storageLocation.trim() || undefined,
      status: sealForm.status,
      expiryDate: sealForm.expiryDate || undefined,
      remark: sealForm.remark.trim() || undefined,
    };
    runActionMutation.mutate(
      () => (editingSeal ? oaSealLicenseApi.updateSeal(payload) : oaSealLicenseApi.createSeal(payload)),
      {
        onSuccess: () => {
          toast.success(editingSeal ? '印章信息已更新' : '印章已新增入账');
          setSealDialogOpen(false);
        },
      },
    );
  };

  // 证照台账弹窗
  const openLicenseForm = (item?: OaLicenseVO) => {
    if (item) {
      setEditingLicense(item);
      setLicenseForm({
        licenseNo: item.licenseNo || '',
        licenseName: item.licenseName || '',
        licenseType: item.licenseType || 'BUSINESS',
        custodianName: item.custodianName || '',
        storageLocation: item.storageLocation || '',
        status: item.status || 'AVAILABLE',
        expiryDate: item.expiryDate || '',
        remark: item.remark || '',
      });
    } else {
      setEditingLicense(null);
      setLicenseForm({
        licenseNo: '',
        licenseName: '',
        licenseType: 'BUSINESS',
        custodianName: '',
        storageLocation: '',
        status: 'AVAILABLE',
        expiryDate: '',
        remark: '',
      });
    }
    setLicenseDialogOpen(true);
  };

  const handleSaveLicense = () => {
    if (!licenseForm.licenseName.trim()) {
      toast.warning('请输入证照名称');
      return;
    }
    const payload: Partial<OaLicenseVO> = {
      ...(editingLicense ? { licenseId: editingLicense.licenseId, version: editingLicense.version } : {}),
      licenseNo: licenseForm.licenseNo.trim() || undefined,
      licenseName: licenseForm.licenseName.trim(),
      licenseType: licenseForm.licenseType,
      custodianName: licenseForm.custodianName.trim() || undefined,
      storageLocation: licenseForm.storageLocation.trim() || undefined,
      status: licenseForm.status,
      expiryDate: licenseForm.expiryDate || undefined,
      remark: licenseForm.remark.trim() || undefined,
    };
    runActionMutation.mutate(
      () => (editingLicense ? oaSealLicenseApi.updateLicense(payload) : oaSealLicenseApi.createLicense(payload)),
      {
        onSuccess: () => {
          toast.success(editingLicense ? '证照信息已更新' : '证照已新增入账');
          setLicenseDialogOpen(false);
        },
      },
    );
  };

  const summary = summaryQuery.data;

  // 列定义：借还总览
  const overviewColumns: DataTableColumn<OverviewRow>[] = [
    {
      key: 'bizType',
      title: '类别',
      width: 90,
      render: (row) => (
        <Badge tone={row.bizType === 'SEAL' ? 'info' : 'purple'}>
          {row.bizType === 'SEAL' ? '印章' : '证照'}
        </Badge>
      ),
    },
    {
      key: 'code',
      title: '单号 / 标的',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.assetName}</div>
          <div className="truncate text-xs text-muted-foreground">{row.code}</div>
        </div>
      ),
    },
    {
      key: 'applicant',
      title: '申请人 / 部门',
      width: 160,
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">{row.applicantName}</div>
          <div className="text-muted-foreground">{row.deptName}</div>
        </div>
      ),
    },
    {
      key: 'borrowTime',
      title: '借出 / 计划时间',
      width: 155,
      render: (row) => <span className="text-xs tabular-nums text-muted-foreground">{row.actualBorrowTime}</span>,
    },
    {
      key: 'returnTime',
      title: '预计归还',
      width: 155,
      render: (row) => <span className="text-xs tabular-nums text-muted-foreground">{row.expectedReturnTime}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '快捷操作',
      width: 210,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          {canConfirmBorrow(row.status) ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() =>
                openRemarkDialog({
                  title: row.bizType === 'SEAL' ? '确认印章借出交接' : '确认证照借出交接',
                  description: `${row.assetName}（${row.code}）`,
                  confirmText: '确认借出',
                  placeholder: '可填写交接备注',
                  onConfirm: async (remark) => {
                    if (row.bizType === 'SEAL') {
                      await oaSealLicenseApi.confirmSealBorrow(row.bizId, remark);
                    } else {
                      await oaSealLicenseApi.confirmLicenseBorrow(row.bizId, remark);
                    }
                    toast.success('借出交接已确认');
                  },
                })
              }
            >
              <IconCheck className="size-3.5" stroke={1.75} />
              确认借出
            </Button>
          ) : null}
          {canConfirmReturn(row.status) ? (
            <>
              <Button
                size="xs"
                variant="outline"
                onClick={() =>
                  openRemarkDialog({
                    title: row.bizType === 'SEAL' ? '确认印章归还' : '确认证照归还',
                    description: `${row.assetName}（${row.code}）`,
                    confirmText: '确认归还',
                    placeholder: '可填写完好情况或归还备注',
                    onConfirm: async (remark) => {
                      if (row.bizType === 'SEAL') {
                        await oaSealLicenseApi.confirmSealReturn(row.bizId, remark);
                      } else {
                        await oaSealLicenseApi.confirmLicenseReturn(row.bizId, remark);
                      }
                      toast.success('归还已登记');
                    },
                  })
                }
              >
                <IconArrowBackUp className="size-3.5" stroke={1.75} />
                归还
              </Button>
              <Button
                size="xs"
                variant="ghost"
                onClick={() =>
                  openRemarkDialog({
                    title: '发送归还催办提醒',
                    description: `提醒 ${row.applicantName} 归还 ${row.assetName}`,
                    confirmText: '发送催还',
                    placeholder: '填写催还说明（选填）',
                    onConfirm: async (remark) => {
                      if (row.bizType === 'SEAL') {
                        await oaSealLicenseApi.remindSealBorrow(row.bizId, remark);
                      } else {
                        await oaSealLicenseApi.remindLicenseBorrow(row.bizId, remark);
                      }
                      toast.success('催还提醒已发送');
                    },
                  })
                }
              >
                <IconBell className="size-3.5" stroke={1.75} />
                催还
              </Button>
            </>
          ) : null}
        </div>
      ),
    },
  ];

  // 列定义：用印申请
  const sealAppColumns: DataTableColumn<OaSealApplicationVO>[] = [
    {
      key: 'documentName',
      title: '用印文件 / 单号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.documentName || '未命名文件'}</div>
          <div className="truncate text-xs text-muted-foreground">{row.applicationNo || `YS-${row.applicationId}`}</div>
        </div>
      ),
    },
    {
      key: 'sealName',
      title: '印章 / 方式',
      width: 170,
      render: (row) => (
        <div className="text-xs">
          <div className="font-medium text-foreground">{row.sealName || '-'}</div>
          <div className="text-muted-foreground">
            {USE_MODE_LABELS[row.useMode || ''] || row.useMode || '-'} · {row.documentCount ?? 1}份
          </div>
        </div>
      ),
    },
    {
      key: 'applicant',
      title: '申请人',
      width: 130,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.applicantName || '-'}</div>
          <div className="text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'time',
      title: '计划 / 应还时间',
      width: 175,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>用印：{row.plannedUseTime || '-'}</div>
          <div>应还：{row.expectedReturnTime || '-'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 240,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => setDrawerTarget({ kind: 'sealApp', item: row })}>
            <IconEye className="size-3.5" stroke={1.75} />
          </Button>
          {canEditOrSubmit(row.status) ? (
            <>
              <Button size="xs" variant="ghost" onClick={() => openSealAppForm(row)}>
                <IconEdit className="size-3.5" stroke={1.75} />
              </Button>
              <Button
                size="xs"
                variant="outline"
                onClick={() =>
                  executeWithToast(() => oaSealLicenseApi.submitSealApp(row.applicationId), '已提交用印审批')
                }
              >
                <IconSend className="size-3.5" stroke={1.75} />
                提交
              </Button>
            </>
          ) : null}
          {canConfirmBorrow(row.status) ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() =>
                openRemarkDialog({
                  title: '确认印章借出',
                  description: `${row.sealName || ''} · ${row.documentName || ''}`,
                  confirmText: '确认借出',
                  onConfirm: async (remark) => {
                    await oaSealLicenseApi.confirmSealBorrow(row.applicationId, remark);
                    toast.success('已确认印章借出');
                  },
                })
              }
            >
              <IconCheck className="size-3.5" stroke={1.75} />
              借出
            </Button>
          ) : null}
          {canConfirmReturn(row.status) ? (
            <>
              <Button
                size="xs"
                variant="outline"
                onClick={() =>
                  openRemarkDialog({
                    title: '确认印章归还',
                    description: `${row.sealName || ''} · ${row.documentName || ''}`,
                    confirmText: '确认归还',
                    onConfirm: async (remark) => {
                      await oaSealLicenseApi.confirmSealReturn(row.applicationId, remark);
                      toast.success('已确认印章归还');
                    },
                  })
                }
              >
                <IconArrowBackUp className="size-3.5" stroke={1.75} />
                归还
              </Button>
              <Button
                size="xs"
                variant="ghost"
                onClick={() =>
                  openRemarkDialog({
                    title: '催还印章',
                    description: `向 ${row.applicantName || '申请人'} 发送归还提醒`,
                    confirmText: '发送提醒',
                    onConfirm: async (remark) => {
                      await oaSealLicenseApi.remindSealBorrow(row.applicationId, remark);
                      toast.success('催还提醒已发送');
                    },
                  })
                }
              >
                <IconBell className="size-3.5" stroke={1.75} />
              </Button>
            </>
          ) : null}
          {canCancel(row.status) ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                executeWithToast(() => oaSealLicenseApi.cancelSealApp(row.applicationId), '已取消用印申请')
              }
            >
              <IconBan className="size-3.5" stroke={1.75} />
            </Button>
          ) : null}
          {canDeleteDraft(row.status) ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                executeWithToast(() => oaSealLicenseApi.deleteSealApps([row.applicationId]), '用印申请已删除')
              }
            >
              <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  // 列定义：证照借用
  const licenseBorrowColumns: DataTableColumn<OaLicenseBorrowVO>[] = [
    {
      key: 'licenseName',
      title: '证照 / 借用单号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.licenseName || '-'}</div>
          <div className="truncate text-xs text-muted-foreground">{row.borrowNo || `ZZ-${row.borrowId}`}</div>
        </div>
      ),
    },
    {
      key: 'purpose',
      title: '借用事由',
      render: (row) => <div className="line-clamp-1 text-xs text-foreground">{row.purpose || '-'}</div>,
    },
    {
      key: 'applicant',
      title: '借用人',
      width: 130,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.applicantName || '-'}</div>
          <div className="text-muted-foreground">{row.deptName || '-'}</div>
        </div>
      ),
    },
    {
      key: 'time',
      title: '计划借用 / 应还',
      width: 175,
      render: (row) => (
        <div className="text-xs tabular-nums text-muted-foreground">
          <div>借用：{row.plannedBorrowTime || '-'}</div>
          <div>应还：{row.expectedReturnTime || '-'}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const meta = getStatusMeta(row.status);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 240,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => setDrawerTarget({ kind: 'licenseBorrow', item: row })}>
            <IconEye className="size-3.5" stroke={1.75} />
          </Button>
          {canEditOrSubmit(row.status) ? (
            <>
              <Button size="xs" variant="ghost" onClick={() => openLicenseBorrowForm(row)}>
                <IconEdit className="size-3.5" stroke={1.75} />
              </Button>
              <Button
                size="xs"
                variant="outline"
                onClick={() =>
                  executeWithToast(() => oaSealLicenseApi.submitLicenseBorrow(row.borrowId), '已提交证照借用审批')
                }
              >
                <IconSend className="size-3.5" stroke={1.75} />
                提交
              </Button>
            </>
          ) : null}
          {canConfirmBorrow(row.status) ? (
            <Button
              size="xs"
              variant="outline"
              onClick={() =>
                openRemarkDialog({
                  title: '确认证照借出',
                  description: `${row.licenseName || ''}（${row.borrowNo || row.borrowId}）`,
                  confirmText: '确认借出',
                  onConfirm: async (remark) => {
                    await oaSealLicenseApi.confirmLicenseBorrow(row.borrowId, remark);
                    toast.success('已确认证照借出');
                  },
                })
              }
            >
              <IconCheck className="size-3.5" stroke={1.75} />
              借出
            </Button>
          ) : null}
          {canConfirmReturn(row.status) ? (
            <>
              <Button
                size="xs"
                variant="outline"
                onClick={() =>
                  openRemarkDialog({
                    title: '确认证照归还',
                    description: `${row.licenseName || ''}（${row.borrowNo || row.borrowId}）`,
                    confirmText: '确认归还',
                    onConfirm: async (remark) => {
                      await oaSealLicenseApi.confirmLicenseReturn(row.borrowId, remark);
                      toast.success('已确认证照归还');
                    },
                  })
                }
              >
                <IconArrowBackUp className="size-3.5" stroke={1.75} />
                归还
              </Button>
              <Button
                size="xs"
                variant="ghost"
                onClick={() =>
                  openRemarkDialog({
                    title: '催还证照',
                    description: `向 ${row.applicantName || '借用人'} 发送证照归还提醒`,
                    confirmText: '发送提醒',
                    onConfirm: async (remark) => {
                      await oaSealLicenseApi.remindLicenseBorrow(row.borrowId, remark);
                      toast.success('催还提醒已发送');
                    },
                  })
                }
              >
                <IconBell className="size-3.5" stroke={1.75} />
              </Button>
            </>
          ) : null}
          {canCancel(row.status) ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                executeWithToast(() => oaSealLicenseApi.cancelLicenseBorrow(row.borrowId), '已取消证照借用单')
              }
            >
              <IconBan className="size-3.5" stroke={1.75} />
            </Button>
          ) : null}
          {canDeleteDraft(row.status) ? (
            <Button
              size="xs"
              variant="ghost"
              onClick={() =>
                executeWithToast(() => oaSealLicenseApi.deleteLicenseBorrows([row.borrowId]), '证照借用单已删除')
              }
            >
              <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
            </Button>
          ) : null}
        </div>
      ),
    },
  ];

  // 列定义：印章台账
  const sealColumns: DataTableColumn<OaSealVO>[] = [
    {
      key: 'sealName',
      title: '印章名称 / 编号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.sealName}</div>
          <div className="truncate text-xs text-muted-foreground">{row.sealNo || `SEAL-${row.sealId}`}</div>
        </div>
      ),
    },
    {
      key: 'sealType',
      title: '印章类型',
      width: 120,
      render: (row) => {
        const key = (row.sealType || '').toUpperCase();
        return <Badge tone="neutral">{SEAL_TYPE_LABELS[key] || row.sealType || '-'}</Badge>;
      },
    },
    {
      key: 'custodian',
      title: '保管人 / 存放位置',
      width: 180,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.custodianName || '-'}</div>
          <div className="text-muted-foreground">{row.storageLocation || '-'}</div>
        </div>
      ),
    },
    {
      key: 'expiryDate',
      title: '有效期至',
      width: 120,
      render: (row) => <span className="text-xs tabular-nums text-muted-foreground">{row.expiryDate || '长期'}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, ASSET_STATUS_META);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 180,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => openSealForm(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            size="xs"
            variant="outline"
            onClick={() =>
              openRemarkDialog({
                title: '发送印章到期提醒',
                description: `提醒保管人关注「${row.sealName}」有效期`,
                confirmText: '发送提醒',
                onConfirm: async (remark) => {
                  await oaSealLicenseApi.remindSealExpiry(row.sealId, remark);
                  toast.success('到期提醒已发送');
                },
              })
            }
          >
            <IconBell className="size-3.5" stroke={1.75} />
            到期提醒
          </Button>
          <Button
            size="xs"
            variant="ghost"
            onClick={() => executeWithToast(() => oaSealLicenseApi.deleteSeals([row.sealId]), '印章台账已删除')}
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  // 列定义：证照台账
  const licenseColumns: DataTableColumn<OaLicenseVO>[] = [
    {
      key: 'licenseName',
      title: '证照名称 / 编号',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.licenseName}</div>
          <div className="truncate text-xs text-muted-foreground">{row.licenseNo || `LIC-${row.licenseId}`}</div>
        </div>
      ),
    },
    {
      key: 'licenseType',
      title: '证照类型',
      width: 120,
      render: (row) => {
        const key = (row.licenseType || '').toUpperCase();
        return <Badge tone="neutral">{LICENSE_TYPE_LABELS[key] || row.licenseType || '-'}</Badge>;
      },
    },
    {
      key: 'custodian',
      title: '保管人 / 存放位置',
      width: 180,
      render: (row) => (
        <div className="text-xs">
          <div className="text-foreground">{row.custodianName || '-'}</div>
          <div className="text-muted-foreground">{row.storageLocation || '-'}</div>
        </div>
      ),
    },
    {
      key: 'expiryDate',
      title: '有效期至',
      width: 120,
      render: (row) => <span className="text-xs tabular-nums text-muted-foreground">{row.expiryDate || '长期'}</span>,
    },
    {
      key: 'status',
      title: '状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, ASSET_STATUS_META);
        return <Badge tone={toBadgeTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 180,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1" onClick={(e) => e.stopPropagation()}>
          <Button size="xs" variant="ghost" onClick={() => openLicenseForm(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            size="xs"
            variant="outline"
            onClick={() =>
              openRemarkDialog({
                title: '发送证照到期提醒',
                description: `提醒保管人关注「${row.licenseName}」年审或有效期`,
                confirmText: '发送提醒',
                onConfirm: async (remark) => {
                  await oaSealLicenseApi.remindLicenseExpiry(row.licenseId, remark);
                  toast.success('到期提醒已发送');
                },
              })
            }
          >
            <IconBell className="size-3.5" stroke={1.75} />
            到期提醒
          </Button>
          <Button
            size="xs"
            variant="ghost"
            onClick={() =>
              executeWithToast(() => oaSealLicenseApi.deleteLicenses([row.licenseId]), '证照台账已删除')
            }
          >
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const kpiItems = [
    { label: '待交接', value: summary?.pendingHandoverCount ?? 0, tone: 'info' as const },
    { label: '借出中', value: summary?.borrowedCount ?? 0, tone: 'warning' as const },
    { label: '已逾期', value: summary?.overdueCount ?? 0, tone: 'danger' as const },
    { label: '即将到期', value: summary?.expiringCount ?? 0, tone: 'purple' as const },
    { label: '印章借出', value: summary?.sealBorrowedCount ?? 0, tone: 'neutral' as const },
    { label: '证照借出', value: summary?.licenseBorrowedCount ?? 0, tone: 'neutral' as const },
  ];

  const handlePrimaryAction = () => {
    if (tab === 'licenseBorrows') {
      openLicenseBorrowForm();
      return;
    }
    if (tab === 'seals') {
      openSealForm();
      return;
    }
    if (tab === 'licenses') {
      openLicenseForm();
      return;
    }
    openSealAppForm();
  };

  const primaryActionLabel =
    tab === 'licenseBorrows'
      ? '新增证照借用'
      : tab === 'seals'
        ? '新增印章'
        : tab === 'licenses'
          ? '新增证照'
          : '发起用印申请';

  return (
    <div className="flex min-h-0 flex-1 flex-col bg-background">
      <PageHeader
        title="印章与证照中心"
        badge={
          <Badge tone={(summary?.overdueCount ?? 0) > 0 ? 'danger' : 'info'}>
            逾期 {summary?.overdueCount ?? 0}
          </Badge>
        }
        actions={
          <>
            <Button size="sm" variant="outline" onClick={() => openLicenseBorrowForm()}>
              <IconCertificate className="size-3.5" stroke={1.75} />
              证照借用
            </Button>
            <Button size="sm" onClick={handlePrimaryAction}>
              <IconPlus className="size-3.5" stroke={1.75} />
              {primaryActionLabel}
            </Button>
            <Button size="sm" variant="outline" onClick={invalidateAll}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-64">
                <IconSearch
                  className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  value={keyword}
                  onChange={(e) => {
                    setKeyword(e.target.value);
                    setPageNum(1);
                  }}
                  placeholder="搜索单号、印章/证照名称、申请人…"
                  className="pl-8"
                />
              </div>
              <Select
                value={statusFilter}
                onValueChange={(v) => {
                  setStatusFilter(String(v ?? 'ALL'));
                  setPageNum(1);
                }}
              >
                <SelectTrigger className="w-36">
                  <SelectValue placeholder="全部状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ALL">全部状态</SelectItem>
                  <SelectItem value="DRAFT">草稿</SelectItem>
                  <SelectItem value="APPROVING">审批中</SelectItem>
                  <SelectItem value="APPROVED">已通过</SelectItem>
                  <SelectItem value="BORROWED">借出中</SelectItem>
                  <SelectItem value="OVERDUE">已逾期</SelectItem>
                  <SelectItem value="RETURNED">已归还</SelectItem>
                  <SelectItem value="AVAILABLE">在库可用</SelectItem>
                  <SelectItem value="CANCELLED">已取消</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="flex items-center gap-1.5 text-xs text-muted-foreground">
              <IconShieldCheck className="size-3.5" stroke={1.75} />
              <span>统一借还交接与有效期预警台账</span>
            </div>
          </div>
        }
      />

      {/* 顶部紧凑 KPI 条 */}
      <div className="grid shrink-0 grid-cols-2 gap-2 border-b border-border bg-muted/30 px-4 py-2.5 sm:grid-cols-3 lg:grid-cols-6">
        {kpiItems.map((kpi) => (
          <Card key={kpi.label} className="bg-card">
            <CardContent className="flex items-center justify-between px-3 py-2">
              <span className="text-xs text-muted-foreground">{kpi.label}</span>
              <Badge tone={kpi.tone} size="md">
                {kpi.value}
              </Badge>
            </CardContent>
          </Card>
        ))}
      </div>

      <Tabs
        value={tab}
        onValueChange={(v) => {
          setTab(String(v) as CenterTab);
          setPageNum(1);
        }}
        className="flex min-h-0 flex-1 flex-col"
      >
        <TabsList>
          {canManageLedger ? <TabsTrigger value="overview">借还总览</TabsTrigger> : null}
          <TabsTrigger value="sealApps">用印申请</TabsTrigger>
          <TabsTrigger value="licenseBorrows">证照借用</TabsTrigger>
          {canManageLedger ? <TabsTrigger value="seals">印章台账</TabsTrigger> : null}
          {canManageLedger ? <TabsTrigger value="licenses">证照台账</TabsTrigger> : null}
        </TabsList>

        <TabsContent value="overview" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={overviewColumns}
            data={overviewRows}
            rowKey={(row) => row.rowKey}
            loading={summaryQuery.isLoading}
            emptyTitle="暂无待交接或借出记录"
            emptyDescription="所有审批通过待领用及借出中的印章、证照将汇总显示于此"
            onRowClick={(row) => {
              if (row.bizType === 'SEAL') {
                const found = sealAppsQuery.data?.items.find((i) => i.applicationId === row.bizId);
                setDrawerTarget({
                  kind: 'sealApp',
                  item: found ?? {
                    applicationId: row.bizId,
                    applicationNo: row.code,
                    sealName: row.assetName,
                    applicantName: row.applicantName,
                    deptName: row.deptName,
                    expectedReturnTime: row.expectedReturnTime,
                    actualBorrowTime: row.actualBorrowTime,
                    status: row.status,
                  },
                });
              } else {
                const found = licenseBorrowsQuery.data?.items.find((i) => i.borrowId === row.bizId);
                setDrawerTarget({
                  kind: 'licenseBorrow',
                  item: found ?? {
                    borrowId: row.bizId,
                    borrowNo: row.code,
                    licenseName: row.assetName,
                    applicantName: row.applicantName,
                    deptName: row.deptName,
                    expectedReturnTime: row.expectedReturnTime,
                    actualBorrowTime: row.actualBorrowTime,
                    status: row.status,
                  },
                });
              }
            }}
          />
        </TabsContent>

        <TabsContent value="sealApps" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={sealAppColumns}
            data={sealAppsQuery.data?.items ?? []}
            rowKey={(row) => row.applicationId}
            loading={sealAppsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={sealAppsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setDrawerTarget({ kind: 'sealApp', item: row })}
            emptyTitle="暂无用印申请"
            emptyDescription="点击右上角发起用印申请，审批通过后可在此完成借还交接"
          />
        </TabsContent>

        <TabsContent value="licenseBorrows" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={licenseBorrowColumns}
            data={licenseBorrowsQuery.data?.items ?? []}
            rowKey={(row) => row.borrowId}
            loading={licenseBorrowsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={licenseBorrowsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setDrawerTarget({ kind: 'licenseBorrow', item: row })}
            emptyTitle="暂无证照借用记录"
            emptyDescription="支持提交营业执照、资质证书等借用单与逾期催还"
          />
        </TabsContent>

        <TabsContent value="seals" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={sealColumns}
            data={sealsQuery.data?.items ?? []}
            rowKey={(row) => row.sealId}
            loading={sealsQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={sealsQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setDrawerTarget({ kind: 'seal', item: row })}
            emptyTitle="暂无印章台账"
            emptyDescription="维护企业公章、合同章、财务章的保管人与有效期信息"
          />
        </TabsContent>

        <TabsContent value="licenses" className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            className="min-h-0 flex-1"
            columns={licenseColumns}
            data={licensesQuery.data?.items ?? []}
            rowKey={(row) => row.licenseId}
            loading={licensesQuery.isLoading}
            pageNum={pageNum}
            pageSize={pageSize}
            total={licensesQuery.data?.total ?? 0}
            onPageChange={setPageNum}
            onPageSizeChange={(size) => {
              setPageSize(size);
              setPageNum(1);
            }}
            onRowClick={(row) => setDrawerTarget({ kind: 'license', item: row })}
            emptyTitle="暂无证照台账"
            emptyDescription="维护营业执照、开户许可证、行业资质证书等台账信息"
          />
        </TabsContent>
      </Tabs>

      {/* 详情抽屉 */}
      <DetailDrawer
        open={Boolean(drawerTarget)}
        onOpenChange={(open) => {
          if (!open) setDrawerTarget(null);
        }}
        approvalInstanceId={
          drawerTarget?.kind === 'sealApp' || drawerTarget?.kind === 'licenseBorrow'
            ? drawerTarget.item.instanceId
            : undefined
        }
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'seal'] })}
        title={
          drawerTarget?.kind === 'sealApp'
            ? drawerTarget.item.documentName || '用印申请详情'
            : drawerTarget?.kind === 'licenseBorrow'
              ? drawerTarget.item.licenseName || '证照借用详情'
              : drawerTarget?.kind === 'seal'
                ? drawerTarget.item.sealName
                : drawerTarget?.kind === 'license'
                  ? drawerTarget.item.licenseName
                  : '详情'
        }
        description={
          drawerTarget?.kind === 'sealApp'
            ? drawerTarget.item.applicationNo || `申请ID #${drawerTarget.item.applicationId}`
            : drawerTarget?.kind === 'licenseBorrow'
              ? drawerTarget.item.borrowNo || `借用ID #${drawerTarget.item.borrowId}`
              : drawerTarget?.kind === 'seal'
                ? drawerTarget.item.sealNo || `印章ID #${drawerTarget.item.sealId}`
                : drawerTarget?.kind === 'license'
                  ? drawerTarget.item.licenseNo || `证照ID #${drawerTarget.item.licenseId}`
                  : undefined
        }
        headerExtra={
          drawerTarget ? (
            <Badge
              tone={toBadgeTone(
                getStatusMeta(
                  drawerTarget.item.status,
                  drawerTarget.kind === 'seal' || drawerTarget.kind === 'license' ? ASSET_STATUS_META : undefined,
                ).tone,
              )}
              dot
            >
              {
                getStatusMeta(
                  drawerTarget.item.status,
                  drawerTarget.kind === 'seal' || drawerTarget.kind === 'license' ? ASSET_STATUS_META : undefined,
                ).label
              }
            </Badge>
          ) : null
        }
        footer={
          drawerTarget?.kind === 'sealApp' ? (
            <>
              {canEditOrSubmit(drawerTarget.item.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    executeWithToast(
                      () => oaSealLicenseApi.submitSealApp(drawerTarget.item.applicationId),
                      '已提交审批',
                      true,
                    )
                  }
                >
                  提交审批
                </Button>
              ) : null}
              {canConfirmBorrow(drawerTarget.item.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    openRemarkDialog({
                      title: '确认印章借出',
                      description: drawerTarget.item.sealName || '',
                      confirmText: '确认借出',
                      onConfirm: async (remark) => {
                        await oaSealLicenseApi.confirmSealBorrow(drawerTarget.item.applicationId, remark);
                        toast.success('借出已确认');
                        setDrawerTarget(null);
                      },
                    })
                  }
                >
                  确认借出
                </Button>
              ) : null}
              {canConfirmReturn(drawerTarget.item.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    openRemarkDialog({
                      title: '确认印章归还',
                      description: drawerTarget.item.sealName || '',
                      confirmText: '确认归还',
                      onConfirm: async (remark) => {
                        await oaSealLicenseApi.confirmSealReturn(drawerTarget.item.applicationId, remark);
                        toast.success('归还已确认');
                        setDrawerTarget(null);
                      },
                    })
                  }
                >
                  确认归还
                </Button>
              ) : null}
            </>
          ) : drawerTarget?.kind === 'licenseBorrow' ? (
            <>
              {canEditOrSubmit(drawerTarget.item.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    executeWithToast(
                      () => oaSealLicenseApi.submitLicenseBorrow(drawerTarget.item.borrowId),
                      '已提交审批',
                      true,
                    )
                  }
                >
                  提交审批
                </Button>
              ) : null}
              {canConfirmBorrow(drawerTarget.item.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    openRemarkDialog({
                      title: '确认证照借出',
                      description: drawerTarget.item.licenseName || '',
                      confirmText: '确认借出',
                      onConfirm: async (remark) => {
                        await oaSealLicenseApi.confirmLicenseBorrow(drawerTarget.item.borrowId, remark);
                        toast.success('借出已确认');
                        setDrawerTarget(null);
                      },
                    })
                  }
                >
                  确认借出
                </Button>
              ) : null}
              {canConfirmReturn(drawerTarget.item.status) ? (
                <Button
                  size="sm"
                  onClick={() =>
                    openRemarkDialog({
                      title: '确认证照归还',
                      description: drawerTarget.item.licenseName || '',
                      confirmText: '确认归还',
                      onConfirm: async (remark) => {
                        await oaSealLicenseApi.confirmLicenseReturn(drawerTarget.item.borrowId, remark);
                        toast.success('归还已确认');
                        setDrawerTarget(null);
                      },
                    })
                  }
                >
                  确认归还
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {drawerTarget?.kind === 'sealApp' ? (
          <div className="grid grid-cols-2 gap-3 text-xs">
            <DetailField label="申请印章" value={drawerTarget.item.sealName} />
            <DetailField
              label="用印方式"
              value={USE_MODE_LABELS[drawerTarget.item.useMode || ''] || drawerTarget.item.useMode}
            />
            <DetailField label="文件份数" value={String(drawerTarget.item.documentCount ?? 1)} />
            <DetailField label="流程实例" value={drawerTarget.item.instanceId} />
            <DetailField label="申请人" value={drawerTarget.item.applicantName} />
            <DetailField label="所属部门" value={drawerTarget.item.deptName} />
            <DetailField label="计划用印时间" value={drawerTarget.item.plannedUseTime} />
            <DetailField label="预计归还时间" value={drawerTarget.item.expectedReturnTime} />
            <DetailField label="实际借出时间" value={drawerTarget.item.actualBorrowTime} />
            <DetailField label="实际归还时间" value={drawerTarget.item.actualReturnTime} />
            <DetailField label="用印事由" value={drawerTarget.item.useReason} span2 />
            <DetailField label="备注" value={drawerTarget.item.remark} span2 />
          </div>
        ) : drawerTarget?.kind === 'licenseBorrow' ? (
          <div className="grid grid-cols-2 gap-3 text-xs">
            <DetailField label="借用证照" value={drawerTarget.item.licenseName} />
            <DetailField label="流程实例" value={drawerTarget.item.instanceId} />
            <DetailField label="申请人" value={drawerTarget.item.applicantName} />
            <DetailField label="所属部门" value={drawerTarget.item.deptName} />
            <DetailField label="计划借用时间" value={drawerTarget.item.plannedBorrowTime} />
            <DetailField label="预计归还时间" value={drawerTarget.item.expectedReturnTime} />
            <DetailField label="实际借出时间" value={drawerTarget.item.actualBorrowTime} />
            <DetailField label="实际归还时间" value={drawerTarget.item.actualReturnTime} />
            <DetailField label="借用事由" value={drawerTarget.item.purpose} span2 />
            <DetailField label="备注" value={drawerTarget.item.remark} span2 />
          </div>
        ) : drawerTarget?.kind === 'seal' ? (
          <div className="grid grid-cols-2 gap-3 text-xs">
            <DetailField label="印章编号" value={drawerTarget.item.sealNo} />
            <DetailField label="印章类型" value={drawerTarget.item.sealType} />
            <DetailField label="保管人" value={drawerTarget.item.custodianName} />
            <DetailField label="存放位置" value={drawerTarget.item.storageLocation} />
            <DetailField label="有效期至" value={drawerTarget.item.expiryDate || '长期'} />
            <DetailField label="备注" value={drawerTarget.item.remark} span2 />
          </div>
        ) : drawerTarget?.kind === 'license' ? (
          <div className="grid grid-cols-2 gap-3 text-xs">
            <DetailField label="证照编号" value={drawerTarget.item.licenseNo} />
            <DetailField label="证照类型" value={drawerTarget.item.licenseType} />
            <DetailField label="保管人" value={drawerTarget.item.custodianName} />
            <DetailField label="存放位置" value={drawerTarget.item.storageLocation} />
            <DetailField label="有效期至" value={drawerTarget.item.expiryDate || '长期'} />
            <DetailField label="备注" value={drawerTarget.item.remark} span2 />
          </div>
        ) : null}
      </DetailDrawer>

      {/* 用印申请弹窗 */}
      <Dialog open={sealAppDialogOpen} onOpenChange={setSealAppDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingSealApp ? '编辑用印申请' : '发起用印申请'}</DialogTitle>
            <DialogDescription>填写用印文件与时间安排，保存草稿后可提交进入审批流</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">选择印章 *</label>
              <Select
                value={sealAppForm.sealId}
                onValueChange={(v) => setSealAppForm((prev) => ({ ...prev, sealId: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="请选择印章" />
                </SelectTrigger>
                <SelectContent>
                  {(availableSealsQuery.data ?? []).map((seal) => (
                    <SelectItem key={seal.sealId} value={String(seal.sealId)}>
                      {seal.sealName} {seal.sealNo ? `(${seal.sealNo})` : ''}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">用印方式</label>
              <Select
                value={sealAppForm.useMode}
                onValueChange={(v) => setSealAppForm((prev) => ({ ...prev, useMode: String(v ?? 'ON_SITE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择用印方式" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ON_SITE">现场用印</SelectItem>
                  <SelectItem value="BORROW_OUT">外借用印</SelectItem>
                  <SelectItem value="ELECTRONIC">电子签章</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">文件名称 *</label>
              <Input
                value={sealAppForm.documentName}
                onChange={(e) => setSealAppForm((prev) => ({ ...prev, documentName: e.target.value }))}
                placeholder="例如：年度框架采购合同"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">文件份数</label>
              <Input
                type="number"
                min={1}
                value={sealAppForm.documentCount}
                onChange={(e) => setSealAppForm((prev) => ({ ...prev, documentCount: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">计划用印时间</label>
              <Input
                type="datetime-local"
                value={sealAppForm.plannedUseTime}
                onChange={(e) => setSealAppForm((prev) => ({ ...prev, plannedUseTime: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">预计归还时间（外借时填写）</label>
              <Input
                type="datetime-local"
                value={sealAppForm.expectedReturnTime}
                onChange={(e) => setSealAppForm((prev) => ({ ...prev, expectedReturnTime: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">用印事由</label>
              <Textarea
                value={sealAppForm.useReason}
                onChange={(e) => setSealAppForm((prev) => ({ ...prev, useReason: e.target.value }))}
                placeholder="说明用印背景与对方单位"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Input
                value={sealAppForm.remark}
                onChange={(e) => setSealAppForm((prev) => ({ ...prev, remark: e.target.value }))}
                placeholder="选填"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSealAppDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveSealApp} disabled={runActionMutation.isPending}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 证照借用弹窗 */}
      <Dialog open={licenseBorrowDialogOpen} onOpenChange={setLicenseBorrowDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingLicenseBorrow ? '编辑证照借用单' : '新增证照借用'}</DialogTitle>
            <DialogDescription>选择需借用的原件证照及预计归还时间</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">选择证照 *</label>
              <Select
                value={licenseBorrowForm.licenseId}
                onValueChange={(v) => setLicenseBorrowForm((prev) => ({ ...prev, licenseId: String(v ?? '') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="请选择可用证照" />
                </SelectTrigger>
                <SelectContent>
                  {(availableLicensesQuery.data ?? []).map((lic) => (
                    <SelectItem key={lic.licenseId} value={String(lic.licenseId)}>
                      {lic.licenseName} {lic.licenseNo ? `(${lic.licenseNo})` : ''}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">计划借用时间</label>
              <Input
                type="datetime-local"
                value={licenseBorrowForm.plannedBorrowTime}
                onChange={(e) => setLicenseBorrowForm((prev) => ({ ...prev, plannedBorrowTime: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">预计归还时间</label>
              <Input
                type="datetime-local"
                value={licenseBorrowForm.expectedReturnTime}
                onChange={(e) => setLicenseBorrowForm((prev) => ({ ...prev, expectedReturnTime: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">借用事由 *</label>
              <Textarea
                value={licenseBorrowForm.purpose}
                onChange={(e) => setLicenseBorrowForm((prev) => ({ ...prev, purpose: e.target.value }))}
                placeholder="例如：银行开户变更 / 项目投标现场核验"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Input
                value={licenseBorrowForm.remark}
                onChange={(e) => setLicenseBorrowForm((prev) => ({ ...prev, remark: e.target.value }))}
                placeholder="选填"
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setLicenseBorrowDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveLicenseBorrow} disabled={runActionMutation.isPending}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 印章台账弹窗 */}
      <Dialog open={sealDialogOpen} onOpenChange={setSealDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingSeal ? '编辑印章台账' : '新增印章台账'}</DialogTitle>
            <DialogDescription>维护印章编码、保管人与有效期</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">印章编号</label>
              <Input
                value={sealForm.sealNo}
                onChange={(e) => setSealForm((prev) => ({ ...prev, sealNo: e.target.value }))}
                placeholder="例如：SEAL-001"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">印章名称 *</label>
              <Input
                value={sealForm.sealName}
                onChange={(e) => setSealForm((prev) => ({ ...prev, sealName: e.target.value }))}
                placeholder="例如：公司公章"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">印章类型</label>
              <Select
                value={sealForm.sealType}
                onValueChange={(v) => setSealForm((prev) => ({ ...prev, sealType: String(v ?? 'OFFICIAL') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择类型" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="OFFICIAL">公章</SelectItem>
                  <SelectItem value="CONTRACT">合同专用章</SelectItem>
                  <SelectItem value="FINANCE">财务专用章</SelectItem>
                  <SelectItem value="LEGAL">法人章</SelectItem>
                  <SelectItem value="HR">人事专用章</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">状态</label>
              <Select
                value={sealForm.status}
                onValueChange={(v) => setSealForm((prev) => ({ ...prev, status: String(v ?? 'AVAILABLE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="AVAILABLE">在库可用</SelectItem>
                  <SelectItem value="BORROWED">已借出</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">保管人</label>
              <Input
                value={sealForm.custodianName}
                onChange={(e) => setSealForm((prev) => ({ ...prev, custodianName: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">存放位置</label>
              <Input
                value={sealForm.storageLocation}
                onChange={(e) => setSealForm((prev) => ({ ...prev, storageLocation: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">有效期至</label>
              <Input
                type="date"
                value={sealForm.expiryDate}
                onChange={(e) => setSealForm((prev) => ({ ...prev, expiryDate: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Textarea
                value={sealForm.remark}
                onChange={(e) => setSealForm((prev) => ({ ...prev, remark: e.target.value }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSealDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveSeal} disabled={runActionMutation.isPending}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 证照台账弹窗 */}
      <Dialog open={licenseDialogOpen} onOpenChange={setLicenseDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editingLicense ? '编辑证照台账' : '新增证照台账'}</DialogTitle>
            <DialogDescription>维护证照编号、保管人与年审有效期</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">证照编号</label>
              <Input
                value={licenseForm.licenseNo}
                onChange={(e) => setLicenseForm((prev) => ({ ...prev, licenseNo: e.target.value }))}
                placeholder="例如：LIC-001"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">证照名称 *</label>
              <Input
                value={licenseForm.licenseName}
                onChange={(e) => setLicenseForm((prev) => ({ ...prev, licenseName: e.target.value }))}
                placeholder="例如：营业执照正本"
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">证照类型</label>
              <Select
                value={licenseForm.licenseType}
                onValueChange={(v) => setLicenseForm((prev) => ({ ...prev, licenseType: String(v ?? 'BUSINESS') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择类型" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="BUSINESS">营业执照</SelectItem>
                  <SelectItem value="BANK">银行开户许可</SelectItem>
                  <SelectItem value="QUALIFICATION">行业资质证书</SelectItem>
                  <SelectItem value="TAX">税务登记证</SelectItem>
                  <SelectItem value="OTHER">其他证照</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">状态</label>
              <Select
                value={licenseForm.status}
                onValueChange={(v) => setLicenseForm((prev) => ({ ...prev, status: String(v ?? 'AVAILABLE') }))}
              >
                <SelectTrigger>
                  <SelectValue placeholder="选择状态" />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="AVAILABLE">在库可用</SelectItem>
                  <SelectItem value="BORROWED">已借出</SelectItem>
                  <SelectItem value="DISABLED">停用</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">保管人</label>
              <Input
                value={licenseForm.custodianName}
                onChange={(e) => setLicenseForm((prev) => ({ ...prev, custodianName: e.target.value }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">存放位置</label>
              <Input
                value={licenseForm.storageLocation}
                onChange={(e) => setLicenseForm((prev) => ({ ...prev, storageLocation: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">有效期至</label>
              <Input
                type="date"
                value={licenseForm.expiryDate}
                onChange={(e) => setLicenseForm((prev) => ({ ...prev, expiryDate: e.target.value }))}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-xs font-medium text-muted-foreground">备注</label>
              <Textarea
                value={licenseForm.remark}
                onChange={(e) => setLicenseForm((prev) => ({ ...prev, remark: e.target.value }))}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setLicenseDialogOpen(false)}>
              取消
            </Button>
            <Button onClick={handleSaveLicense} disabled={runActionMutation.isPending}>
              保存
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 通用备注操作确认弹窗（借出/归还/催还/到期提醒） */}
      <Dialog
        open={Boolean(remarkAction)}
        onOpenChange={(open) => {
          if (!open) setRemarkAction(null);
        }}
      >
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{remarkAction?.title}</DialogTitle>
            {remarkAction?.description ? (
              <DialogDescription>{remarkAction.description}</DialogDescription>
            ) : null}
          </DialogHeader>
          <div className="space-y-1 px-5 py-4">
            <label className="text-xs font-medium text-muted-foreground">说明 / 备注</label>
            <Textarea
              value={remarkText}
              onChange={(e) => setRemarkText(e.target.value)}
              placeholder={remarkAction?.placeholder || '可输入交接或提醒说明（选填）'}
            />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRemarkAction(null)}>
              取消
            </Button>
            <Button
              disabled={runActionMutation.isPending}
              onClick={() => {
                if (!remarkAction) return;
                runActionMutation.mutate(
                  async () => {
                    await remarkAction.onConfirm(remarkText.trim());
                  },
                  {
                    onSuccess: () => {
                      setRemarkAction(null);
                    },
                  },
                );
              }}
            >
              {remarkAction?.confirmText || '确认'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

function DetailField({
  label,
  value,
  span2 = false,
}: {
  label: string;
  value?: string | number | null;
  span2?: boolean;
}) {
  return (
    <div className={cn('rounded-[6px] border border-border bg-muted/30 p-2.5', span2 && 'col-span-2')}>
      <div className="text-[11px] text-muted-foreground">{label}</div>
      <div className="mt-1 whitespace-pre-wrap break-words text-xs font-medium text-foreground">
        {value !== null && value !== undefined && String(value).trim() !== '' ? String(value) : '-'}
      </div>
    </div>
  );
}

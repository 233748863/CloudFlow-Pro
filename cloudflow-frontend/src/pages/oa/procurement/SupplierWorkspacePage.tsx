import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconAward,
  IconBuildingStore,
  IconCertificate,
  IconEdit,
  IconGavel,
  IconMail,
  IconPhone,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconShieldExclamation,
  IconTrash,
  IconUser,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { SensitiveRevealText } from '@/components/ui/sensitive-reveal';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';
import { getStatusMeta, type StatusMeta } from '@/services/oa/common';
import { SUPPLIER_CATEGORY_LABELS, labelOf } from '@/lib/enum-labels';
import { oaProcurementApi, type SupplierVO } from '@/services/oa/procurement';

const SUPPLIER_STATUS_META: Record<string, StatusMeta> = {
  ACTIVE: { label: '合格启用', tone: 'success' },
  CANDIDATE: { label: '潜在准入', tone: 'info' },
  PENDING: { label: '待审核', tone: 'warning' },
  FROZEN: { label: '已冻结', tone: 'warning' },
  SUSPENDED: { label: '已暂停', tone: 'warning' },
  BLACKLISTED: { label: '黑名单', tone: 'danger' },
  TERMINATED: { label: '已清退', tone: 'neutral' },
};

const CREDIT_LEVEL_LABELS: Record<string, { label: string; tone: BadgeTone }> = {
  A: { label: 'A 级（优选）', tone: 'success' },
  B: { label: 'B 级（良好）', tone: 'info' },
  C: { label: 'C 级（观察）', tone: 'warning' },
  D: { label: 'D 级（风险）', tone: 'danger' },
};

const DECISION_TYPE_LABELS: Record<string, string> = {
  ADMIT: '准入批准',
  CREDIT_ADJUST: '信用评级调整',
  SUSPEND: '暂停合作',
  BLACKLIST: '列入黑名单',
  UNBLACKLIST: '解除黑名单',
  TERMINATE: '清退淘汰',
};

function mapTone(tone: string): BadgeTone {
  if (tone === 'brand') return 'purple';
  if (
    tone === 'info' ||
    tone === 'success' ||
    tone === 'warning' ||
    tone === 'danger' ||
    tone === 'purple'
  ) {
    return tone;
  }
  return 'neutral';
}

function pickStr(record: Record<string, unknown>, keys: string[], fallback = '-'): string {
  for (const key of keys) {
    const val = record[key];
    if (val !== null && val !== undefined && String(val).trim() !== '') {
      return String(val);
    }
  }
  return fallback;
}

interface SupplierFormState {
  supplierId?: number;
  supplierCode: string;
  supplierName: string;
  category: string;
  contactName: string;
  contactPhone: string;
  contactEmail: string;
  creditLevel: string;
  status: string;
  remark: string;
  version?: number;
}

const EMPTY_SUPPLIER_FORM: SupplierFormState = {
  supplierCode: '',
  supplierName: '',
  category: '',
  contactName: '',
  contactPhone: '',
  contactEmail: '',
  creditLevel: 'B',
  status: 'ACTIVE',
  remark: '',
};

interface DecisionFormState {
  decisionType: string;
  targetCreditLevel: string;
  reason: string;
  remark: string;
}

export default function SupplierWorkspacePage() {
  const queryClient = useQueryClient();

  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('');
  const [creditFilter, setCreditFilter] = React.useState('');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize, setPageSize] = React.useState(20);

  const [drawerSupplierId, setDrawerSupplierId] = React.useState<number | null>(null);
  const [drawerTab, setDrawerTab] = React.useState('qualifications');

  const [formOpen, setFormOpen] = React.useState(false);
  const [formState, setFormState] = React.useState<SupplierFormState>(EMPTY_SUPPLIER_FORM);
  const [deleteTarget, setDeleteTarget] = React.useState<SupplierVO | null>(null);

  const [decisionOpen, setDecisionOpen] = React.useState(false);
  const [decisionForm, setDecisionForm] = React.useState<DecisionFormState>({
    decisionType: 'CREDIT_ADJUST',
    targetCreditLevel: 'A',
    reason: '',
    remark: '',
  });

  const categoriesQuery = useQuery({
    queryKey: ['oa', 'supplier', 'categories'],
    queryFn: () => oaProcurementApi.listSupplierCategories(),
    staleTime: 60_000,
  });

  const categoryNameMap = React.useMemo(() => {
    const map = new Map<number, string>();
    for (const c of categoriesQuery.data ?? []) {
      if (c?.categoryId && c?.categoryName) {
        map.set(c.categoryId, c.categoryName);
      }
    }
    return map;
  }, [categoriesQuery.data]);

  const resolveCategoryLabel = (row: SupplierVO): string => {
    if (row.category) return labelOf(row.category, SUPPLIER_CATEGORY_LABELS, row.category);
    if (row.categoryId && categoryNameMap.has(row.categoryId)) {
      return categoryNameMap.get(row.categoryId) || '-';
    }
    return '-';
  };

  // Queries
  const listQuery = useQuery({
    queryKey: ['oa', 'supplier', 'list', keyword, statusFilter, creditFilter, pageNum, pageSize],
    queryFn: () =>
      oaProcurementApi.listSuppliers({
        supplierName: keyword.trim() || undefined,
        keyword: keyword.trim() || undefined,
        status: statusFilter || undefined,
        creditLevel: creditFilter || undefined,
        pageNum,
        pageSize,
      }),
  });

  const drawerQuery = useQuery({
    queryKey: ['oa', 'supplier', 'drawer', drawerSupplierId],
    queryFn: () => oaProcurementApi.getSupplierDrawer(drawerSupplierId!),
    enabled: drawerSupplierId !== null,
  });

  // Mutations
  const saveMutation = useMutation({
    mutationFn: async (form: SupplierFormState) => {
      const payload: Partial<SupplierVO> = {
        supplierId: form.supplierId,
        supplierCode: form.supplierCode.trim() || undefined,
        supplierName: form.supplierName.trim(),
        category: form.category.trim() || undefined,
        contactName: form.contactName.trim() || undefined,
        contactPhone: form.contactPhone.trim() || undefined,
        contactEmail: form.contactEmail.trim() || undefined,
        creditLevel: form.creditLevel || 'B',
        status: form.status || 'ACTIVE',
        remark: form.remark.trim() || undefined,
        version: form.version,
      };
      if (form.supplierId) {
        return oaProcurementApi.updateSupplier(payload);
      }
      return oaProcurementApi.createSupplier(payload);
    },
    onSuccess: () => {
      toast.success(formState.supplierId ? '供应商信息已更新' : '供应商创建成功');
      setFormOpen(false);
      queryClient.invalidateQueries({ queryKey: ['oa', 'supplier', 'list'] });
      if (drawerSupplierId) {
        queryClient.invalidateQueries({ queryKey: ['oa', 'supplier', 'drawer', drawerSupplierId] });
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存供应商失败')),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => oaProcurementApi.deleteSuppliers([id]),
    onSuccess: () => {
      toast.success('供应商已删除');
      if (deleteTarget && drawerSupplierId === deleteTarget.supplierId) {
        setDrawerSupplierId(null);
      }
      setDeleteTarget(null);
      queryClient.invalidateQueries({ queryKey: ['oa', 'supplier', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除供应商失败')),
  });

  const decisionMutation = useMutation({
    mutationFn: () => {
      if (!drawerSupplierId) throw new Error('未选中供应商');
      return oaProcurementApi.createSupplierDecision(drawerSupplierId, {
        decisionType: decisionForm.decisionType,
        targetCreditLevel: decisionForm.targetCreditLevel || undefined,
        reason: decisionForm.reason.trim(),
        remark: decisionForm.remark.trim() || undefined,
      });
    },
    onSuccess: () => {
      toast.success('治理决策已提交');
      setDecisionOpen(false);
      setDecisionForm({
        decisionType: 'CREDIT_ADJUST',
        targetCreditLevel: 'A',
        reason: '',
        remark: '',
      });
      queryClient.invalidateQueries({ queryKey: ['oa', 'supplier', 'drawer', drawerSupplierId] });
      queryClient.invalidateQueries({ queryKey: ['oa', 'supplier', 'list'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交治理决策失败')),
  });

  const openCreate = () => {
    setFormState(EMPTY_SUPPLIER_FORM);
    setFormOpen(true);
  };

  const openEdit = (supplier: SupplierVO) => {
    setFormState({
      supplierId: supplier.supplierId,
      supplierCode: supplier.supplierCode ?? '',
      supplierName: supplier.supplierName ?? '',
      category: supplier.category ?? '',
      contactName: supplier.contactName ?? '',
      contactPhone: supplier.contactPhone ?? '',
      contactEmail: supplier.contactEmail ?? '',
      creditLevel: supplier.creditLevel ?? 'B',
      status: supplier.status ?? 'ACTIVE',
      remark: supplier.remark ?? '',
      version: supplier.version,
    });
    setFormOpen(true);
  };

  const columns: DataTableColumn<SupplierVO>[] = [
    {
      key: 'supplierName',
      title: '供应商名称 / 编码',
      render: (row) => (
        <div className="min-w-0">
          <div className="flex items-center gap-1.5">
            <span className="truncate font-medium text-foreground">{row.supplierName}</span>
            {row.blacklistFlag === 1 ? (
              <Badge tone="danger" icon={<IconShieldExclamation className="size-3" />}>
                黑名单
              </Badge>
            ) : null}
          </div>
          <div className="truncate text-[11px] text-muted-foreground">
            {row.supplierCode || `#${row.supplierId}`}
          </div>
        </div>
      ),
    },
    {
      key: 'category',
      title: '供应品类',
      width: 140,
      render: (row) => <span className="text-foreground">{resolveCategoryLabel(row)}</span>,
    },
    {
      key: 'contact',
      title: '联系人 / 电话',
      width: 195,
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate text-foreground">{row.contactName || '-'}</div>
          <div className="truncate text-[11px] tabular-nums text-muted-foreground">
            {row.contactPhone ? (
              <SensitiveRevealText
                masked={row.contactPhone}
                canReveal={Boolean(row.canViewPlaintext)}
                onReveal={async () => {
                  const data = await oaProcurementApi.getSupplierSensitive(row.supplierId);
                  return data.contactPhone;
                }}
              />
            ) : row.contactEmail ? (
              <SensitiveRevealText
                masked={row.contactEmail}
                canReveal={Boolean(row.canViewPlaintext)}
                onReveal={async () => {
                  const data = await oaProcurementApi.getSupplierSensitive(row.supplierId);
                  return data.contactEmail;
                }}
              />
            ) : (
              '-'
            )}
          </div>
        </div>
      ),
    },
    {
      key: 'creditLevel',
      title: '信用评级',
      width: 120,
      render: (row) => {
        const key = (row.creditLevel || '').toUpperCase();
        const meta = CREDIT_LEVEL_LABELS[key];
        return meta ? (
          <Badge tone={meta.tone}>{meta.label}</Badge>
        ) : (
          <Badge tone="neutral">{row.creditLevel || '未评级'}</Badge>
        );
      },
    },
    {
      key: 'status',
      title: '合作状态',
      width: 100,
      render: (row) => {
        const meta = getStatusMeta(row.status, SUPPLIER_STATUS_META);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (row) => (
        <div
          className="flex items-center justify-end gap-1"
          onClick={(e) => e.stopPropagation()}
        >
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            onClick={() => openEdit(row)}
            title="编辑供应商"
          >
            <IconEdit className="size-3.5" stroke={1.75} />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon-xs"
            className="text-destructive hover:text-destructive"
            onClick={() => setDeleteTarget(row)}
            title="删除供应商"
          >
            <IconTrash className="size-3.5" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const qualificationColumns: DataTableColumn<Record<string, unknown>>[] = [
    {
      key: 'name',
      title: '资质名称 / 类型',
      render: (row) => (
        <span className="font-medium text-foreground">
          {pickStr(row, ['qualificationName', 'certName', 'qualificationType', 'name'])}
        </span>
      ),
    },
    {
      key: 'certNo',
      title: '证书编号',
      render: (row) => (
        <span className="tabular-nums text-muted-foreground">
          {pickStr(row, ['certificateNo', 'certNo', 'licenseNo'])}
        </span>
      ),
    },
    {
      key: 'validTo',
      title: '有效期至',
      width: 120,
      render: (row) => (
        <span className="tabular-nums text-muted-foreground">
          {pickStr(row, ['expiryDate', 'validUntil', 'expireDate'])}
        </span>
      ),
    },
    {
      key: 'status',
      title: '核验状态',
      width: 96,
      render: (row) => {
        const raw = pickStr(row, ['verifyStatus', 'status'], '');
        const meta = getStatusMeta(raw);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
  ];

  const evaluationColumns: DataTableColumn<Record<string, unknown>>[] = [
    {
      key: 'period',
      title: '考核周期 / 名称',
      render: (row) => (
        <span className="font-medium text-foreground">
          {pickStr(row, ['periodName', 'evaluationPeriod', 'title', 'scorecardNo'])}
        </span>
      ),
    },
    {
      key: 'score',
      title: '综合得分',
      width: 90,
      align: 'right',
      render: (row) => (
        <span className="font-semibold tabular-nums text-primary">
          {pickStr(row, ['totalScore', 'score'])}
        </span>
      ),
    },
    {
      key: 'grade',
      title: '评定等级',
      width: 90,
      render: (row) => (
        <Badge tone="info">{pickStr(row, ['grade', 'creditLevel', 'level'])}</Badge>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const raw = pickStr(row, ['status'], '');
        const meta = getStatusMeta(raw);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
  ];

  const decisionColumns: DataTableColumn<Record<string, unknown>>[] = [
    {
      key: 'type',
      title: '决策类型',
      width: 120,
      render: (row) => {
        const code = pickStr(row, ['decisionType', 'type'], '');
        return <Badge tone="purple">{DECISION_TYPE_LABELS[code] ?? (code || '-')}</Badge>;
      },
    },
    {
      key: 'reason',
      title: '决策依据 / 原因',
      render: (row) => (
        <span className="text-foreground">
          {pickStr(row, ['reason', 'decisionReason', 'remark'])}
        </span>
      ),
    },
    {
      key: 'time',
      title: '提交时间',
      width: 140,
      render: (row) => (
        <span className="tabular-nums text-xs text-muted-foreground">
          {pickStr(row, ['createTime', 'decisionTime', 'effectiveDate'])}
        </span>
      ),
    },
    {
      key: 'status',
      title: '审批状态',
      width: 96,
      render: (row) => {
        const raw = pickStr(row, ['approvalStatus', 'status'], '');
        const meta = getStatusMeta(raw);
        return <Badge tone={mapTone(meta.tone)} dot>{meta.label}</Badge>;
      },
    },
  ];

  const drawerData = drawerQuery.data;
  const drawerSupplier = drawerData?.supplier;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="供应商档案与治理工作台"
        badge={<Badge tone="info" count={listQuery.data?.total ?? 0} max={9999} />}
        actions={
          <>
            <Button
              type="button"
              variant="outline"
              size="sm"
              onClick={() => queryClient.invalidateQueries({ queryKey: ['oa', 'supplier'] })}
            >
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button type="button" size="sm" onClick={openCreate}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建供应商
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-60">
                <IconSearch className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={keyword}
                  onChange={(e) => {
                    setKeyword(e.target.value);
                    setPageNum(1);
                  }}
                  placeholder="搜索供应商名称 / 编码 / 品类"
                  className="pl-8"
                />
              </div>

              <div className="w-36">
                <Select
                  value={statusFilter || '__ALL__'}
                  onValueChange={(v) => {
                    const next = String(v ?? '');
                    setStatusFilter(next === '__ALL__' ? '' : next);
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {statusFilter
                        ? getStatusMeta(statusFilter, SUPPLIER_STATUS_META).label
                        : '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部状态</SelectItem>
                    <SelectItem value="ACTIVE">合格启用</SelectItem>
                    <SelectItem value="CANDIDATE">潜在准入</SelectItem>
                    <SelectItem value="PENDING">待审核</SelectItem>
                    <SelectItem value="FROZEN">已冻结</SelectItem>
                    <SelectItem value="BLACKLISTED">黑名单</SelectItem>
                  </SelectContent>
                </Select>
              </div>

              <div className="w-36">
                <Select
                  value={creditFilter || '__ALL__'}
                  onValueChange={(v) => {
                    const next = String(v ?? '');
                    setCreditFilter(next === '__ALL__' ? '' : next);
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {creditFilter
                        ? CREDIT_LEVEL_LABELS[creditFilter]?.label ?? creditFilter
                        : '全部信用等级'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="__ALL__">全部信用等级</SelectItem>
                    <SelectItem value="A">A 级（优选）</SelectItem>
                    <SelectItem value="B">B 级（良好）</SelectItem>
                    <SelectItem value="C">C 级（观察）</SelectItem>
                    <SelectItem value="D">D 级（风险）</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>

            <div className="text-xs text-muted-foreground">
              点击行打开供应商 360° 治理抽屉
            </div>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-3">
        <DataTablePro
          className="min-h-0 flex-1"
          columns={columns}
          data={listQuery.data?.items ?? []}
          rowKey={(row) => row.supplierId}
          loading={listQuery.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={listQuery.data?.total ?? 0}
          onPageChange={setPageNum}
          onPageSizeChange={(size) => {
            setPageSize(size);
            setPageNum(1);
          }}
          activeRowKey={drawerSupplierId}
          onRowClick={(row) => {
            setDrawerSupplierId(row.supplierId);
            setDrawerTab('qualifications');
          }}
          emptyTitle="暂无供应商档案"
          emptyDescription="点击右上角新建供应商，建立准入与评价体系"
        />
      </div>

      {/* 供应商聚合详情抽屉 */}
      <DetailDrawer
        open={drawerSupplierId !== null}
        onOpenChange={(open) => {
          if (!open) setDrawerSupplierId(null);
        }}
        approvalInstanceId={(drawerSupplier as { instanceId?: string } | undefined)?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'supplier'] })}
        title={drawerSupplier?.supplierName || '供应商详情'}
        description={
          drawerSupplier
            ? `${drawerSupplier.supplierCode || `#${drawerSupplier.supplierId}`} · ${drawerSupplier.category || '综合品类'}`
            : '正在加载供应商治理档案...'
        }
        size="lg"
        headerExtra={
          drawerSupplier ? (
            <>
              <Badge
                tone={mapTone(getStatusMeta(drawerSupplier.status, SUPPLIER_STATUS_META).tone)}
                dot
              >
                {getStatusMeta(drawerSupplier.status, SUPPLIER_STATUS_META).label}
              </Badge>
              <Button
                type="button"
                size="xs"
                variant="outline"
                onClick={() => openEdit(drawerSupplier)}
              >
                <IconEdit className="size-3.5" stroke={1.75} />
                编辑
              </Button>
            </>
          ) : null
        }
        footer={
          drawerSupplier ? (
            <>
              <Button
                type="button"
                variant="outline"
                size="sm"
                onClick={() => setDrawerSupplierId(null)}
              >
                关闭
              </Button>
              <Button
                type="button"
                size="sm"
                onClick={() => setDecisionOpen(true)}
              >
                <IconGavel className="size-3.5" stroke={1.75} />
                新建治理决策
              </Button>
            </>
          ) : null
        }
      >
        {drawerQuery.isLoading ? (
          <div className="py-12 text-center text-xs text-muted-foreground">正在加载供应商档案...</div>
        ) : drawerSupplier ? (
          <div className="space-y-4">
            <Card>
              <CardContent className="grid grid-cols-2 gap-3 p-3.5 text-xs">
                <div className="flex items-center gap-2">
                  <IconBuildingStore className="size-4 text-muted-foreground" stroke={1.75} />
                  <span className="text-muted-foreground">供应品类：</span>
                  <span className="font-medium text-foreground">{resolveCategoryLabel(drawerSupplier)}</span>
                </div>
                <div className="flex items-center gap-2">
                  <IconAward className="size-4 text-muted-foreground" stroke={1.75} />
                  <span className="text-muted-foreground">信用等级：</span>
                  <Badge
                    tone={
                      CREDIT_LEVEL_LABELS[(drawerSupplier.creditLevel || '').toUpperCase()]?.tone ??
                      'neutral'
                    }
                  >
                    {CREDIT_LEVEL_LABELS[(drawerSupplier.creditLevel || '').toUpperCase()]?.label ??
                      (drawerSupplier.creditLevel || '未评级')}
                  </Badge>
                </div>
                <div className="flex items-center gap-2">
                  <IconUser className="size-4 text-muted-foreground" stroke={1.75} />
                  <span className="text-muted-foreground">联系人：</span>
                  <span className="font-medium text-foreground">{drawerSupplier.contactName || '-'}</span>
                </div>
                <div className="flex items-center gap-2">
                  <IconPhone className="size-4 text-muted-foreground" stroke={1.75} />
                  <span className="text-muted-foreground">联系电话：</span>
                  <span className="font-medium tabular-nums text-foreground">
                    {drawerSupplier.contactPhone ? (
                      <SensitiveRevealText
                        masked={drawerSupplier.contactPhone}
                        canReveal={Boolean(drawerSupplier.canViewPlaintext)}
                        onReveal={async () => {
                          const data = await oaProcurementApi.getSupplierSensitive(drawerSupplier.supplierId);
                          return data.contactPhone;
                        }}
                      />
                    ) : (
                      '-'
                    )}
                  </span>
                </div>
                <div className="col-span-2 flex items-center gap-2">
                  <IconMail className="size-4 text-muted-foreground" stroke={1.75} />
                  <span className="text-muted-foreground">联系邮箱：</span>
                  <span className="text-foreground">
                    {drawerSupplier.contactEmail ? (
                      <SensitiveRevealText
                        masked={drawerSupplier.contactEmail}
                        canReveal={Boolean(drawerSupplier.canViewPlaintext)}
                        onReveal={async () => {
                          const data = await oaProcurementApi.getSupplierSensitive(drawerSupplier.supplierId);
                          return data.contactEmail;
                        }}
                      />
                    ) : (
                      '-'
                    )}
                  </span>
                </div>
                {drawerSupplier.remark ? (
                  <div className="col-span-2 rounded-[6px] bg-muted/30 px-2.5 py-2 text-muted-foreground">
                    备注：{drawerSupplier.remark}
                  </div>
                ) : null}
              </CardContent>
            </Card>

            <Tabs value={drawerTab} onValueChange={(v) => setDrawerTab(String(v))}>
              <TabsList className="px-0">
                <TabsTrigger value="qualifications">
                  <IconCertificate className="size-3.5" stroke={1.75} />
                  资质证照 ({drawerData?.qualifications?.length ?? 0})
                </TabsTrigger>
                <TabsTrigger value="evaluations">
                  <IconAward className="size-3.5" stroke={1.75} />
                  绩效评估 ({drawerData?.evaluations?.length ?? 0})
                </TabsTrigger>
                <TabsTrigger value="decisions">
                  <IconGavel className="size-3.5" stroke={1.75} />
                  治理决策 ({drawerData?.decisions?.length ?? 0})
                </TabsTrigger>
              </TabsList>

              <TabsContent value="qualifications" className="pt-3">
                <DataTablePro
                  columns={qualificationColumns}
                  data={drawerData?.qualifications ?? []}
                  rowKey={(_, idx) => idx}
                  emptyTitle="暂无资质档案"
                  emptyDescription="尚未录入营业执照或行业资质证照"
                />
              </TabsContent>

              <TabsContent value="evaluations" className="pt-3">
                <DataTablePro
                  columns={evaluationColumns}
                  data={drawerData?.evaluations ?? []}
                  rowKey={(_, idx) => idx}
                  emptyTitle="暂无绩效评分"
                  emptyDescription="尚未生成供应商周期绩效考核记录"
                />
              </TabsContent>

              <TabsContent value="decisions" className="pt-3">
                <DataTablePro
                  columns={decisionColumns}
                  data={drawerData?.decisions ?? []}
                  rowKey={(_, idx) => idx}
                  emptyTitle="暂无治理决策"
                  emptyDescription="可点击右下角发起评级调整、冻结或黑名单治理审批"
                />
              </TabsContent>
            </Tabs>
          </div>
        ) : (
          <div className="py-12 text-center text-xs text-muted-foreground">未获取到供应商详情</div>
        )}
      </DetailDrawer>

      {/* 新建 / 编辑供应商 Dialog */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>{formState.supplierId ? '编辑供应商档案' : '新建供应商档案'}</DialogTitle>
            <DialogDescription>维护供应商基础信息、联系方式与合作信用评级。</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">供应商名称 *</label>
              <Input
                value={formState.supplierName}
                onChange={(e) => setFormState((p) => ({ ...p, supplierName: e.target.value }))}
                placeholder="输入企业全称"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">供应商编码</label>
              <Input
                value={formState.supplierCode}
                onChange={(e) => setFormState((p) => ({ ...p, supplierCode: e.target.value }))}
                placeholder="留空自动生成"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">主营品类</label>
              <Input
                value={formState.category}
                onChange={(e) => setFormState((p) => ({ ...p, category: e.target.value }))}
                placeholder="如：IT硬件 / 办公耗材 / 咨询服务"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">信用等级</label>
              <Select
                value={formState.creditLevel}
                onValueChange={(v) => setFormState((p) => ({ ...p, creditLevel: String(v ?? 'B') }))}
              >
                <SelectTrigger>
                  <SelectValue>
                    {CREDIT_LEVEL_LABELS[formState.creditLevel]?.label ?? formState.creditLevel}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="A">A 级（优选）</SelectItem>
                  <SelectItem value="B">B 级（良好）</SelectItem>
                  <SelectItem value="C">C 级（观察）</SelectItem>
                  <SelectItem value="D">D 级（风险）</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">合作状态</label>
              <Select
                value={formState.status}
                onValueChange={(v) => setFormState((p) => ({ ...p, status: String(v ?? 'ACTIVE') }))}
              >
                <SelectTrigger>
                  <SelectValue>{getStatusMeta(formState.status, SUPPLIER_STATUS_META).label}</SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ACTIVE">合格启用</SelectItem>
                  <SelectItem value="CANDIDATE">潜在准入</SelectItem>
                  <SelectItem value="PENDING">待审核</SelectItem>
                  <SelectItem value="FROZEN">已冻结</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">联系人</label>
              <Input
                value={formState.contactName}
                onChange={(e) => setFormState((p) => ({ ...p, contactName: e.target.value }))}
                placeholder="业务对接人姓名"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">联系电话</label>
              <Input
                value={formState.contactPhone}
                onChange={(e) => setFormState((p) => ({ ...p, contactPhone: e.target.value }))}
                placeholder="手机号或座机"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">联系邮箱</label>
              <Input
                value={formState.contactEmail}
                onChange={(e) => setFormState((p) => ({ ...p, contactEmail: e.target.value }))}
                placeholder="用于接收询价单与定标通知"
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">备注</label>
              <Textarea
                value={formState.remark}
                onChange={(e) => setFormState((p) => ({ ...p, remark: e.target.value }))}
                placeholder="填写开票资质、账期约定或其他备注"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setFormOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!formState.supplierName.trim() || saveMutation.isPending}
              onClick={() => saveMutation.mutate(formState)}
            >
              {saveMutation.isPending ? '保存中...' : '保存'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新建治理决策 Dialog */}
      <Dialog open={decisionOpen} onOpenChange={setDecisionOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>新建供应商治理决策</DialogTitle>
            <DialogDescription>
              针对「{drawerSupplier?.supplierName}」提交准入、评级调整或风险处置决策。
            </DialogDescription>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">决策类型 *</label>
              <Select
                value={decisionForm.decisionType}
                onValueChange={(v) =>
                  setDecisionForm((p) => ({ ...p, decisionType: String(v ?? 'CREDIT_ADJUST') }))
                }
              >
                <SelectTrigger>
                  <SelectValue>
                    {DECISION_TYPE_LABELS[decisionForm.decisionType] ?? decisionForm.decisionType}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="ADMIT">准入批准</SelectItem>
                  <SelectItem value="CREDIT_ADJUST">信用评级调整</SelectItem>
                  <SelectItem value="SUSPEND">暂停合作</SelectItem>
                  <SelectItem value="BLACKLIST">列入黑名单</SelectItem>
                  <SelectItem value="UNBLACKLIST">解除黑名单</SelectItem>
                  <SelectItem value="TERMINATE">清退淘汰</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {decisionForm.decisionType === 'CREDIT_ADJUST' ? (
              <div className="space-y-1">
                <label className="font-medium text-foreground">目标信用等级</label>
                <Select
                  value={decisionForm.targetCreditLevel}
                  onValueChange={(v) =>
                    setDecisionForm((p) => ({ ...p, targetCreditLevel: String(v ?? 'B') }))
                  }
                >
                  <SelectTrigger>
                    <SelectValue>
                      {CREDIT_LEVEL_LABELS[decisionForm.targetCreditLevel]?.label ??
                        decisionForm.targetCreditLevel}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="A">A 级（优选）</SelectItem>
                    <SelectItem value="B">B 级（良好）</SelectItem>
                    <SelectItem value="C">C 级（观察）</SelectItem>
                    <SelectItem value="D">D 级（风险）</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="font-medium text-foreground">决策依据 / 理由 *</label>
              <Textarea
                value={decisionForm.reason}
                onChange={(e) => setDecisionForm((p) => ({ ...p, reason: e.target.value }))}
                placeholder="请说明评估结论、履约异常或合规核查依据"
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">补充备注</label>
              <Input
                value={decisionForm.remark}
                onChange={(e) => setDecisionForm((p) => ({ ...p, remark: e.target.value }))}
                placeholder="选填"
              />
            </div>
          </div>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setDecisionOpen(false)}>
              取消
            </Button>
            <Button
              type="button"
              size="sm"
              disabled={!decisionForm.reason.trim() || decisionMutation.isPending}
              onClick={() => decisionMutation.mutate()}
            >
              {decisionMutation.isPending ? '提交中...' : '提交治理审批'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 删除确认 Dialog */}
      <Dialog
        open={deleteTarget !== null}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>确认删除供应商</DialogTitle>
            <DialogDescription>
              即将删除供应商「{deleteTarget?.supplierName}」，删除后不可恢复。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button type="button" variant="outline" size="sm" onClick={() => setDeleteTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              size="sm"
              disabled={deleteMutation.isPending}
              onClick={() => {
                if (deleteTarget) deleteMutation.mutate(deleteTarget.supplierId);
              }}
            >
              {deleteMutation.isPending ? '删除中...' : '确认删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

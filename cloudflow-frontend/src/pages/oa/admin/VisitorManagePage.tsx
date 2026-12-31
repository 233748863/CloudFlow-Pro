import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBan,
  IconCheck,
  IconCopy,
  IconEdit,
  IconExternalLink,
  IconLogin,
  IconLogout,
  IconPlus,
  IconQrcode,
  IconRefresh,
  IconSearch,
  IconTrash,
  IconUserCheck,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { SensitiveRevealText } from '@/components/ui/sensitive-reveal';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';
import { copyToClipboard } from '@/utils/clipboard';
import { getStatusMeta, type BadgeTone as OaBadgeTone, type StatusMeta } from '@/services/oa/common';
import { oaVisitorApi, type VisitorVO } from '@/services/oa/admin';

const VISITOR_STATUS_META: Record<string, StatusMeta> = {
  PENDING: { label: '待确认', tone: 'warning' },
  APPROVING: { label: '审批中', tone: 'info' },
  CONFIRMED: { label: '已确认', tone: 'info' },
  ARRIVED: { label: '已签到在访', tone: 'brand' },
  COMPLETED: { label: '已签退', tone: 'success' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
};

const VISITOR_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部状态' },
  { value: 'PENDING', label: '待确认' },
  { value: 'APPROVING', label: '审批中' },
  { value: 'CONFIRMED', label: '已确认' },
  { value: 'ARRIVED', label: '已签到在访' },
  { value: 'COMPLETED', label: '已签退' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'CANCELLED', label: '已取消' },
];

function toUiTone(tone: OaBadgeTone): BadgeTone {
  return tone === 'brand' ? 'purple' : tone;
}

function pad2(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

function todayString(): string {
  const d = new Date();
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

function toDatetimeLocal(value?: string): string {
  if (!value) return '';
  return value.replace(' ', 'T').slice(0, 16);
}

function fromDatetimeLocal(value: string): string {
  if (!value) return '';
  const normalized = value.replace('T', ' ');
  return normalized.length === 16 ? `${normalized}:00` : normalized;
}

type VisitorLooseRecord = VisitorVO & {
  hostName?: string;
  hostDept?: string;
  visitReason?: string;
  visitDate?: string;
  visitTimeStart?: string;
  visitTimeEnd?: string;
  actualArrive?: string;
  actualLeave?: string;
  idCard?: string;
};

function readVisitor(row: VisitorVO) {
  const r = row as VisitorLooseRecord;
  const expectedArrive =
    r.expectedArriveTime ||
    (r.visitDate ? `${r.visitDate} ${r.visitTimeStart || '09:00'}`.trim() : '');
  const expectedLeave =
    r.expectedLeaveTime ||
    (r.visitDate && r.visitTimeEnd ? `${r.visitDate} ${r.visitTimeEnd}`.trim() : '');
  return {
    hostUserName: r.hostUserName || r.hostName || '',
    hostDeptName: r.hostDeptName || r.hostDept || '',
    visitPurpose: r.visitPurpose || r.visitReason || '',
    idCardNo: r.idCardNo || r.idCard || '',
    expectedArriveTime: expectedArrive,
    expectedLeaveTime: expectedLeave,
    actualArriveTime: r.actualArriveTime || r.actualArrive || '',
    actualLeaveTime: r.actualLeaveTime || r.actualLeave || '',
  };
}

interface VisitorFormState {
  visitorId?: number;
  visitorName: string;
  visitorPhone: string;
  visitorCompany: string;
  idCardNo: string;
  hostUserName: string;
  hostDeptName: string;
  visitPurpose: string;
  expectedArriveTime: string;
  expectedLeaveTime: string;
  remark: string;
}

export default function VisitorManagePage() {
  const queryClient = useQueryClient();

  const [keywordInput, setKeywordInput] = React.useState('');
  const [keyword, setKeyword] = React.useState('');
  const [statusFilter, setStatusFilter] = React.useState('ALL');
  const [pageNum, setPageNum] = React.useState(1);
  const [pageSize] = React.useState(15);

  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setKeyword(keywordInput.trim());
      setPageNum(1);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [keywordInput]);

  const listQuery = useQuery({
    queryKey: ['oa', 'visitor', 'list', keyword, statusFilter, pageNum, pageSize],
    queryFn: () =>
      oaVisitorApi.list({
        visitorName: keyword || undefined,
        status: statusFilter === 'ALL' ? undefined : statusFilter,
        pageNum,
        pageSize,
      }),
    placeholderData: (prev) => prev,
  });

  const rows: VisitorVO[] = listQuery.data?.items ?? [];

  const kpi = React.useMemo(() => {
    let pending = 0;
    let confirmed = 0;
    let arrived = 0;
    let completed = 0;
    for (const row of rows) {
      const s = (row.status || '').toUpperCase();
      if (s === 'PENDING' || s === 'APPROVING') pending += 1;
      else if (s === 'CONFIRMED') confirmed += 1;
      else if (s === 'ARRIVED') arrived += 1;
      else if (s === 'COMPLETED') completed += 1;
    }
    return { pending, confirmed, arrived, completed };
  }, [rows]);

  // 详情抽屉
  const [selectedVisitor, setSelectedVisitor] = React.useState<VisitorVO | null>(null);
  const [qrLoadError, setQrLoadError] = React.useState(false);

  React.useEffect(() => {
    setQrLoadError(false);
  }, [selectedVisitor?.visitorId]);

  const detailQuery = useQuery({
    queryKey: ['oa', 'visitor', 'detail', selectedVisitor?.visitorId],
    queryFn: () => oaVisitorApi.getInfo(selectedVisitor!.visitorId),
    enabled: Boolean(selectedVisitor?.visitorId),
  });

  const activeVisitor = detailQuery.data ?? selectedVisitor;

  // 新增/编辑弹窗
  const [dialogOpen, setDialogOpen] = React.useState(false);
  const [form, setForm] = React.useState<VisitorFormState>({
    visitorName: '',
    visitorPhone: '',
    visitorCompany: '',
    idCardNo: '',
    hostUserName: '',
    hostDeptName: '',
    visitPurpose: '',
    expectedArriveTime: `${todayString()}T09:30`,
    expectedLeaveTime: `${todayString()}T11:30`,
    remark: '',
  });

  const openCreateDialog = () => {
    const today = todayString();
    setForm({
      visitorName: '',
      visitorPhone: '',
      visitorCompany: '',
      idCardNo: '',
      hostUserName: '',
      hostDeptName: '',
      visitPurpose: '',
      expectedArriveTime: `${today}T09:30`,
      expectedLeaveTime: `${today}T11:30`,
      remark: '',
    });
    setDialogOpen(true);
  };

  const openEditDialog = (row: VisitorVO) => {
    const ext = readVisitor(row);
    setForm({
      visitorId: row.visitorId,
      visitorName: row.visitorName || '',
      visitorPhone: row.visitorPhone || '',
      visitorCompany: row.visitorCompany || '',
      idCardNo: ext.idCardNo,
      hostUserName: ext.hostUserName,
      hostDeptName: ext.hostDeptName,
      visitPurpose: ext.visitPurpose,
      expectedArriveTime: toDatetimeLocal(ext.expectedArriveTime),
      expectedLeaveTime: toDatetimeLocal(ext.expectedLeaveTime),
      remark: row.remark || '',
    });
    setDialogOpen(true);
  };

  const saveMutation = useMutation({
    mutationFn: () => {
      if (!form.visitorName.trim()) throw new Error('请输入访客姓名');
      const arrive = form.expectedArriveTime ? fromDatetimeLocal(form.expectedArriveTime) : undefined;
      const leave = form.expectedLeaveTime ? fromDatetimeLocal(form.expectedLeaveTime) : undefined;
      const payload: Partial<VisitorVO> = {
        visitorId: form.visitorId,
        visitorName: form.visitorName.trim(),
        visitorPhone: form.visitorPhone.trim() || undefined,
        visitorCompany: form.visitorCompany.trim() || undefined,
        idCardNo: form.idCardNo.trim() || undefined,
        hostUserName: form.hostUserName.trim() || undefined,
        hostDeptName: form.hostDeptName.trim() || undefined,
        visitPurpose: form.visitPurpose.trim() || undefined,
        expectedArriveTime: arrive,
        expectedLeaveTime: leave,
        remark: form.remark.trim() || undefined,
      };
      return form.visitorId ? oaVisitorApi.update(payload) : oaVisitorApi.create(payload);
    },
    onSuccess: () => {
      toast.success(form.visitorId ? '访客信息已更新' : '访客预约已创建');
      setDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存访客预约失败')),
  });

  const confirmMutation = useMutation({
    mutationFn: (id: number) => oaVisitorApi.confirm(id),
    onSuccess: () => {
      toast.success('访客预约已确认');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '确认预约失败')),
  });

  const checkInMutation = useMutation({
    mutationFn: (id: number) => oaVisitorApi.checkIn(id),
    onSuccess: () => {
      toast.success('访客已办理签到');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '办理签到失败')),
  });

  const checkOutMutation = useMutation({
    mutationFn: (id: number) => oaVisitorApi.checkOut(id),
    onSuccess: () => {
      toast.success('访客已办理签退');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '办理签退失败')),
  });

  const cancelMutation = useMutation({
    mutationFn: (id: number) => oaVisitorApi.cancel(id),
    onSuccess: () => {
      toast.success('访客预约已取消');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消预约失败')),
  });

  const [deleteTarget, setDeleteTarget] = React.useState<VisitorVO | null>(null);
  const deleteMutation = useMutation({
    mutationFn: (id: number) => oaVisitorApi.remove([id]),
    onSuccess: () => {
      toast.success('访客记录已删除');
      setDeleteTarget(null);
      setSelectedVisitor(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除访客记录失败')),
  });

  const handleCopyPassCode = async (passCode?: string) => {
    if (!passCode) return;
    const ok = await copyToClipboard(passCode);
    if (ok) {
      toast.success('通行码已复制');
    } else {
      toast.error('复制通行码失败');
    }
  };

  const handleRefresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] });
  };

  const columns: DataTableColumn<VisitorVO>[] = [
    {
      key: 'visitor',
      title: '访客信息',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.visitorName}</div>
          <div className="mt-0.5 flex items-center gap-1 text-xs text-muted-foreground">
            <span className="truncate">{row.visitorCompany || '个人来访'}</span>
            {row.visitorPhone ? (
              <>
                <span>·</span>
                <SensitiveRevealText
                  masked={row.visitorPhone}
                  canReveal={Boolean(row.canViewPlaintext)}
                  onReveal={async () => {
                    const data = await oaVisitorApi.getSensitive(row.visitorId);
                    return data.visitorPhone;
                  }}
                />
              </>
            ) : null}
          </div>
        </div>
      ),
    },
    {
      key: 'host',
      title: '被访人 / 部门',
      width: 165,
      render: (row) => {
        const ext = readVisitor(row);
        return (
          <div className="min-w-0 text-xs">
            <div className="truncate font-medium text-foreground">{ext.hostUserName || '-'}</div>
            <div className="truncate text-muted-foreground">{ext.hostDeptName || '-'}</div>
          </div>
        );
      },
    },
    {
      key: 'expectedTime',
      title: '预计来访时间',
      width: 190,
      render: (row) => {
        const ext = readVisitor(row);
        return (
          <div className="text-xs tabular-nums text-foreground">
            <div>{ext.expectedArriveTime?.slice(0, 16) || '-'}</div>
            {ext.expectedLeaveTime ? (
              <div className="text-muted-foreground">
                至 {ext.expectedLeaveTime.slice(0, 16)}
              </div>
            ) : null}
          </div>
        );
      },
    },
    {
      key: 'passCode',
      title: '通行码',
      width: 135,
      render: (row) =>
        row.passCode ? (
          <span className="inline-flex items-center gap-1 rounded-[5px] bg-muted/60 px-2 py-0.5 font-mono text-xs font-medium text-foreground">
            <IconQrcode className="size-3.5 text-primary" stroke={1.75} />
            {row.passCode}
          </span>
        ) : (
          <span className="text-xs text-muted-foreground">待生成</span>
        ),
    },
    {
      key: 'status',
      title: '状态',
      width: 108,
      render: (row) => {
        const st = getStatusMeta(row.status || 'PENDING', VISITOR_STATUS_META);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 260,
      align: 'right',
      render: (row) => {
        const st = (row.status || 'PENDING').toUpperCase();
        const isPending = st === 'PENDING';
        const isConfirmed = st === 'CONFIRMED';
        const isArrived = st === 'ARRIVED';
        const canCancel = isPending || isConfirmed;
        const canEdit = isPending || isConfirmed;
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="xs" onClick={() => setSelectedVisitor(row)}>
              通行码
            </Button>
            {canEdit ? (
              <Button variant="ghost" size="xs" onClick={() => openEditDialog(row)}>
                编辑
              </Button>
            ) : null}
            {isPending ? (
              <Button
                variant="outline"
                size="xs"
                disabled={confirmMutation.isPending}
                onClick={() => confirmMutation.mutate(row.visitorId)}
              >
                确认
              </Button>
            ) : null}
            {isConfirmed ? (
              <Button
                variant="outline"
                size="xs"
                disabled={checkInMutation.isPending}
                onClick={() => checkInMutation.mutate(row.visitorId)}
              >
                签到
              </Button>
            ) : null}
            {isArrived ? (
              <Button
                variant="outline"
                size="xs"
                disabled={checkOutMutation.isPending}
                onClick={() => checkOutMutation.mutate(row.visitorId)}
              >
                签退
              </Button>
            ) : null}
            {canCancel ? (
              <Button
                variant="ghost"
                size="xs"
                className="text-destructive hover:text-destructive"
                disabled={cancelMutation.isPending}
                onClick={() => cancelMutation.mutate(row.visitorId)}
              >
                取消
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const activeExt = activeVisitor ? readVisitor(activeVisitor) : null;
  const activeStatus = (activeVisitor?.status || '').toUpperCase();

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="访客管理"
        badge={<Badge tone="info">{listQuery.data?.total ?? 0} 条预约</Badge>}
        actions={
          <>
            <Button variant="outline" size="sm" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={openCreateDialog}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建预约
            </Button>
          </>
        }
        filterBar={
          <div className="flex w-full flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <div className="relative w-64">
                <IconSearch
                  className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                  stroke={1.75}
                />
                <Input
                  placeholder="搜索访客姓名..."
                  value={keywordInput}
                  onChange={(e) => setKeywordInput(e.target.value)}
                  className="pl-8"
                />
              </div>

              <div className="w-36">
                <Select
                  value={statusFilter}
                  onValueChange={(v) => {
                    setStatusFilter(String(v ?? 'ALL'));
                    setPageNum(1);
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>
                      {VISITOR_STATUS_OPTIONS.find((o) => o.value === statusFilter)?.label ??
                        '全部状态'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {VISITOR_STATUS_OPTIONS.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              {keywordInput || statusFilter !== 'ALL' ? (
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => {
                    setKeywordInput('');
                    setStatusFilter('ALL');
                    setPageNum(1);
                  }}
                >
                  重置
                </Button>
              ) : null}
            </div>

            <div className="flex flex-wrap items-center gap-2 text-xs">
              <Badge tone="warning">待处理 {kpi.pending}</Badge>
              <Badge tone="info">已确认 {kpi.confirmed}</Badge>
              <Badge tone="purple">在访中 {kpi.arrived}</Badge>
              <Badge tone="success">已签退 {kpi.completed}</Badge>
            </div>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col p-4">
        <DataTablePro
          columns={columns}
          data={rows}
          rowKey={(row) => row.visitorId}
          loading={listQuery.isLoading}
          pageNum={pageNum}
          pageSize={pageSize}
          total={listQuery.data?.total ?? 0}
          onPageChange={setPageNum}
          onRowClick={(row) => setSelectedVisitor(row)}
          activeRowKey={selectedVisitor?.visitorId ?? null}
          emptyTitle="暂无访客预约记录"
          emptyDescription="点击右上角“新建预约”为来访客人登记通行码"
          className="min-h-0 flex-1"
        />
      </div>

      {/* ==================== 访客通行详情与二维码抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedVisitor)}
        onOpenChange={(open) => {
          if (!open) setSelectedVisitor(null);
        }}
        approvalInstanceId={activeVisitor?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'visitor'] })}
        title={activeVisitor?.visitorName || '访客详情'}
        description={activeVisitor?.visitorCompany || '访客通行档案'}
        size="md"
        headerExtra={
          activeVisitor ? (
            <Badge
              tone={toUiTone(
                getStatusMeta(activeVisitor.status || 'PENDING', VISITOR_STATUS_META).tone,
              )}
              dot
            >
              {getStatusMeta(activeVisitor.status || 'PENDING', VISITOR_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          activeVisitor ? (
            <div className="flex w-full flex-wrap items-center justify-between gap-2">
              <Button
                variant="ghost"
                size="sm"
                className="text-destructive hover:text-destructive"
                onClick={() => setDeleteTarget(activeVisitor)}
              >
                <IconTrash className="size-3.5" stroke={1.75} />
                删除
              </Button>
              <div className="flex flex-wrap items-center gap-2">
                {activeStatus === 'PENDING' || activeStatus === 'CONFIRMED' ? (
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      const target = activeVisitor;
                      setSelectedVisitor(null);
                      openEditDialog(target);
                    }}
                  >
                    <IconEdit className="size-3.5" stroke={1.75} />
                    编辑
                  </Button>
                ) : null}
                {activeStatus === 'PENDING' ? (
                  <Button
                    size="sm"
                    disabled={confirmMutation.isPending}
                    onClick={() => confirmMutation.mutate(activeVisitor.visitorId)}
                  >
                    <IconCheck className="size-3.5" stroke={1.75} />
                    确认预约
                  </Button>
                ) : null}
                {activeStatus === 'CONFIRMED' ? (
                  <Button
                    size="sm"
                    disabled={checkInMutation.isPending}
                    onClick={() => checkInMutation.mutate(activeVisitor.visitorId)}
                  >
                    <IconLogin className="size-3.5" stroke={1.75} />
                    办理签到
                  </Button>
                ) : null}
                {activeStatus === 'ARRIVED' ? (
                  <Button
                    size="sm"
                    disabled={checkOutMutation.isPending}
                    onClick={() => checkOutMutation.mutate(activeVisitor.visitorId)}
                  >
                    <IconLogout className="size-3.5" stroke={1.75} />
                    办理签退
                  </Button>
                ) : null}
                {activeStatus === 'PENDING' || activeStatus === 'CONFIRMED' ? (
                  <Button
                    variant="destructive"
                    size="sm"
                    disabled={cancelMutation.isPending}
                    onClick={() => cancelMutation.mutate(activeVisitor.visitorId)}
                  >
                    <IconBan className="size-3.5" stroke={1.75} />
                    取消预约
                  </Button>
                ) : null}
              </div>
            </div>
          ) : null
        }
      >
        {activeVisitor && activeExt ? (
          <div className="space-y-4 text-xs">
            {/* 通行证与二维码卡片 */}
            <Card>
              <CardHeader>
                <div className="flex items-center gap-1.5">
                  <IconQrcode className="size-4 text-primary" stroke={1.75} />
                  <CardTitle>电子通行证</CardTitle>
                </div>
                {activeVisitor.passCode ? (
                  <Button
                    variant="ghost"
                    size="xs"
                    onClick={() => void handleCopyPassCode(activeVisitor.passCode)}
                  >
                    <IconCopy className="size-3.5" stroke={1.75} />
                    复制通行码
                  </Button>
                ) : null}
              </CardHeader>
              <CardContent className="flex flex-col items-center gap-3 py-4">
                <div className="flex size-44 items-center justify-center overflow-hidden rounded-[8px] border border-border bg-card p-2">
                  {!qrLoadError ? (
                    <img
                      src={oaVisitorApi.qrCodeUrl(activeVisitor.visitorId)}
                      alt="访客通行二维码"
                      className="size-full object-contain"
                      onError={() => setQrLoadError(true)}
                    />
                  ) : (
                    <div className="flex flex-col items-center gap-1.5 text-center text-muted-foreground">
                      <IconQrcode className="size-8 opacity-50" stroke={1.5} />
                      <span>二维码暂不可用或未确认生成</span>
                    </div>
                  )}
                </div>

                <div className="flex items-center gap-2">
                  <span className="text-muted-foreground">通行码：</span>
                  <span className="rounded-[5px] bg-muted/60 px-2.5 py-1 font-mono text-sm font-semibold tracking-wider text-foreground">
                    {activeVisitor.passCode || '尚未生成'}
                  </span>
                </div>

                <a
                  href={oaVisitorApi.qrCodeUrl(activeVisitor.visitorId)}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 text-xs text-primary hover:underline"
                >
                  <IconExternalLink className="size-3.5" stroke={1.75} />
                  新窗口打开 / 保存通行二维码
                </a>
              </CardContent>
            </Card>

            {/* 访客与来访信息 */}
            <Card>
              <CardHeader>
                <div className="flex items-center gap-1.5">
                  <IconUserCheck className="size-4 text-primary" stroke={1.75} />
                  <CardTitle>来访档案</CardTitle>
                </div>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-3">
                <div>
                  <div className="text-muted-foreground">访客姓名</div>
                  <div className="mt-1 font-medium text-foreground">
                    {activeVisitor.visitorName}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">联系电话</div>
                  <div className="mt-1 font-mono font-medium text-foreground">
                    {activeVisitor.visitorPhone || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">所属单位</div>
                  <div className="mt-1 font-medium text-foreground">
                    {activeVisitor.visitorCompany || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">证件号码</div>
                  <div className="mt-1 font-mono font-medium text-foreground">
                    {activeExt.idCardNo || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">被访人</div>
                  <div className="mt-1 font-medium text-foreground">
                    {activeExt.hostUserName || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">被访部门</div>
                  <div className="mt-1 font-medium text-foreground">
                    {activeExt.hostDeptName || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">预计到达</div>
                  <div className="mt-1 tabular-nums text-foreground">
                    {activeExt.expectedArriveTime?.slice(0, 16) || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">预计离开</div>
                  <div className="mt-1 tabular-nums text-foreground">
                    {activeExt.expectedLeaveTime?.slice(0, 16) || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">实际签到</div>
                  <div className="mt-1 tabular-nums text-foreground">
                    {activeExt.actualArriveTime?.slice(0, 16) || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">实际签退</div>
                  <div className="mt-1 tabular-nums text-foreground">
                    {activeExt.actualLeaveTime?.slice(0, 16) || '-'}
                  </div>
                </div>
                <div className="col-span-2">
                  <div className="text-muted-foreground">来访事由</div>
                  <div className="mt-1 rounded-[6px] bg-muted/30 p-2 text-foreground">
                    {activeExt.visitPurpose || '暂无说明'}
                  </div>
                </div>
                {activeVisitor.remark ? (
                  <div className="col-span-2">
                    <div className="text-muted-foreground">备注</div>
                    <div className="mt-1 rounded-[6px] bg-muted/30 p-2 text-foreground">
                      {activeVisitor.remark}
                    </div>
                  </div>
                ) : null}
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>

      {/* ==================== 新增/编辑访客弹窗 ==================== */}
      <Dialog open={dialogOpen} onOpenChange={setDialogOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>{form.visitorId ? '编辑访客预约' : '新建访客预约'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="font-medium text-foreground">访客姓名 *</label>
              <Input
                placeholder="输入访客姓名"
                value={form.visitorName}
                onChange={(e) => setForm({ ...form, visitorName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">联系电话</label>
              <Input
                placeholder="138xxxxxxxx"
                value={form.visitorPhone}
                onChange={(e) => setForm({ ...form, visitorPhone: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">访客单位</label>
              <Input
                placeholder="来访公司 / 机构名称"
                value={form.visitorCompany}
                onChange={(e) => setForm({ ...form, visitorCompany: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">身份证号（选填）</label>
              <Input
                placeholder="用于前台核验"
                value={form.idCardNo}
                onChange={(e) => setForm({ ...form, idCardNo: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">被访人姓名</label>
              <Input
                placeholder="接待同事姓名"
                value={form.hostUserName}
                onChange={(e) => setForm({ ...form, hostUserName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">被访部门</label>
              <Input
                placeholder="接待所属部门"
                value={form.hostDeptName}
                onChange={(e) => setForm({ ...form, hostDeptName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">预计到达时间</label>
              <Input
                type="datetime-local"
                value={form.expectedArriveTime}
                onChange={(e) => setForm({ ...form, expectedArriveTime: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">预计离开时间</label>
              <Input
                type="datetime-local"
                value={form.expectedLeaveTime}
                onChange={(e) => setForm({ ...form, expectedLeaveTime: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">来访事由</label>
              <Input
                placeholder="例如：商务合作洽谈 / 项目现场实施"
                value={form.visitPurpose}
                onChange={(e) => setForm({ ...form, visitPurpose: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">备注</label>
              <Textarea
                rows={2}
                placeholder="车牌号、随行人数或特殊接待要求..."
                value={form.remark}
                onChange={(e) => setForm({ ...form, remark: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDialogOpen(false)}>
              取消
            </Button>
            <Button disabled={saveMutation.isPending} onClick={() => saveMutation.mutate()}>
              {form.visitorId ? '保存修改' : '创建预约'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 删除确认弹窗 ==================== */}
      <Dialog
        open={Boolean(deleteTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>删除访客记录</DialogTitle>
          </DialogHeader>
          <div className="px-5 py-4 text-xs text-muted-foreground">
            确认删除访客 <strong className="text-foreground">{deleteTarget?.visitorName}</strong>{' '}
            的预约记录？此操作不可撤销。
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDeleteTarget(null)}>
              取消
            </Button>
            <Button
              variant="destructive"
              disabled={deleteMutation.isPending}
              onClick={() => deleteTarget && deleteMutation.mutate(deleteTarget.visitorId)}
            >
              确认删除
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

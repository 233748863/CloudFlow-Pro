import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCheck,
  IconCreditCard,
  IconDownload,
  IconFileCertificate,
  IconFileText,
  IconMessageReport,
  IconPlus,
  IconRefresh,
  IconUsersGroup,
  IconWallet,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrEssApi } from '@/services/hr/ess';
import type {
  HrBankCardVO,
  HrCertificateRequestVO,
  HrFamilyMemberVO,
  HrGrievanceVO,
  HrSalarySlipVO,
} from '@/services/hr/types';
import { downloadBlob } from '@/utils/download';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

type DrawerKind = null | 'slips' | 'certificates' | 'cards' | 'family' | 'grievances';

export default function HrEssCenterPage() {
  const queryClient = useQueryClient();
  const [drawer, setDrawer] = useState<DrawerKind>(null);
  const [certDialogOpen, setCertDialogOpen] = useState(false);
  const [certForm, setCertForm] = useState({ certificateType: 'EMPLOYMENT', purpose: '' });
  const [grievanceDialogOpen, setGrievanceDialogOpen] = useState(false);
  const [grievanceForm, setGrievanceForm] = useState({ grievanceType: 'GENERAL', subject: '', description: '' });

  const overviewQuery = useQuery({
    queryKey: ['hr', 'ess', 'overview'],
    queryFn: () => hrEssApi.getOverview(),
    staleTime: 30_000,
  });

  const slipsQuery = useQuery({
    queryKey: ['hr', 'ess', 'slips'],
    queryFn: () => hrEssApi.listSalarySlips({ pageNum: 1, pageSize: 24 }),
    enabled: drawer === 'slips',
  });

  const certsQuery = useQuery({
    queryKey: ['hr', 'ess', 'certificates'],
    queryFn: () => hrEssApi.listCertificates({ pageNum: 1, pageSize: 50 }),
    enabled: drawer === 'certificates',
  });

  const cardsQuery = useQuery({
    queryKey: ['hr', 'ess', 'bank-cards'],
    queryFn: () => hrEssApi.listBankCards(),
    enabled: drawer === 'cards',
  });

  const familyQuery = useQuery({
    queryKey: ['hr', 'ess', 'family'],
    queryFn: () => hrEssApi.listFamilyMembers(),
    enabled: drawer === 'family',
  });

  const grievancesQuery = useQuery({
    queryKey: ['hr', 'ess', 'grievances'],
    queryFn: () => hrEssApi.listMyGrievances({ pageNum: 1, pageSize: 50 }),
    enabled: drawer === 'grievances',
  });

  const confirmSlipMutation = useMutation({
    mutationFn: (id: number) => hrEssApi.confirmSalarySlip(id),
    onSuccess: () => {
      toast.success('工资条已签收确认');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'ess'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '工资条确认失败')),
  });

  const submitCertMutation = useMutation({
    mutationFn: () => hrEssApi.submitCertificate({ certificateType: certForm.certificateType, purpose: certForm.purpose.trim() }),
    onSuccess: () => {
      toast.success('证明开具申请已提交审批');
      setCertDialogOpen(false);
      setCertForm({ certificateType: 'EMPLOYMENT', purpose: '' });
      void queryClient.invalidateQueries({ queryKey: ['hr', 'ess'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '证明申请提交失败')),
  });

  const submitGrievanceMutation = useMutation({
    mutationFn: () =>
      hrEssApi.submitGrievance({
        grievanceType: grievanceForm.grievanceType,
        subject: grievanceForm.subject.trim(),
        description: grievanceForm.description.trim(),
      }),
    onSuccess: () => {
      toast.success('申诉已安全加密提交');
      setGrievanceDialogOpen(false);
      setGrievanceForm({ grievanceType: 'GENERAL', subject: '', description: '' });
      void queryClient.invalidateQueries({ queryKey: ['hr', 'ess'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '申诉提交失败')),
  });

  const handleDownloadSlipPdf = async (slip: HrSalarySlipVO) => {
    try {
      const blob = await hrEssApi.downloadSalarySlipPdf(slip.id);
      downloadBlob(blob, `工资条-${slip.periodMonth}.pdf`);
    } catch (err) {
      toast.error(getErrorMessage(err, '下载工资条 PDF 失败'));
    }
  };

  const ov = overviewQuery.data;

  const kpiItems = useMemo<KpiStatItem[]>(() => {
    const totalRemainingLeave = (ov?.leaveBalances ?? []).reduce((sum, b) => sum + (b.remainingDays ?? 0), 0);
    return [
      {
        id: 'latest-slip',
        label: '最近一期实发薪资',
        value: ov?.latestSlip ? formatMoney(ov.latestSlip.netSalary) : '—',
        hint: ov?.latestSlip ? `${ov.latestSlip.periodMonth} 期` : '暂无工资条',
        tone: 'success',
        icon: <IconWallet className="size-4" stroke={1.75} />,
        onClick: () => setDrawer('slips'),
      },
      {
        id: 'leave-bal',
        label: '可用假期余额',
        value: totalRemainingLeave,
        unit: '天',
        hint: `${ov?.leaveBalances?.length ?? 0} 类假种`,
        tone: 'info',
        icon: <IconFileText className="size-4" stroke={1.75} />,
      },
      {
        id: 'points',
        label: '我的福利积分',
        value: ov?.pointBalance ?? 0,
        unit: '分',
        hint: `待签合同 ${ov?.pendingContracts?.length ?? 0} 份`,
        tone: 'warning',
        icon: <IconFileCertificate className="size-4" stroke={1.75} />,
      },
      {
        id: 'grievances',
        label: '进行中申诉',
        value: ov?.activeGrievanceCount ?? 0,
        unit: '件',
        hint: `银行卡 ${ov?.bankCardCount ?? 0} 张 · 家属 ${ov?.familyMemberCount ?? 0} 人`,
        tone: (ov?.activeGrievanceCount ?? 0) > 0 ? 'danger' : 'default',
        icon: <IconMessageReport className="size-4" stroke={1.75} />,
        onClick: () => setDrawer('grievances'),
      },
    ];
  }, [ov]);

  const slipColumns = useMemo<DataTableColumn<HrSalarySlipVO>[]>(
    () => [
      { key: 'month', title: '月份', width: 100, render: (r) => <span className="font-medium tabular-nums">{r.periodMonth}</span> },
      { key: 'gross', title: '应发', align: 'right', render: (r) => formatMoney(r.grossSalary) },
      { key: 'tax', title: '个税', align: 'right', render: (r) => formatMoney(r.personalTax ?? r.taxAmount) },
      { key: 'net', title: '实发', align: 'right', render: (r) => <span className="font-semibold text-[var(--success)]">{formatMoney(r.netSalary)}</span> },
      {
        key: 'ops',
        title: '操作',
        width: 170,
        align: 'right',
        render: (r) => (
          <div className="flex justify-end gap-1">
            {r.confirmedFlag !== 1 ? (
              <Button variant="outline" size="sm" onClick={() => confirmSlipMutation.mutate(r.id)}>
                <IconCheck className="size-3" stroke={1.75} />
                确认
              </Button>
            ) : (
              <Badge tone="success">已确认</Badge>
            )}
            <Button variant="outline" size="sm" onClick={() => handleDownloadSlipPdf(r)}>
              <IconDownload className="size-3" stroke={1.75} />
              PDF
            </Button>
          </div>
        ),
      },
    ],
    [confirmSlipMutation],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="员工自助中心"
        badge={ov?.employee ? <Badge tone="info">{ov.employee.name} · {ov.employee.deptName || '在职'}</Badge> : null}
        actions={
          <Button variant="outline" size="sm" onClick={() => overviewQuery.refetch()} disabled={overviewQuery.isFetching}>
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
        }
      />

      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4">
        <KpiBoard items={kpiItems} />

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
          {[
            { key: 'slips' as const, label: '我的工资条', desc: '加密查看与 PDF 下载', icon: IconWallet },
            { key: 'certificates' as const, label: '在职 / 收入证明', desc: '自助申请与电子盖章', icon: IconFileCertificate },
            { key: 'cards' as const, label: '我的工资卡', desc: `已绑定 ${ov?.bankCardCount ?? 0} 张`, icon: IconCreditCard },
            { key: 'family' as const, label: '家庭成员', desc: `已登记 ${ov?.familyMemberCount ?? 0} 位`, icon: IconUsersGroup },
            { key: 'grievances' as const, label: '员工申诉通道', desc: '支持匿名与回避隔离', icon: IconMessageReport },
          ].map((entry) => {
            const Icon = entry.icon;
            return (
              <Card
                key={entry.key}
                onClick={() => setDrawer(entry.key)}
                className="cursor-pointer p-4 transition-colors hover:border-primary/40 hover:bg-muted/30"
              >
                <Icon className="mb-2 size-5 text-primary" stroke={1.75} />
                <div className="text-[14px] font-semibold text-foreground">{entry.label}</div>
                <div className="mt-0.5 text-xs text-muted-foreground">{entry.desc}</div>
              </Card>
            );
          })}
        </div>

        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          <Card className="p-4">
            <h3 className="mb-3 text-sm font-semibold text-foreground">我的假期余额</h3>
            <div className="space-y-2">
              {(ov?.leaveBalances ?? []).length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">暂无已分配假期额度</div>
              ) : (
                (ov?.leaveBalances ?? []).map((item) => (
                  <div key={item.leaveTypeId} className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2 text-[13px]">
                    <span className="font-medium text-foreground">{item.leaveTypeName}</span>
                    <span className="tabular-nums text-muted-foreground">
                      剩余 <strong className="text-foreground">{item.remainingDays}</strong> / {item.totalDays} 天
                    </span>
                  </div>
                ))
              )}
            </div>
          </Card>

          <Card className="p-4">
            <h3 className="mb-3 text-sm font-semibold text-foreground">最近证明申请</h3>
            <div className="space-y-2">
              {(ov?.recentCertificates ?? []).length === 0 ? (
                <div className="py-6 text-center text-xs text-muted-foreground">暂无证明申请记录</div>
              ) : (
                (ov?.recentCertificates ?? []).map((cert) => (
                  <div key={cert.id} className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2 text-[13px]">
                    <span>{cert.certificateType} · {cert.purpose || '个人用途'}</span>
                    <Badge tone={statusMeta(cert.status).tone}>{statusMeta(cert.status).label}</Badge>
                  </div>
                ))
              )}
            </div>
          </Card>
        </div>
      </div>

      <DetailDrawer
        open={drawer === 'slips'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="xl"
        title="我的工资条"
        description="支持本人确认签收及带水印 PDF 下载"
      >
        <DataTablePro columns={slipColumns} data={slipsQuery.data?.items ?? []} rowKey={(r) => r.id} loading={slipsQuery.isLoading} />
      </DetailDrawer>

      <DetailDrawer
        open={drawer === 'certificates'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="在职与收入证明"
        headerExtra={
          <Button size="sm" onClick={() => setCertDialogOpen(true)}>
            <IconPlus className="size-3.5" stroke={1.75} />
            申请证明
          </Button>
        }
      >
        <DataTablePro<HrCertificateRequestVO>
          columns={[
            { key: 'no', title: '单号', render: (r) => r.requestNo || `#${r.id}` },
            { key: 'type', title: '类型', render: (r) => r.certificateType },
            { key: 'purpose', title: '用途', render: (r) => r.purpose || '—' },
            { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
          ]}
          data={certsQuery.data?.items ?? []}
          rowKey={(r) => r.id}
          loading={certsQuery.isLoading}
        />
      </DetailDrawer>

      <DetailDrawer
        open={drawer === 'cards'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="我的工资卡"
      >
        <DataTablePro<HrBankCardVO>
          columns={[
            { key: 'bank', title: '开户行', render: (r) => r.bankName },
            { key: 'branch', title: '支行', render: (r) => r.branchName || '—' },
            { key: 'no', title: '卡号', render: (r) => r.cardNo || '—' },
            { key: 'def', title: '默认', render: (r) => <Badge tone={r.isDefault === 1 ? 'success' : 'neutral'}>{r.isDefault === 1 ? '默认卡' : '普通'}</Badge> },
          ]}
          data={cardsQuery.data ?? []}
          rowKey={(r) => r.id}
          loading={cardsQuery.isLoading}
        />
      </DetailDrawer>

      <DetailDrawer
        open={drawer === 'family'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="家庭成员"
      >
        <DataTablePro<HrFamilyMemberVO>
          columns={[
            { key: 'name', title: '姓名', render: (r) => r.memberName },
            { key: 'rel', title: '关系', render: (r) => r.relationship },
            { key: 'phone', title: '联系电话', render: (r) => r.phone || '—' },
            { key: 'birth', title: '出生日期', render: (r) => formatDateText(r.birthDate) },
          ]}
          data={familyQuery.data ?? []}
          rowKey={(r) => r.id}
          loading={familyQuery.isLoading}
        />
      </DetailDrawer>

      <DetailDrawer
        open={drawer === 'grievances'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="我的申诉记录"
        headerExtra={
          <Button size="sm" onClick={() => setGrievanceDialogOpen(true)}>
            <IconPlus className="size-3.5" stroke={1.75} />
            发起申诉
          </Button>
        }
      >
        <DataTablePro<HrGrievanceVO>
          columns={[
            { key: 'no', title: '编号', render: (r) => r.grievanceNo || `#${r.grievanceId}` },
            { key: 'sub', title: '主题', render: (r) => r.subject },
            { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            { key: 'time', title: '提交时间', render: (r) => formatDateText(r.createTime) },
          ]}
          data={grievancesQuery.data?.items ?? []}
          rowKey={(r) => r.grievanceId}
          loading={grievancesQuery.isLoading}
        />
      </DetailDrawer>

      <Dialog open={certDialogOpen} onOpenChange={setCertDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>申请开具证明</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">证明类型</label>
              <Select value={certForm.certificateType} onValueChange={(v) => setCertForm((p) => ({ ...p, certificateType: String(v ?? 'EMPLOYMENT') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="EMPLOYMENT">在职证明</SelectItem>
                  <SelectItem value="INCOME">收入证明</SelectItem>
                  <SelectItem value="RESIGNATION">离职证明</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">申请用途</label>
              <Input value={certForm.purpose} onChange={(e) => setCertForm((p) => ({ ...p, purpose: e.target.value }))} placeholder="例如：签证 / 房贷 / 落户" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCertDialogOpen(false)}>取消</Button>
            <Button size="sm" disabled={submitCertMutation.isPending} onClick={() => submitCertMutation.mutate()}>提交申请</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={grievanceDialogOpen} onOpenChange={setGrievanceDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起员工申诉</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">申诉主题 *</label>
              <Input value={grievanceForm.subject} onChange={(e) => setGrievanceForm((p) => ({ ...p, subject: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">详细说明 *</label>
              <Textarea value={grievanceForm.description} onChange={(e) => setGrievanceForm((p) => ({ ...p, description: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setGrievanceDialogOpen(false)}>取消</Button>
            <Button
              size="sm"
              disabled={!grievanceForm.subject.trim() || !grievanceForm.description.trim() || submitGrievanceMutation.isPending}
              onClick={() => submitGrievanceMutation.mutate()}
            >
              提交申诉
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

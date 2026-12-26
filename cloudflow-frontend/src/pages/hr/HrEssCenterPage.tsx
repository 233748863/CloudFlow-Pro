import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCheck,
  IconCreditCard,
  IconDownload,
  IconFileCertificate,
  IconFileDescription,
  IconFileText,
  IconMessageReport,
  IconPlus,
  IconReceiptTax,
  IconRefresh,
  IconTrash,
  IconUsersGroup,
  IconWallet,
  IconX,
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
  HrEmployeeContractVO,
  HrFamilyMemberVO,
  HrGrievanceVO,
  HrSalarySlipVO,
} from '@/services/hr/types';
import { downloadBlob } from '@/utils/download';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

type DrawerKind = null | 'slips' | 'certificates' | 'cards' | 'family' | 'contracts' | 'tax' | 'grievances';

export default function HrEssCenterPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [drawer, setDrawer] = useState<DrawerKind>(null);

  const [certDialogOpen, setCertDialogOpen] = useState(false);
  const [certForm, setCertForm] = useState({ certificateType: 'EMPLOYMENT', purpose: '' });

  const [cardOpen, setCardOpen] = useState(false);
  const [cardForm, setCardForm] = useState({ bankName: '', bankBranch: '', accountNo: '', accountHolder: '', isPrimary: true });

  const [familyOpen, setFamilyOpen] = useState(false);
  const [familyForm, setFamilyForm] = useState({ memberName: '', relationship: 'SPOUSE', phone: '', birthDate: '' });

  const [taxOpen, setTaxOpen] = useState(false);
  const [taxForm, setTaxForm] = useState({ deductionType: 'CHILD_EDUCATION', amount: '2000', startDate: `${new Date().getFullYear()}-01-01`, remark: '' });

  const [grievanceDialogOpen, setGrievanceDialogOpen] = useState(false);
  const [grievanceForm, setGrievanceForm] = useState({ grievanceType: 'GENERAL', subject: '', description: '', anonymousFlag: '0' });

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

  const contractsQuery = useQuery({
    queryKey: ['hr', 'ess', 'contracts'],
    queryFn: () => hrEssApi.listMyContracts(),
    enabled: drawer === 'contracts',
  });

  const taxQuery = useQuery({
    queryKey: ['hr', 'ess', 'tax'],
    queryFn: () => hrEssApi.listMyTaxDeductions(),
    enabled: drawer === 'tax',
  });

  const grievancesQuery = useQuery({
    queryKey: ['hr', 'ess', 'grievances'],
    queryFn: () => hrEssApi.listMyGrievances({ pageNum: 1, pageSize: 50 }),
    enabled: drawer === 'grievances',
  });

  const invalidateEss = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'ess'] });

  const confirmSlipMutation = useMutation({
    mutationFn: (id: number) => hrEssApi.confirmSalarySlip(id),
    onSuccess: () => { toast.success('工资条已签收确认'); invalidateEss(); },
    onError: (err) => toast.error(getErrorMessage(err, '工资条确认失败')),
  });

  const submitCertMutation = useMutation({
    mutationFn: () => hrEssApi.submitCertificate({ certificateType: certForm.certificateType, purpose: certForm.purpose.trim() }),
    onSuccess: () => {
      toast.success('证明开具申请已提交审批');
      setCertDialogOpen(false);
      setCertForm({ certificateType: 'EMPLOYMENT', purpose: '' });
      invalidateEss();
    },
    onError: (err) => toast.error(getErrorMessage(err, '证明申请提交失败')),
  });

  const cancelCertMutation = useMutation({
    mutationFn: (id: number) => hrEssApi.cancelCertificate(id),
    onSuccess: () => { toast.success('证明申请已撤回'); invalidateEss(); },
    onError: (err) => toast.error(getErrorMessage(err, '撤回失败')),
  });

  const createCardMutation = useMutation({
    mutationFn: () =>
      hrEssApi.createBankCard({
        bankName: cardForm.bankName.trim(),
        bankBranch: cardForm.bankBranch.trim() || undefined,
        accountNo: cardForm.accountNo.trim(),
        accountHolder: cardForm.accountHolder.trim() || overviewQuery.data?.employee?.name || '',
        isPrimary: cardForm.isPrimary,
      }),
    onSuccess: () => {
      toast.success('工资卡已添加');
      setCardOpen(false);
      setCardForm({ bankName: '', bankBranch: '', accountNo: '', accountHolder: '', isPrimary: true });
      invalidateEss();
    },
    onError: (err) => toast.error(getErrorMessage(err, '添加工资卡失败')),
  });

  const deleteCardMutation = useMutation({
    mutationFn: (id: number) => hrEssApi.deleteBankCard(id),
    onSuccess: () => { toast.success('工资卡已移除'); invalidateEss(); },
    onError: (err) => toast.error(getErrorMessage(err, '移除工资卡失败')),
  });

  const createFamilyMutation = useMutation({
    mutationFn: () =>
      hrEssApi.createFamilyMember({
        memberName: familyForm.memberName.trim(),
        relationship: familyForm.relationship,
        phone: familyForm.phone.trim() || undefined,
        birthDate: familyForm.birthDate || undefined,
      }),
    onSuccess: () => {
      toast.success('家庭成员已登记');
      setFamilyOpen(false);
      setFamilyForm({ memberName: '', relationship: 'SPOUSE', phone: '', birthDate: '' });
      invalidateEss();
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记家庭成员失败')),
  });

  const deleteFamilyMutation = useMutation({
    mutationFn: (id: number) => hrEssApi.deleteFamilyMember(id),
    onSuccess: () => { toast.success('家庭成员已删除'); invalidateEss(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除失败')),
  });

  const signContractMutation = useMutation({
    mutationFn: (contractId: number) => hrEssApi.requestContractSign(contractId, { remark: '员工本人发起签署' }),
    onSuccess: () => { toast.success('合同电子签署请求已发起'); invalidateEss(); },
    onError: (err) => toast.error(getErrorMessage(err, '发起签署失败')),
  });

  const createTaxMutation = useMutation({
    mutationFn: () =>
      hrEssApi.createMyTaxDeduction({
        deductionType: taxForm.deductionType,
        amount: Number(taxForm.amount) || 0,
        startDate: taxForm.startDate,
        remark: taxForm.remark.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('个税专项附加扣除已申报');
      setTaxOpen(false);
      setTaxForm({ deductionType: 'CHILD_EDUCATION', amount: '2000', startDate: `${new Date().getFullYear()}-01-01`, remark: '' });
      invalidateEss();
    },
    onError: (err) => toast.error(getErrorMessage(err, '申报失败')),
  });

  const submitGrievanceMutation = useMutation({
    mutationFn: () =>
      hrEssApi.submitGrievance({
        grievanceType: grievanceForm.grievanceType,
        subject: grievanceForm.subject.trim(),
        description: grievanceForm.description.trim(),
        anonymousFlag: Number(grievanceForm.anonymousFlag),
      }),
    onSuccess: () => {
      toast.success('申诉已安全加密提交');
      setGrievanceDialogOpen(false);
      setGrievanceForm({ grievanceType: 'GENERAL', subject: '', description: '', anonymousFlag: '0' });
      invalidateEss();
    },
    onError: (err) => toast.error(getErrorMessage(err, '申诉提交失败')),
  });

  const myGrievanceActionMutation = useMutation({
    mutationFn: ({ id, action, satisfied }: { id: number; action: 'withdraw' | 'confirm'; satisfied?: boolean }) =>
      hrEssApi.actionMyGrievance(id, action, { satisfied, content: action === 'withdraw' ? '员工主动撤回' : '确认处理结果' }),
    onSuccess: () => { toast.success('申诉状态已更新'); invalidateEss(); },
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const handleDownloadSlipPdf = async (slip: HrSalarySlipVO) => {
    try {
      const blob = await hrEssApi.downloadSalarySlipPdf(slip.id);
      downloadBlob(blob, `工资条-${slip.periodMonth}.pdf`);
    } catch (err) {
      toast.error(getErrorMessage(err, '下载工资条 PDF 失败'));
    }
  };

  const handleDownloadCertPdf = async (cert: HrCertificateRequestVO) => {
    try {
      const blob = await hrEssApi.downloadCertificatePdf(cert.id);
      downloadBlob(blob, `证明-${cert.requestNo || cert.id}.pdf`);
    } catch (err) {
      toast.error(getErrorMessage(err, '下载证明 PDF 失败'));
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
        onClick: () => navigate('/leave/apply'),
      },
      {
        id: 'points',
        label: '我的福利积分',
        value: ov?.pointBalance ?? 0,
        unit: '分',
        hint: `待签合同 ${ov?.pendingContracts?.length ?? 0} 份`,
        tone: 'warning',
        icon: <IconFileCertificate className="size-4" stroke={1.75} />,
        onClick: () => navigate('/hr/mall'),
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
  }, [navigate, ov]);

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

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {[
            { key: 'slips' as const, label: '我的工资条', desc: '加密查看与 PDF 下载', icon: IconWallet },
            { key: 'certificates' as const, label: '在职 / 收入证明', desc: '自助申请与电子盖章', icon: IconFileCertificate },
            { key: 'cards' as const, label: '我的工资卡', desc: `已绑定 ${ov?.bankCardCount ?? 0} 张 · 支持维护`, icon: IconCreditCard },
            { key: 'family' as const, label: '家庭成员', desc: `已登记 ${ov?.familyMemberCount ?? 0} 位 · 支持维护`, icon: IconUsersGroup },
            { key: 'contracts' as const, label: '我的劳动合同', desc: `待签 ${ov?.pendingContracts?.length ?? 0} 份 · 在线签署`, icon: IconFileDescription },
            { key: 'tax' as const, label: '个税专项附加扣除', desc: '子女教育 / 租房 / 赡养申报', icon: IconReceiptTax },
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

        <Card className="p-4">
          <h3 className="mb-2.5 text-sm font-semibold text-foreground">常用自助业务快捷入口</h3>
          <div className="flex flex-wrap gap-2">
            <Button variant="outline" size="sm" onClick={() => navigate('/leave/apply')}>请假 / 补卡申请</Button>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/overtime')}>加班申请</Button>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/shift-requests')}>调班 / 换班申请</Button>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/advances')}>员工借款申请</Button>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/benefits')}>福利补贴申请</Button>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/mall')}>积分商城兑换</Button>
            <Button variant="outline" size="sm" onClick={() => navigate('/hr/referrals')}>推荐好友内推</Button>
          </div>
        </Card>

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

      {/* 工资条抽屉 */}
      <DetailDrawer open={drawer === 'slips'} onOpenChange={(open) => { if (!open) setDrawer(null); }} size="xl" title="我的工资条" description="支持本人确认签收及带水印 PDF 下载">
        <DataTablePro columns={slipColumns} data={slipsQuery.data?.items ?? []} rowKey={(r) => r.id} loading={slipsQuery.isLoading} />
      </DetailDrawer>

      {/* 证明抽屉 */}
      <DetailDrawer
        open={drawer === 'certificates'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="在职与收入证明"
        headerExtra={<Button size="sm" onClick={() => setCertDialogOpen(true)}><IconPlus className="size-3.5" stroke={1.75} />申请证明</Button>}
      >
        <DataTablePro<HrCertificateRequestVO>
          columns={[
            { key: 'no', title: '单号', render: (r) => r.requestNo || `#${r.id}` },
            { key: 'type', title: '类型', render: (r) => r.certificateType },
            { key: 'purpose', title: '用途', render: (r) => r.purpose || '—' },
            { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 140,
              align: 'right',
              render: (r) => (
                <div className="flex justify-end gap-1">
                  {r.status === 'APPROVED' || r.status === 'ISSUED' ? (
                    <Button variant="outline" size="sm" onClick={() => handleDownloadCertPdf(r)}>
                      <IconDownload className="size-3" />PDF
                    </Button>
                  ) : null}
                  {['PENDING', 'SUBMITTED', 'APPROVING'].includes(r.status) ? (
                    <Button variant="ghost" size="sm" onClick={() => cancelCertMutation.mutate(r.id)}>
                      <IconX className="size-3" />撤回
                    </Button>
                  ) : null}
                </div>
              ),
            },
          ]}
          data={certsQuery.data?.items ?? []}
          rowKey={(r) => r.id}
          loading={certsQuery.isLoading}
        />
      </DetailDrawer>

      {/* 工资卡抽屉 */}
      <DetailDrawer
        open={drawer === 'cards'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="我的工资卡"
        headerExtra={<Button size="sm" onClick={() => setCardOpen(true)}><IconPlus className="size-3.5" />新增工资卡</Button>}
      >
        <DataTablePro<HrBankCardVO>
          columns={[
            { key: 'bank', title: '开户行', render: (r) => r.bankName },
            { key: 'branch', title: '支行', render: (r) => r.branchName || '—' },
            { key: 'no', title: '卡号', render: (r) => r.cardNo || '—' },
            { key: 'def', title: '默认', render: (r) => <Badge tone={r.isDefault === 1 ? 'success' : 'neutral'}>{r.isDefault === 1 ? '默认卡' : '普通'}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 70,
              align: 'right',
              render: (r) => (
                <Button variant="ghost" size="sm" onClick={() => deleteCardMutation.mutate(r.id)}>
                  <IconTrash className="size-3.5 text-destructive" />
                </Button>
              ),
            },
          ]}
          data={cardsQuery.data ?? []}
          rowKey={(r) => r.id}
          loading={cardsQuery.isLoading}
        />
      </DetailDrawer>

      {/* 家庭成员抽屉 */}
      <DetailDrawer
        open={drawer === 'family'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="家庭成员"
        headerExtra={<Button size="sm" onClick={() => setFamilyOpen(true)}><IconPlus className="size-3.5" />新增成员</Button>}
      >
        <DataTablePro<HrFamilyMemberVO>
          columns={[
            { key: 'name', title: '姓名', render: (r) => r.memberName },
            { key: 'rel', title: '关系', render: (r) => r.relationship },
            { key: 'phone', title: '联系电话', render: (r) => r.phone || '—' },
            { key: 'birth', title: '出生日期', render: (r) => formatDateText(r.birthDate) },
            {
              key: 'ops',
              title: '操作',
              width: 70,
              align: 'right',
              render: (r) => (
                <Button variant="ghost" size="sm" onClick={() => deleteFamilyMutation.mutate(r.id)}>
                  <IconTrash className="size-3.5 text-destructive" />
                </Button>
              ),
            },
          ]}
          data={familyQuery.data ?? []}
          rowKey={(r) => r.id}
          loading={familyQuery.isLoading}
        />
      </DetailDrawer>

      {/* 我的劳动合同抽屉 */}
      <DetailDrawer open={drawer === 'contracts'} onOpenChange={(open) => { if (!open) setDrawer(null); }} size="lg" title="我的劳动合同">
        <DataTablePro<HrEmployeeContractVO>
          columns={[
            { key: 'no', title: '合同编号', render: (r) => r.contractNo || `#${r.id}` },
            { key: 'type', title: '类型', render: (r) => r.contractType || '—' },
            { key: 'period', title: '期限', render: (r) => `${formatDateText(r.startDate)} ~ ${formatDateText(r.endDate)}` },
            { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 110,
              align: 'right',
              render: (r) =>
                r.status === 'PENDING_SIGN' || r.status === 'DRAFT' ? (
                  <Button variant="outline" size="sm" onClick={() => signContractMutation.mutate(r.id)}>发起签署</Button>
                ) : null,
            },
          ]}
          data={contractsQuery.data ?? []}
          rowKey={(r) => r.id}
          loading={contractsQuery.isLoading}
        />
      </DetailDrawer>

      {/* 个税专项附加扣除抽屉 */}
      <DetailDrawer
        open={drawer === 'tax'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="个税专项附加扣除"
        headerExtra={<Button size="sm" onClick={() => setTaxOpen(true)}><IconPlus className="size-3.5" />新增申报</Button>}
      >
        <DataTablePro<Record<string, unknown>>
          columns={[
            { key: 'type', title: '扣除项目', render: (r) => String(r.deductionType ?? '—') },
            { key: 'amt', title: '月度扣除额', align: 'right', render: (r) => formatMoney(Number(r.amount ?? 0)) },
            { key: 'start', title: '生效起始', render: (r) => formatDateText(String(r.startDate ?? '')) },
            { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(String(r.status ?? '')).tone}>{statusMeta(String(r.status ?? '')).label}</Badge> },
          ]}
          data={taxQuery.data ?? []}
          rowKey={(r, i) => String(r.id ?? i)}
          loading={taxQuery.isLoading}
        />
      </DetailDrawer>

      {/* 我的申诉抽屉 */}
      <DetailDrawer
        open={drawer === 'grievances'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="lg"
        title="我的申诉记录"
        headerExtra={<Button size="sm" onClick={() => setGrievanceDialogOpen(true)}><IconPlus className="size-3.5" stroke={1.75} />发起申诉</Button>}
      >
        <DataTablePro<HrGrievanceVO>
          columns={[
            { key: 'no', title: '编号', render: (r) => r.grievanceNo || `#${r.grievanceId}` },
            { key: 'sub', title: '主题', render: (r) => r.subject },
            { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
            { key: 'time', title: '提交时间', render: (r) => formatDateText(r.createTime) },
            {
              key: 'ops',
              title: '操作',
              width: 140,
              align: 'right',
              render: (r) => (
                <div className="flex justify-end gap-1">
                  {r.status === 'RESOLVED' ? (
                    <Button variant="outline" size="sm" onClick={() => myGrievanceActionMutation.mutate({ id: r.grievanceId, action: 'confirm', satisfied: true })}>满意结案</Button>
                  ) : null}
                  {['SUBMITTED', 'ACCEPTED', 'INVESTIGATING'].includes(r.status) ? (
                    <Button variant="ghost" size="sm" onClick={() => myGrievanceActionMutation.mutate({ id: r.grievanceId, action: 'withdraw' })}>撤回</Button>
                  ) : null}
                </div>
              ),
            },
          ]}
          data={grievancesQuery.data?.items ?? []}
          rowKey={(r) => r.grievanceId}
          loading={grievancesQuery.isLoading}
        />
      </DetailDrawer>

      {/* 申请证明 */}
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

      {/* 新增工资卡 */}
      <Dialog open={cardOpen} onOpenChange={setCardOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>绑定我的工资卡</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开户银行 *</label>
                <Input value={cardForm.bankName} onChange={(e) => setCardForm((p) => ({ ...p, bankName: e.target.value }))} placeholder="招商银行" />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">开户支行</label>
                <Input value={cardForm.bankBranch} onChange={(e) => setCardForm((p) => ({ ...p, bankBranch: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">银行卡号 *</label>
                <Input value={cardForm.accountNo} onChange={(e) => setCardForm((p) => ({ ...p, accountNo: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">户名</label>
                <Input value={cardForm.accountHolder} onChange={(e) => setCardForm((p) => ({ ...p, accountHolder: e.target.value }))} placeholder="默认同本人姓名" />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCardOpen(false)}>取消</Button>
            <Button size="sm" disabled={!cardForm.bankName.trim() || !cardForm.accountNo.trim() || createCardMutation.isPending} onClick={() => createCardMutation.mutate()}>保存工资卡</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增家庭成员 */}
      <Dialog open={familyOpen} onOpenChange={setFamilyOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>登记家庭成员</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">姓名 *</label>
                <Input value={familyForm.memberName} onChange={(e) => setFamilyForm((p) => ({ ...p, memberName: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">关系</label>
                <Select value={familyForm.relationship} onValueChange={(v) => setFamilyForm((p) => ({ ...p, relationship: String(v ?? 'SPOUSE') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="SPOUSE">配偶</SelectItem>
                    <SelectItem value="CHILD">子女</SelectItem>
                    <SelectItem value="PARENT">父母</SelectItem>
                    <SelectItem value="OTHER">其他</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">联系电话</label>
                <Input value={familyForm.phone} onChange={(e) => setFamilyForm((p) => ({ ...p, phone: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">出生日期</label>
                <Input type="date" value={familyForm.birthDate} onChange={(e) => setFamilyForm((p) => ({ ...p, birthDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setFamilyOpen(false)}>取消</Button>
            <Button size="sm" disabled={!familyForm.memberName.trim() || createFamilyMutation.isPending} onClick={() => createFamilyMutation.mutate()}>保存成员</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 个税专项扣除 */}
      <Dialog open={taxOpen} onOpenChange={setTaxOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>申报个税专项附加扣除</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">扣除类别</label>
              <Select value={taxForm.deductionType} onValueChange={(v) => setTaxForm((p) => ({ ...p, deductionType: String(v ?? 'CHILD_EDUCATION') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="CHILD_EDUCATION">子女教育</SelectItem>
                  <SelectItem value="HOUSING_RENT">住房租金</SelectItem>
                  <SelectItem value="HOUSING_LOAN">住房贷款利息</SelectItem>
                  <SelectItem value="ELDERLY_CARE">赡养老人</SelectItem>
                  <SelectItem value="INFANT_CARE">3岁以下婴幼儿照护</SelectItem>
                  <SelectItem value="CONTINUING_EDUCATION">继续教育</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">月度扣除金额（元）*</label>
                <Input type="number" min={0} value={taxForm.amount} onChange={(e) => setTaxForm((p) => ({ ...p, amount: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">生效起始日</label>
                <Input type="date" value={taxForm.startDate} onChange={(e) => setTaxForm((p) => ({ ...p, startDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">备注</label>
              <Input value={taxForm.remark} onChange={(e) => setTaxForm((p) => ({ ...p, remark: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTaxOpen(false)}>取消</Button>
            <Button size="sm" disabled={createTaxMutation.isPending} onClick={() => createTaxMutation.mutate()}>提交申报</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发起申诉 */}
      <Dialog open={grievanceDialogOpen} onOpenChange={setGrievanceDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>发起员工申诉</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">申诉类别</label>
                <Select value={grievanceForm.grievanceType} onValueChange={(v) => setGrievanceForm((p) => ({ ...p, grievanceType: String(v ?? 'GENERAL') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="GENERAL">综合申诉</SelectItem>
                    <SelectItem value="COMPENSATION">薪酬福利</SelectItem>
                    <SelectItem value="MANAGEMENT">管理行为</SelectItem>
                    <SelectItem value="COMPLIANCE">合规举报</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">是否匿名</label>
                <Select value={grievanceForm.anonymousFlag} onValueChange={(v) => setGrievanceForm((p) => ({ ...p, anonymousFlag: String(v ?? '0') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="0">实名提交</SelectItem>
                    <SelectItem value="1">匿名提交（回避隔离）</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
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

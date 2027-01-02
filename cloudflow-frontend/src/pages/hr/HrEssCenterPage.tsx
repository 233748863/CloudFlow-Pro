import React, { useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  compressAttendancePhoto,
  locateForAttendance,
  validateAttendancePhoto,
} from '@/utils/attendanceCheckin';
import { isTauriRuntime } from '@/services/desktopConfig';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCamera,
  IconCheck,
  IconClockCheck,
  IconCreditCard,
  IconDownload,
  IconFileCertificate,
  IconFileDescription,
  IconFileText,
  IconMapPin,
  IconMessageReport,
  IconPlus,
  IconPrinter,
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
import { ApprovalStatusBadge } from '@/components/patterns/workflow';
import { PrintPreviewModal } from '@/components/patterns/print-preview/PrintPreviewModal';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Card } from '@/components/ui/card';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { SensitiveRevealText } from '@/components/ui/sensitive-reveal';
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
import {
  formatCertificateTypeLabel,
  formatContractTypeLabel,
  formatDateText,
  formatMoney,
  formatRelationshipLabel,
  formatTaxDeductionTypeLabel,
  statusMeta,
} from './_components/hrFormat';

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

  const [checkinLocation, setCheckinLocation] = useState('公司办公区');
  const [checkinRemark, setCheckinRemark] = useState('');
  const [checkinPhoto, setCheckinPhoto] = useState<{ fileId: number; fileName: string } | null>(null);
  const [checkinCoords, setCheckinCoords] = useState<{ latitude: number; longitude: number } | null>(null);
  const [locatingCheckin, setLocatingCheckin] = useState(false);
  const [salaryAmountVisible, setSalaryAmountVisible] = useState(false);
  const [printState, setPrintState] = useState<{
    open: boolean;
    bizType: 'SALARY_SLIP' | 'CERTIFICATE';
    bizId?: number;
    title: string;
  }>({ open: false, bizType: 'SALARY_SLIP', title: '套打预览' });

  const overviewQuery = useQuery({
    queryKey: ['hr', 'ess', 'overview'],
    queryFn: () => hrEssApi.getOverview(),
    staleTime: 30_000,
  });

  const todayAttendanceQuery = useQuery({
    queryKey: ['hr', 'ess', 'attendance', 'today'],
    queryFn: () => hrEssApi.getTodayAttendance(),
    staleTime: 15_000,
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

  const uploadAttendancePhotoMutation = useMutation({
    mutationFn: async (file: File) => {
      const compressed = await compressAttendancePhoto(file);
      const err = validateAttendancePhoto(compressed);
      if (err) throw new Error(err);
      return hrEssApi.uploadAttendancePhoto(compressed);
    },
    onSuccess: (res) => {
      setCheckinPhoto(res);
      toast.success(`打卡照片「${res.fileName}」已上传`);
    },
    onError: (err) => toast.error(getErrorMessage(err, '打卡照片上传失败')),
  });

  const handleLocateCheckin = async () => {
    setLocatingCheckin(true);
    try {
      const pos = await locateForAttendance();
      const lat = Number(pos.coords.latitude.toFixed(7));
      const lon = Number(pos.coords.longitude.toFixed(7));
      setCheckinCoords({ latitude: lat, longitude: lon });
      setCheckinLocation(`GPS (${lat.toFixed(5)}, ${lon.toFixed(5)})`);
      toast.success('已获取当前定位坐标');
    } catch (err) {
      toast.warning(err instanceof Error ? err.message : '定位失败，将按无位置打卡处理');
    } finally {
      setLocatingCheckin(false);
    }
  };

  const checkinMutation = useMutation({
    mutationFn: (logType: 'IN' | 'OUT') => {
      const today = todayAttendanceQuery.data;
      const shiftId =
        logType === 'IN'
          ? today?.inShift?.shiftId ?? today?.shift?.shiftId
          : today?.outShift?.shiftId ?? today?.shift?.shiftId;
      const checkMethod = isTauriRuntime() ? 'APP' : checkinCoords ? 'GPS' : 'WEB';
      return hrEssApi.submitSelfCheckin({
        logType,
        shiftId,
        checkMethod,
        latitude: checkinCoords?.latitude,
        longitude: checkinCoords?.longitude,
        locationName: checkinLocation.trim() || '网页端自助打卡',
        photoFileId: checkinPhoto?.fileId,
        remark: checkinRemark.trim() || undefined,
      });
    },
    onSuccess: (_id, logType) => {
      toast.success(logType === 'IN' ? '上班打卡成功' : '下班打卡成功');
      setCheckinRemark('');
      setCheckinPhoto(null);
      void todayAttendanceQuery.refetch();
      invalidateEss();
    },
    onError: (err) => toast.error(getErrorMessage(err, '自助打卡失败')),
  });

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
    const leaveRows = (ov?.leaveBalances ?? []) as Array<Record<string, unknown>>;
    const totalRemainingDayLeave = leaveRows
      .filter((b) => String(b.unit ?? 'DAY').toUpperCase() !== 'HOUR')
      .reduce((sum, b) => sum + Number(b.availableQuota ?? b.remainingDays ?? 0), 0);
    const latestSlip = ov?.latestSlip;
    const latestNet = latestSlip ? (latestSlip.netTotal ?? latestSlip.netSalary) : undefined;
    return [
      {
        id: 'latest-slip',
        label: '最近一期实发薪资',
        value: latestNet != null ? (salaryAmountVisible ? formatMoney(Number(latestNet)) : '¥****.**') : '—',
        hint: latestSlip ? `${latestSlip.periodMonth} 期 · 点进工资条切换明文` : '暂无工资条',
        tone: 'success',
        icon: <IconWallet className="size-4" stroke={1.75} />,
        onClick: () => setDrawer('slips'),
      },
      {
        id: 'leave-bal',
        label: '可用假期余额',
        value: Number(totalRemainingDayLeave.toFixed(1)),
        unit: '天',
        hint: `${leaveRows.length} 类假种`,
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
  }, [navigate, ov, salaryAmountVisible]);

  const slipColumns = useMemo<DataTableColumn<HrSalarySlipVO>[]>(
    () => [
      { key: 'month', title: '月份', width: 100, render: (r) => <span className="font-medium tabular-nums">{r.periodMonth}</span> },
      { key: 'gross', title: '应发', align: 'right', render: (r) => (salaryAmountVisible ? formatMoney(Number(r.grossTotal ?? r.grossSalary ?? 0)) : '¥****.**') },
      { key: 'tax', title: '个税', align: 'right', render: (r) => (salaryAmountVisible ? formatMoney(Number(r.personalTax ?? r.taxAmount ?? 0)) : '¥****.**') },
      { key: 'net', title: '实发', align: 'right', render: (r) => <span className="font-semibold text-[var(--success)]">{salaryAmountVisible ? formatMoney(Number(r.netTotal ?? r.netSalary ?? 0)) : '¥****.**'}</span> },
      {
        key: 'ops',
        title: '操作',
        width: 240,
        align: 'right',
        render: (r) => {
          const isConfirmed = r.confirmedFlag === 1 || Boolean(r.employeeConfirmed);
          return (
          <div className="flex justify-end gap-1">
            {!isConfirmed ? (
              <Button variant="outline" size="sm" onClick={() => confirmSlipMutation.mutate(r.id)}>
                <IconCheck className="size-3" stroke={1.75} />
                确认
              </Button>
            ) : (
              <Badge tone="success">已确认</Badge>
            )}
            <Button
              variant="outline"
              size="sm"
              onClick={() =>
                setPrintState({
                  open: true,
                  bizType: 'SALARY_SLIP',
                  bizId: r.id,
                  title: `工资条套打预览 · ${r.periodMonth}`,
                })
              }
            >
              <IconPrinter className="size-3" stroke={1.75} />
              套打
            </Button>
            <Button variant="outline" size="sm" onClick={() => handleDownloadSlipPdf(r)}>
              <IconDownload className="size-3" stroke={1.75} />
              PDF
            </Button>
          </div>
          );
        },
      },
    ],
    [confirmSlipMutation, salaryAmountVisible],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="员工自助中心"
        badge={ov?.employee ? <Badge tone="info">{ov.employee.name} · {ov.employee.deptName || '在职'}</Badge> : null}
        actions={
          <Button
            variant="outline"
            size="sm"
            onClick={() => {
              void overviewQuery.refetch();
              void todayAttendanceQuery.refetch();
            }}
            disabled={overviewQuery.isFetching || todayAttendanceQuery.isFetching}
          >
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
        }
      />

      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4">
        <KpiBoard items={kpiItems} />

        {/* 员工自助考勤打卡卡片 */}
        <Card className="p-4">
          <div className="flex flex-wrap items-start justify-between gap-3">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <IconClockCheck className="size-4 text-primary" stroke={1.8} />
                <h3 className="text-sm font-semibold text-foreground">今日自助考勤打卡</h3>
                <Badge tone="info">
                  {todayAttendanceQuery.data?.today || new Date().toISOString().slice(0, 10)}
                </Badge>
                {todayAttendanceQuery.data?.shift?.shiftName ? (
                  <Badge tone="neutral">
                    班次：{todayAttendanceQuery.data.shift.shiftName}
                    {todayAttendanceQuery.data.shift.startTime && todayAttendanceQuery.data.shift.endTime
                      ? `（${String(todayAttendanceQuery.data.shift.startTime).slice(11, 16)} ~ ${String(todayAttendanceQuery.data.shift.endTime).slice(11, 16)}）`
                      : ''}
                  </Badge>
                ) : null}
              </div>
              <div className="text-xs text-muted-foreground">
                支持网页端上下班打卡、地点说明与现场拍照存证，实时写入考勤判定引擎
              </div>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <Button
                size="sm"
                variant="outline"
                disabled={locatingCheckin}
                onClick={() => void handleLocateCheckin()}
              >
                <IconMapPin className="size-3.5" stroke={1.75} />
                {locatingCheckin ? '定位中…' : checkinCoords ? '已定位' : '获取定位'}
              </Button>
              <Button
                size="sm"
                variant="outline"
                onClick={() => navigate('/hr/mobile-checkin')}
              >
                移动全屏打卡
              </Button>
              <Button
                size="sm"
                disabled={checkinMutation.isPending}
                onClick={() => checkinMutation.mutate('IN')}
              >
                <IconClockCheck className="size-3.5" stroke={1.75} />
                上班打卡
              </Button>
              <Button
                size="sm"
                variant="outline"
                disabled={checkinMutation.isPending}
                onClick={() => checkinMutation.mutate('OUT')}
              >
                <IconClockCheck className="size-3.5" stroke={1.75} />
                下班打卡
              </Button>
            </div>
          </div>

          <div className="mt-3 grid grid-cols-1 gap-2.5 md:grid-cols-12">
            <div className="md:col-span-4">
              <div className="relative">
                <IconMapPin className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-muted-foreground" />
                <Input
                  value={checkinLocation}
                  onChange={(e) => setCheckinLocation(e.target.value)}
                  placeholder="打卡地点说明（如：总部 A 座）"
                  className="pl-8 text-xs"
                />
              </div>
            </div>
            <div className="md:col-span-4">
              <Input
                value={checkinRemark}
                onChange={(e) => setCheckinRemark(e.target.value)}
                placeholder="打卡备注（外勤/特殊情况说明，可选）"
                className="text-xs"
              />
            </div>
            <div className="flex items-center gap-2 md:col-span-4">
              <label className="inline-flex h-8 cursor-pointer items-center gap-1.5 rounded-[6px] border border-dashed border-border bg-muted/20 px-2.5 text-xs font-medium text-foreground hover:border-primary hover:text-primary">
                <IconCamera className="size-3.5" stroke={1.75} />
                <span>{uploadAttendancePhotoMutation.isPending ? '上传中…' : checkinPhoto ? '重新拍照上传' : '上传打卡照片（可选）'}</span>
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  className="hidden"
                  onChange={(e) => {
                    const file = e.target.files?.[0];
                    e.target.value = '';
                    if (file) uploadAttendancePhotoMutation.mutate(file);
                  }}
                />
              </label>
              {checkinPhoto ? (
                <Badge tone="success" className="max-w-[160px] truncate">
                  {checkinPhoto.fileName}
                </Badge>
              ) : null}
            </div>
          </div>

          <div className="mt-3 flex flex-wrap items-center gap-2 border-t border-border/70 pt-2.5 text-xs">
            <span className="font-medium text-muted-foreground">今日打卡记录：</span>
            {(todayAttendanceQuery.data?.checkins ?? []).length === 0 ? (
              <span className="text-muted-foreground">今日尚未打卡</span>
            ) : (
              (todayAttendanceQuery.data?.checkins ?? []).map((rec) => (
                <Badge key={rec.checkinId} tone={rec.logType === 'IN' ? 'info' : 'success'}>
                  {rec.logType === 'IN' ? '上班' : '下班'} · {rec.checkTime ? String(rec.checkTime).slice(11, 19) : '-'}
                  {rec.locationName ? ` · ${rec.locationName}` : ''}
                </Badge>
              ))
            )}
          </div>
        </Card>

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
                ((ov?.leaveBalances ?? []) as Array<Record<string, unknown>>).map((item, idx) => {
                  const label = String(item.leaveName ?? item.leaveTypeName ?? `假种 #${idx + 1}`);
                  const unitText = String(item.unit ?? 'DAY').toUpperCase() === 'HOUR' ? '小时' : '天';
                  const remaining = Number(item.availableQuota ?? item.remainingDays ?? 0);
                  const total = Number(item.totalQuota ?? item.totalDays ?? 0);
                  return (
                    <div key={String(item.leaveTypeId ?? idx)} className="flex items-center justify-between rounded-[6px] border border-border px-3 py-2 text-[13px]">
                      <span className="font-medium text-foreground">{label}</span>
                      <span className="tabular-nums text-muted-foreground">
                        剩余 <strong className="text-foreground">{remaining}</strong> / {total} {unitText}
                      </span>
                    </div>
                  );
                })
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
                    <span>{formatCertificateTypeLabel(cert.certificateType)} · {cert.purpose || '个人用途'}</span>
                    <Badge tone={statusMeta(cert.status).tone}>{statusMeta(cert.status).label}</Badge>
                  </div>
                ))
              )}
            </div>
          </Card>
        </div>
      </div>

      {/* 工资条抽屉 */}
      <DetailDrawer
        open={drawer === 'slips'}
        onOpenChange={(open) => { if (!open) setDrawer(null); }}
        size="xl"
        title="我的工资条"
        description="默认金额脱敏掩码保护，支持本人确认签收及带水印 PDF 下载"
        headerExtra={
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setSalaryAmountVisible((prev) => !prev)}
          >
            {salaryAmountVisible ? '隐藏金额' : '显示明文金额'}
          </Button>
        }
      >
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
            { key: 'type', title: '类型', render: (r) => formatCertificateTypeLabel(r.certificateType) },
            { key: 'purpose', title: '用途', render: (r) => r.purpose || '—' },
            {
              key: 'status',
              title: '状态',
              render: (r) =>
                (r as { processInstanceId?: string }).processInstanceId ? (
                  <ApprovalStatusBadge
                    instanceId={(r as { processInstanceId?: string }).processInstanceId}
                    status={r.status}
                  />
                ) : (
                  <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge>
                ),
            },
            {
              key: 'ops',
              title: '操作',
              width: 210,
              align: 'right',
              render: (r) => (
                <div className="flex justify-end gap-1">
                  {r.status === 'APPROVED' || r.status === 'ISSUED' ? (
                    <>
                      <Button
                        variant="outline"
                        size="sm"
                        onClick={() =>
                          setPrintState({
                            open: true,
                            bizType: 'CERTIFICATE',
                            bizId: r.id,
                            title: `证明套打预览 · ${r.requestNo || `#${r.id}`}`,
                          })
                        }
                      >
                        <IconPrinter className="size-3" />套打
                      </Button>
                      <Button variant="outline" size="sm" onClick={() => handleDownloadCertPdf(r)}>
                        <IconDownload className="size-3" />PDF
                      </Button>
                    </>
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
            { key: 'branch', title: '支行', render: (r) => r.bankBranch || r.branchName || '—' },
            {
              key: 'no',
              title: '卡号',
              render: (r) => {
                const maskedCard = r.accountNo || r.cardNo;
                return maskedCard ? (
                  <SensitiveRevealText
                    masked={maskedCard}
                    canReveal
                    onReveal={async () => {
                      const data = await hrEssApi.getMyProfileSensitive();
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
            { key: 'rel', title: '关系', render: (r) => formatRelationshipLabel(r.relationship) },
            {
              key: 'phone',
              title: '联系电话',
              render: (r) =>
                r.phone ? (
                  <SensitiveRevealText
                    masked={r.phone}
                    canReveal
                    onReveal={async () => {
                      const data = await hrEssApi.getMyProfileSensitive();
                      return data.familyMembers?.find((m) => m.id === r.id)?.phone;
                    }}
                  />
                ) : (
                  '—'
                ),
            },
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
            { key: 'type', title: '类型', render: (r) => formatContractTypeLabel(r.contractType) },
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
            { key: 'type', title: '扣除项目', render: (r) => formatTaxDeductionTypeLabel(String(r.deductionType ?? '')) },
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

      <PrintPreviewModal
        open={printState.open}
        onOpenChange={(open) => setPrintState((prev) => ({ ...prev, open }))}
        bizType={printState.bizType}
        bizId={printState.bizId}
        title={printState.title}
      />
    </div>
  );
}

import React, { useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCheck, IconPlus, IconRefresh, IconSend, IconSettings } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrRelationsApi } from '@/services/hr/relations';
import type { HrGrievanceVO, HrLaborDisputeVO, HrWorkInjuryVO } from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

export default function HrEmployeeRelationPage({ defaultTab = 'grievances' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['grievances', 'disputes', 'work-injuries']);
  const [disputeDrawerId, setDisputeDrawerId] = useState<number | null>(null);
  const [disputeInnerTab, setDisputeInnerTab] = useState('mediations');
  const [injuryDrawerId, setInjuryDrawerId] = useState<number | null>(null);
  const [injuryInnerTab, setInjuryInnerTab] = useState('investigations');

  // 申诉处理弹窗
  const [grievanceTarget, setGrievanceTarget] = useState<HrGrievanceVO | null>(null);
  const [grievanceActionForm, setGrievanceActionForm] = useState({
    action: 'accept' as 'accept' | 'assign' | 'investigate' | 'resolve' | 'escalate' | 'comment',
    handlerId: undefined as number | undefined,
    content: '',
  });

  // 新增劳动争议 & 子记录
  const [disputeOpen, setDisputeOpen] = useState(false);
  const [disputeForm, setDisputeForm] = useState({
    applicantEmployeeId: undefined as number | undefined,
    applicantExternalName: '',
    disputeType: 'COMPENSATION',
    claimAmount: '0',
    claimDescription: '',
  });

  const [mediationOpen, setMediationOpen] = useState(false);
  const [mediationForm, setMediationForm] = useState({ mediationDate: new Date().toISOString().slice(0, 10), location: '', processSummary: '', result: 'AGREED' });

  const [arbOpen, setArbOpen] = useState(false);
  const [arbForm, setArbForm] = useState({ arbitrationCommittee: '', caseNo: '', awardAmount: '0', awardResult: '' });

  // 新增工伤 & 子记录
  const [injuryOpen, setInjuryOpen] = useState(false);
  const [injuryForm, setInjuryForm] = useState({
    employeeId: undefined as number | undefined,
    occurredAt: '',
    location: '',
    injuryPart: '',
    injuryLevel: 'MINOR',
    eventDescription: '',
  });

  const [invOpen, setInvOpen] = useState(false);
  const [invForm, setInvForm] = useState({ investigationDate: new Date().toISOString().slice(0, 10), conclusion: '', responsibilityType: 'EMPLOYER' });

  const [treatOpen, setTreatOpen] = useState(false);
  const [treatForm, setTreatForm] = useState({ hospitalName: '', admitDate: new Date().toISOString().slice(0, 10), totalCost: '0', diagnosis: '' });

  const [compOpen, setCompOpen] = useState(false);
  const [compForm, setCompForm] = useState({ itemType: 'MEDICAL', amount: '0', remark: '' });

  const [rehabOpen, setRehabOpen] = useState(false);
  const [rehabForm, setRehabForm] = useState({ returnDate: new Date().toISOString().slice(0, 10), positionAdjustment: '', abilityAssessment: '' });

  const grievancesQuery = useQuery({
    queryKey: ['hr', 'relations', 'grievances'],
    queryFn: () => hrRelationsApi.listGrievances({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'grievances',
  });

  const disputesQuery = useQuery({
    queryKey: ['hr', 'relations', 'disputes'],
    queryFn: () => hrRelationsApi.listDisputes({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'disputes',
  });

  const disputeDetailQuery = useQuery({
    queryKey: ['hr', 'relations', 'dispute-detail', disputeDrawerId],
    queryFn: () => hrRelationsApi.getDisputeDetail(disputeDrawerId!),
    enabled: disputeDrawerId != null,
  });

  const injuriesQuery = useQuery({
    queryKey: ['hr', 'relations', 'work-injuries'],
    queryFn: () => hrRelationsApi.listWorkInjuries({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'work-injuries',
  });

  const injuryDetailQuery = useQuery({
    queryKey: ['hr', 'relations', 'work-injury-detail', injuryDrawerId],
    queryFn: () => hrRelationsApi.getWorkInjuryDetail(injuryDrawerId!),
    enabled: injuryDrawerId != null,
  });

  const invalidateRelations = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'relations'] });

  const handleGrievanceMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.actionGrievance(grievanceTarget!.grievanceId, grievanceActionForm.action, {
        handlerId: grievanceActionForm.action === 'assign' ? grievanceActionForm.handlerId : undefined,
        content: grievanceActionForm.content.trim() || undefined,
        visibleToEmployee: true,
      }),
    onSuccess: () => {
      toast.success('申诉处理已记录');
      setGrievanceTarget(null);
      setGrievanceActionForm({ action: 'accept', handlerId: undefined, content: '' });
      invalidateRelations();
    },
    onError: (err) => toast.error(getErrorMessage(err, '申诉处理失败')),
  });

  const createDisputeMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.createDispute({
        applicantEmployeeId: disputeForm.applicantEmployeeId,
        applicantExternalName: disputeForm.applicantExternalName.trim() || undefined,
        disputeType: disputeForm.disputeType,
        claimAmount: Number(disputeForm.claimAmount) || 0,
        claimDescription: disputeForm.claimDescription.trim(),
      }),
    onSuccess: () => {
      toast.success('劳动争议已立案登记');
      setDisputeOpen(false);
      setDisputeForm({ applicantEmployeeId: undefined, applicantExternalName: '', disputeType: 'COMPENSATION', claimAmount: '0', claimDescription: '' });
      invalidateRelations();
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记劳动争议失败')),
  });

  const submitDisputeMutation = useMutation({
    mutationFn: (id: number) => hrRelationsApi.submitDispute(id),
    onSuccess: () => { toast.success('劳动争议已提交流程处理'); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '提交失败')),
  });

  const closeDisputeMutation = useMutation({
    mutationFn: (id: number) => hrRelationsApi.closeDispute(id, '已结案归档'),
    onSuccess: () => { toast.success('争议已结案'); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '结案失败')),
  });

  const createMediationMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.createMediation(disputeDrawerId!, {
        mediationDate: mediationForm.mediationDate,
        location: mediationForm.location.trim() || undefined,
        processSummary: mediationForm.processSummary.trim(),
        result: mediationForm.result,
      }),
    onSuccess: () => {
      toast.success('调解记录已添加');
      setMediationOpen(false);
      setMediationForm({ mediationDate: new Date().toISOString().slice(0, 10), location: '', processSummary: '', result: 'AGREED' });
      invalidateRelations();
    },
    onError: (err) => toast.error(getErrorMessage(err, '添加调解记录失败')),
  });

  const createArbMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.createArbitration(disputeDrawerId!, {
        arbitrationCommittee: arbForm.arbitrationCommittee.trim(),
        caseNo: arbForm.caseNo.trim(),
        awardAmount: Number(arbForm.awardAmount) || 0,
        awardResult: arbForm.awardResult.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('仲裁记录已添加');
      setArbOpen(false);
      setArbForm({ arbitrationCommittee: '', caseNo: '', awardAmount: '0', awardResult: '' });
      invalidateRelations();
    },
    onError: (err) => toast.error(getErrorMessage(err, '添加仲裁记录失败')),
  });

  const createInjuryMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.createWorkInjury({
        employeeId: injuryForm.employeeId,
        occurredAt: injuryForm.occurredAt.length === 16 ? `${injuryForm.occurredAt}:00` : injuryForm.occurredAt,
        location: injuryForm.location.trim(),
        injuryPart: injuryForm.injuryPart.trim() || undefined,
        injuryLevel: injuryForm.injuryLevel,
        eventDescription: injuryForm.eventDescription.trim(),
      }),
    onSuccess: () => {
      toast.success('工伤事件已登记');
      setInjuryOpen(false);
      setInjuryForm({ employeeId: undefined, occurredAt: '', location: '', injuryPart: '', injuryLevel: 'MINOR', eventDescription: '' });
      invalidateRelations();
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记工伤失败')),
  });

  const submitInjuryMutation = useMutation({
    mutationFn: (id: number) => hrRelationsApi.submitWorkInjuryDetermination(id),
    onSuccess: () => { toast.success('工伤认定申请已提交审批'); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '提交认定失败')),
  });

  const closeInjuryMutation = useMutation({
    mutationFn: (id: number) => hrRelationsApi.closeWorkInjury(id, '已结案'),
    onSuccess: () => { toast.success('工伤案件已结案'); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '结案失败')),
  });

  const createInvMutation = useMutation({
    mutationFn: () => hrRelationsApi.createInvestigation(injuryDrawerId!, invForm),
    onSuccess: () => { toast.success('事故调查已登记'); setInvOpen(false); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '登记调查失败')),
  });

  const createTreatMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.createTreatment(injuryDrawerId!, {
        hospitalName: treatForm.hospitalName.trim(),
        admitDate: treatForm.admitDate,
        totalCost: Number(treatForm.totalCost) || 0,
        diagnosis: treatForm.diagnosis.trim(),
      }),
    onSuccess: () => { toast.success('医疗救治记录已登记'); setTreatOpen(false); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '登记医疗记录失败')),
  });

  const createCompMutation = useMutation({
    mutationFn: () =>
      hrRelationsApi.createCompensation(injuryDrawerId!, {
        itemType: compForm.itemType,
        amount: Number(compForm.amount) || 0,
        remark: compForm.remark.trim() || undefined,
      }),
    onSuccess: () => { toast.success('工伤赔付项已登记'); setCompOpen(false); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '登记赔付失败')),
  });

  const markPaidMutation = useMutation({
    mutationFn: (compId: number) => hrRelationsApi.markCompensationPaid(injuryDrawerId!, compId),
    onSuccess: () => { toast.success('已标记为已支付'); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '标记支付失败')),
  });

  const createRehabMutation = useMutation({
    mutationFn: () => hrRelationsApi.createRehabilitation(injuryDrawerId!, rehabForm),
    onSuccess: () => { toast.success('康复跟踪计划已登记'); setRehabOpen(false); invalidateRelations(); },
    onError: (err) => toast.error(getErrorMessage(err, '登记康复计划失败')),
  });

  const grievanceColumns = useMemo<DataTableColumn<HrGrievanceVO>[]>(
    () => [
      { key: 'no', title: '申诉编号', width: 140, render: (r) => r.grievanceNo || `#${r.grievanceId}` },
      { key: 'subject', title: '申诉主题', render: (r) => <span className="font-medium">{r.subject}</span> },
      { key: 'type', title: '分类', width: 110, render: (r) => r.grievanceType || '—' },
      { key: 'anon', title: '匿名', width: 75, render: (r) => (r.anonymousFlag === 1 ? <Badge tone="purple">匿名</Badge> : '实名') },
      { key: 'handler', title: '当前处理人', render: (r) => r.handlerName || '待指派' },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
      {
        key: 'ops',
        title: '操作',
        width: 96,
        align: 'right',
        render: (r) => (
          <Button variant="outline" size="sm" onClick={() => setGrievanceTarget(r)}>
            <IconSettings className="size-3" stroke={1.75} />
            处理
          </Button>
        ),
      },
    ],
    [],
  );

  const disputeColumns = useMemo<DataTableColumn<HrLaborDisputeVO>[]>(
    () => [
      { key: 'no', title: '争议编号', width: 145, render: (r) => r.disputeNo || `#${r.id}` },
      { key: 'applicant', title: '申请人', render: (r) => r.applicantExternalName || (r.applicantEmployeeId ? `员工 #${r.applicantEmployeeId}` : '—') },
      { key: 'type', title: '争议类型', render: (r) => r.disputeType || '—' },
      { key: 'claim', title: '标的金额', width: 120, align: 'right', render: (r) => formatMoney(r.claimAmount) },
      { key: 'opened', title: '立案日期', width: 110, render: (r) => formatDateText(r.openedAt) },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  const injuryColumns = useMemo<DataTableColumn<HrWorkInjuryVO>[]>(
    () => [
      { key: 'no', title: '工伤单号', width: 145, render: (r) => r.injuryNo || `#${r.id}` },
      { key: 'emp', title: '涉事员工', render: (r) => <span className="font-medium">{r.employeeName || `#${r.employeeId ?? '-'}`}</span> },
      { key: 'date', title: '事故日期', width: 110, render: (r) => formatDateText(r.injuryDate) },
      { key: 'loc', title: '发生地点', render: (r) => r.injuryLocation || '—' },
      { key: 'sev', title: '严重程度', width: 95, render: (r) => r.severity || '—' },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  const disputeDetail = disputeDetailQuery.data;
  const injuryDetail = injuryDetailQuery.data;

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="员工关系与合规"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidateRelations}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'disputes' ? (
              <Button size="sm" onClick={() => setDisputeOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                立案登记争议
              </Button>
            ) : null}
            {activeTab === 'work-injuries' ? (
              <Button size="sm" onClick={() => setInjuryOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                登记工伤事故
              </Button>
            ) : null}
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="grievances">员工申诉（回避隔离）</TabsTrigger>
          <TabsTrigger value="disputes">劳动争议与调解仲裁</TabsTrigger>
          <TabsTrigger value="work-injuries">工伤调查与医疗赔付</TabsTrigger>
        </TabsList>

        <TabsContent value="grievances" className="p-4">
          <DataTablePro columns={grievanceColumns} data={grievancesQuery.data?.items ?? []} rowKey={(r) => r.grievanceId} loading={grievancesQuery.isLoading} />
        </TabsContent>

        <TabsContent value="disputes" className="p-4">
          <DataTablePro
            columns={disputeColumns}
            data={disputesQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={disputesQuery.isLoading}
            onRowClick={(row) => {
              setDisputeInnerTab('mediations');
              setDisputeDrawerId(row.id);
            }}
          />
        </TabsContent>

        <TabsContent value="work-injuries" className="p-4">
          <DataTablePro
            columns={injuryColumns}
            data={injuriesQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={injuriesQuery.isLoading}
            onRowClick={(row) => {
              setInjuryInnerTab('investigations');
              setInjuryDrawerId(row.id);
            }}
          />
        </TabsContent>
      </Tabs>

      {/* 劳动争议抽屉 */}
      <DetailDrawer
        open={disputeDrawerId != null}
        onOpenChange={(open) => { if (!open) setDisputeDrawerId(null); }}
        size="xl"
        approvalInstanceId={(disputeDetail?.dispute as { processInstanceId?: string } | undefined)?.processInstanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['hr'] })}
        title={disputeDetail?.dispute?.disputeNo || '劳动争议全案抽屉'}
        description={disputeDetail?.dispute?.claimDescription || ''}
        footer={
          disputeDetail?.dispute ? (
            <>
              {['REGISTERED', 'MEDIATED'].includes(disputeDetail.dispute.status) ? (
                <Button size="sm" onClick={() => submitDisputeMutation.mutate(disputeDetail.dispute.id)}>
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交争议审批流
                </Button>
              ) : null}
              {disputeDetail.dispute.status !== 'CLOSED' ? (
                <Button variant="outline" size="sm" onClick={() => closeDisputeMutation.mutate(disputeDetail.dispute.id)}>
                  结案归档
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {disputeDetail ? (
          <Tabs value={disputeInnerTab} onValueChange={(v) => setDisputeInnerTab(String(v))}>
            <TabsList className="-mx-5 mb-4">
              <TabsTrigger value="mediations">调解记录 ({disputeDetail.mediations?.length ?? 0})</TabsTrigger>
              <TabsTrigger value="arbitrations">仲裁与诉讼 ({disputeDetail.arbitrations?.length ?? 0})</TabsTrigger>
              <TabsTrigger value="evidences">证据卷宗 ({disputeDetail.evidences?.length ?? 0})</TabsTrigger>
            </TabsList>
            <TabsContent value="mediations" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setMediationOpen(true)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新增调解
                </Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'date', title: '调解日期', render: (r) => formatDateText(r.mediationDate) },
                  { key: 'med', title: '调解员', render: (r) => r.mediatorName || '—' },
                  { key: 'amt', title: '调解金额', align: 'right', render: (r) => formatMoney(r.settlementAmount) },
                  { key: 'res', title: '结果', render: (r) => r.result || '—' },
                ]}
                data={disputeDetail.mediations ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
            <TabsContent value="arbitrations" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setArbOpen(true)}>
                  <IconPlus className="size-3.5" stroke={1.75} />
                  新增仲裁
                </Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'no', title: '案号', render: (r) => r.caseNo || `#${r.id}` },
                  { key: 'date', title: '开庭日期', render: (r) => formatDateText(r.hearingDate) },
                  { key: 'amt', title: '裁决金额', align: 'right', render: (r) => formatMoney(r.awardAmount) },
                  { key: 'res', title: '裁决结果', render: (r) => r.result || '—' },
                ]}
                data={disputeDetail.arbitrations ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
            <TabsContent value="evidences">
              <DataTablePro
                columns={[
                  { key: 'name', title: '证据文件', render: (r) => r.fileName || `#${r.id}` },
                  { key: 'type', title: '类型', render: (r) => r.evidenceType || '—' },
                  { key: 'desc', title: '说明', render: (r) => r.description || '—' },
                ]}
                data={disputeDetail.evidences ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
          </Tabs>
        ) : null}
      </DetailDrawer>

      {/* 工伤抽屉 */}
      <DetailDrawer
        open={injuryDrawerId != null}
        onOpenChange={(open) => { if (!open) setInjuryDrawerId(null); }}
        size="xl"
        approvalInstanceId={(injuryDetail?.injury as { processInstanceId?: string } | undefined)?.processInstanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['hr'] })}
        title={injuryDetail?.injury?.injuryNo || '工伤全生命周期抽屉'}
        description={injuryDetail?.injury ? `${injuryDetail.injury.employeeName || ''} · 事故日 ${formatDateText(injuryDetail.injury.injuryDate)}` : ''}
        footer={
          injuryDetail?.injury ? (
            <>
              {injuryDetail.injury.status === 'REGISTERED' ? (
                <Button size="sm" onClick={() => submitInjuryMutation.mutate(injuryDetail.injury.id)}>
                  <IconSend className="size-3.5" stroke={1.75} />
                  提交工伤认定审批
                </Button>
              ) : null}
              {injuryDetail.injury.status !== 'CLOSED' ? (
                <Button variant="outline" size="sm" onClick={() => closeInjuryMutation.mutate(injuryDetail.injury.id)}>
                  结案归档
                </Button>
              ) : null}
            </>
          ) : null
        }
      >
        {injuryDetail ? (
          <Tabs value={injuryInnerTab} onValueChange={(v) => setInjuryInnerTab(String(v))}>
            <TabsList className="-mx-5 mb-4">
              <TabsTrigger value="investigations">事故调查 ({injuryDetail.investigations?.length ?? 0})</TabsTrigger>
              <TabsTrigger value="treatments">医疗救治 ({injuryDetail.treatments?.length ?? 0})</TabsTrigger>
              <TabsTrigger value="compensations">工伤赔付 ({injuryDetail.compensations?.length ?? 0})</TabsTrigger>
              <TabsTrigger value="rehab">康复跟踪 ({injuryDetail.rehabilitations?.length ?? 0})</TabsTrigger>
            </TabsList>
            <TabsContent value="investigations" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setInvOpen(true)}><IconPlus className="size-3.5" />新增调查</Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'date', title: '调查日期', render: (r) => formatDateText(r.investigationDate) },
                  { key: 'who', title: '调查人', render: (r) => r.investigatorName || '—' },
                  { key: 'cause', title: '原因分析', render: (r) => r.causeAnalysis || '—' },
                  { key: 'con', title: '结论', render: (r) => r.conclusion || '—' },
                ]}
                data={injuryDetail.investigations ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
            <TabsContent value="treatments" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setTreatOpen(true)}><IconPlus className="size-3.5" />新增救治</Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'date', title: '就诊日期', render: (r) => formatDateText(r.treatmentDate) },
                  { key: 'hosp', title: '医院', render: (r) => r.hospitalName || '—' },
                  { key: 'diag', title: '诊断', render: (r) => r.diagnosis || '—' },
                  { key: 'cost', title: '医疗费', align: 'right', render: (r) => formatMoney(r.medicalCost) },
                ]}
                data={injuryDetail.treatments ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
            <TabsContent value="compensations" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setCompOpen(true)}><IconPlus className="size-3.5" />新增赔付</Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'type', title: '赔付项', render: (r) => r.compensationType || '—' },
                  { key: 'amt', title: '金额', align: 'right', render: (r) => formatMoney(r.amount) },
                  { key: 'paid', title: '支付状态', render: (r) => <Badge tone={r.paidFlag === 1 ? 'success' : 'warning'}>{r.paidFlag === 1 ? '已支付' : '待支付'}</Badge> },
                  {
                    key: 'ops',
                    title: '操作',
                    width: 100,
                    align: 'right',
                    render: (r) =>
                      r.paidFlag !== 1 ? (
                        <Button variant="outline" size="sm" onClick={() => markPaidMutation.mutate(r.id)}>
                          <IconCheck className="size-3" stroke={1.75} />
                          标记已付
                        </Button>
                      ) : null,
                  },
                ]}
                data={injuryDetail.compensations ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
            <TabsContent value="rehab" className="space-y-2">
              <div className="flex justify-end">
                <Button size="sm" variant="outline" onClick={() => setRehabOpen(true)}><IconPlus className="size-3.5" />新增康复</Button>
              </div>
              <DataTablePro
                columns={[
                  { key: 'plan', title: '康复计划', render: (r) => r.planName || '—' },
                  { key: 'period', title: '起止日期', render: (r) => `${formatDateText(r.startDate)} ~ ${formatDateText(r.endDate)}` },
                  { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                ]}
                data={injuryDetail.rehabilitations ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
          </Tabs>
        ) : null}
      </DetailDrawer>

      {/* 申诉处理弹窗 */}
      <Dialog open={grievanceTarget != null} onOpenChange={(o) => { if (!o) setGrievanceTarget(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>处理员工申诉 · {grievanceTarget?.grievanceNo || `#${grievanceTarget?.grievanceId}`}</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">处理动作</label>
              <Select
                value={grievanceActionForm.action}
                onValueChange={(v) => setGrievanceActionForm((p) => ({ ...p, action: v as typeof p.action }))}
              >
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="accept">受理申诉</SelectItem>
                  <SelectItem value="assign">指派处理人</SelectItem>
                  <SelectItem value="investigate">转入调查</SelectItem>
                  <SelectItem value="resolve">出具处理结论</SelectItem>
                  <SelectItem value="escalate">升级上报</SelectItem>
                  <SelectItem value="comment">补充说明</SelectItem>
                </SelectContent>
              </Select>
            </div>
            {grievanceActionForm.action === 'assign' ? (
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">指派处理人 *</label>
                <UnifiedOrgPicker
                  mode="user"
                  value={grievanceActionForm.handlerId}
                  onChange={(val) => setGrievanceActionForm((p) => ({ ...p, handlerId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
            ) : null}
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">处理意见 / 结论</label>
              <Textarea value={grievanceActionForm.content} onChange={(e) => setGrievanceActionForm((p) => ({ ...p, content: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setGrievanceTarget(null)}>取消</Button>
            <Button size="sm" disabled={handleGrievanceMutation.isPending} onClick={() => handleGrievanceMutation.mutate()}>提交处理</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 立案劳动争议 */}
      <Dialog open={disputeOpen} onOpenChange={setDisputeOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>劳动争议立案登记</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">在职/离职员工</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={disputeForm.applicantEmployeeId}
                  onChange={(val) => setDisputeForm((p) => ({ ...p, applicantEmployeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">外部申请人姓名</label>
                <Input value={disputeForm.applicantExternalName} onChange={(e) => setDisputeForm((p) => ({ ...p, applicantExternalName: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">争议类型</label>
                <Select value={disputeForm.disputeType} onValueChange={(v) => setDisputeForm((p) => ({ ...p, disputeType: String(v ?? 'COMPENSATION') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="COMPENSATION">薪资/补偿金争议</SelectItem>
                    <SelectItem value="TERMINATION">解除劳动合同争议</SelectItem>
                    <SelectItem value="OVERTIME">加班费争议</SelectItem>
                    <SelectItem value="OTHER">其他争议</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">争议标的金额（元）</label>
                <Input type="number" min={0} value={disputeForm.claimAmount} onChange={(e) => setDisputeForm((p) => ({ ...p, claimAmount: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">诉求简述 *</label>
              <Textarea value={disputeForm.claimDescription} onChange={(e) => setDisputeForm((p) => ({ ...p, claimDescription: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setDisputeOpen(false)}>取消</Button>
            <Button size="sm" disabled={!disputeForm.claimDescription.trim() || createDisputeMutation.isPending} onClick={() => createDisputeMutation.mutate()}>立案保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增调解 */}
      <Dialog open={mediationOpen} onOpenChange={setMediationOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>登记调解记录</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">调解日期</label>
                <Input type="date" value={mediationForm.mediationDate} onChange={(e) => setMediationForm((p) => ({ ...p, mediationDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">调解结果</label>
                <Select value={mediationForm.result} onValueChange={(v) => setMediationForm((p) => ({ ...p, result: String(v ?? 'AGREED') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="AGREED">达成和解</SelectItem>
                    <SelectItem value="FAILED">调解未果</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">过程纪要 *</label>
              <Textarea value={mediationForm.processSummary} onChange={(e) => setMediationForm((p) => ({ ...p, processSummary: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setMediationOpen(false)}>取消</Button>
            <Button size="sm" disabled={!mediationForm.processSummary.trim() || createMediationMutation.isPending} onClick={() => createMediationMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增仲裁 */}
      <Dialog open={arbOpen} onOpenChange={setArbOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>登记仲裁与诉讼记录</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">仲裁委 / 法院 *</label>
                <Input value={arbForm.arbitrationCommittee} onChange={(e) => setArbForm((p) => ({ ...p, arbitrationCommittee: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">案号 *</label>
                <Input value={arbForm.caseNo} onChange={(e) => setArbForm((p) => ({ ...p, caseNo: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">裁决金额（元）</label>
                <Input type="number" min={0} value={arbForm.awardAmount} onChange={(e) => setArbForm((p) => ({ ...p, awardAmount: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">裁决结果</label>
                <Input value={arbForm.awardResult} onChange={(e) => setArbForm((p) => ({ ...p, awardResult: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setArbOpen(false)}>取消</Button>
            <Button size="sm" disabled={!arbForm.arbitrationCommittee.trim() || !arbForm.caseNo.trim() || createArbMutation.isPending} onClick={() => createArbMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 登记工伤 */}
      <Dialog open={injuryOpen} onOpenChange={setInjuryOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>登记工伤事故</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">涉事员工 *</label>
                <UnifiedOrgPicker
                  mode="employee"
                  value={injuryForm.employeeId}
                  onChange={(val) => setInjuryForm((p) => ({ ...p, employeeId: typeof val === 'number' ? val : undefined }))}
                />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">事故时间 *</label>
                <Input type="datetime-local" value={injuryForm.occurredAt} onChange={(e) => setInjuryForm((p) => ({ ...p, occurredAt: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">发生地点 *</label>
                <Input value={injuryForm.location} onChange={(e) => setInjuryForm((p) => ({ ...p, location: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">受伤部位</label>
                <Input value={injuryForm.injuryPart} onChange={(e) => setInjuryForm((p) => ({ ...p, injuryPart: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">事故经过 *</label>
              <Textarea value={injuryForm.eventDescription} onChange={(e) => setInjuryForm((p) => ({ ...p, eventDescription: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setInjuryOpen(false)}>取消</Button>
            <Button size="sm" disabled={!injuryForm.employeeId || !injuryForm.occurredAt || !injuryForm.location.trim() || !injuryForm.eventDescription.trim() || createInjuryMutation.isPending} onClick={() => createInjuryMutation.mutate()}>保存工伤</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 工伤调查/救治/赔付/康复弹窗 */}
      <Dialog open={invOpen} onOpenChange={setInvOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增事故调查</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <Input type="date" value={invForm.investigationDate} onChange={(e) => setInvForm((p) => ({ ...p, investigationDate: e.target.value }))} />
            <Textarea value={invForm.conclusion} onChange={(e) => setInvForm((p) => ({ ...p, conclusion: e.target.value }))} placeholder="调查结论 *" />
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setInvOpen(false)}>取消</Button>
            <Button size="sm" disabled={!invForm.conclusion.trim() || createInvMutation.isPending} onClick={() => createInvMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={treatOpen} onOpenChange={setTreatOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增医疗救治记录</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <Input value={treatForm.hospitalName} onChange={(e) => setTreatForm((p) => ({ ...p, hospitalName: e.target.value }))} placeholder="就诊医院 *" />
            <div className="grid grid-cols-2 gap-3">
              <Input type="date" value={treatForm.admitDate} onChange={(e) => setTreatForm((p) => ({ ...p, admitDate: e.target.value }))} />
              <Input type="number" min={0} value={treatForm.totalCost} onChange={(e) => setTreatForm((p) => ({ ...p, totalCost: e.target.value }))} placeholder="医疗费用" />
            </div>
            <Textarea value={treatForm.diagnosis} onChange={(e) => setTreatForm((p) => ({ ...p, diagnosis: e.target.value }))} placeholder="诊断意见 *" />
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setTreatOpen(false)}>取消</Button>
            <Button size="sm" disabled={!treatForm.hospitalName.trim() || !treatForm.diagnosis.trim() || createTreatMutation.isPending} onClick={() => createTreatMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={compOpen} onOpenChange={setCompOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增工伤赔付项</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <Select value={compForm.itemType} onValueChange={(v) => setCompForm((p) => ({ ...p, itemType: String(v ?? 'MEDICAL') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="MEDICAL">医疗补助</SelectItem>
                  <SelectItem value="DISABILITY">伤残补助</SelectItem>
                  <SelectItem value="NURSING">护理补贴</SelectItem>
                </SelectContent>
              </Select>
              <Input type="number" min={0} value={compForm.amount} onChange={(e) => setCompForm((p) => ({ ...p, amount: e.target.value }))} placeholder="金额" />
            </div>
            <Input value={compForm.remark} onChange={(e) => setCompForm((p) => ({ ...p, remark: e.target.value }))} placeholder="备注" />
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCompOpen(false)}>取消</Button>
            <Button size="sm" disabled={createCompMutation.isPending} onClick={() => createCompMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={rehabOpen} onOpenChange={setRehabOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增康复跟踪</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <Input type="date" value={rehabForm.returnDate} onChange={(e) => setRehabForm((p) => ({ ...p, returnDate: e.target.value }))} />
            <Input value={rehabForm.positionAdjustment} onChange={(e) => setRehabForm((p) => ({ ...p, positionAdjustment: e.target.value }))} placeholder="岗位调整方案" />
            <Textarea value={rehabForm.abilityAssessment} onChange={(e) => setRehabForm((p) => ({ ...p, abilityAssessment: e.target.value }))} placeholder="劳动能力评估说明" />
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setRehabOpen(false)}>取消</Button>
            <Button size="sm" disabled={createRehabMutation.isPending} onClick={() => createRehabMutation.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

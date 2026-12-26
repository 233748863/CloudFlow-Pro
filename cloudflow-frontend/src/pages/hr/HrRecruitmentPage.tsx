import React, { useMemo, useState } from 'react';
import { useRouteTab } from '@/hooks/useRouteTab';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconCalendarPlus,
  IconCheck,
  IconPlus,
  IconRefresh,
  IconSend,
  IconTrash,
  IconUserPlus,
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
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrPeopleOrgApi } from '@/services/hr/peopleOrg';
import { hrRecruitmentApi } from '@/services/hr/recruitment';
import type {
  HrCandidateVO,
  HrOfferVO,
  HrRecruitmentChannelVO,
  HrRecruitmentRequisitionVO,
  HrReferralVO,
} from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

export default function HrRecruitmentPage({ defaultTab = 'requisitions' }: { defaultTab?: string } = {}) {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useRouteTab(defaultTab, ['requisitions', 'candidates', 'offers', 'channels', 'referrals']);
  const [selectedCandidate, setSelectedCandidate] = useState<HrCandidateVO | null>(null);

  const [reqDialogOpen, setReqDialogOpen] = useState(false);
  const [reqForm, setReqForm] = useState({ title: '', deptId: undefined as number | undefined, headcount: '1', expectedOnboardDate: '' });

  const [candOpen, setCandOpen] = useState(false);
  const [candForm, setCandForm] = useState({ name: '', phone: '', email: '', source: 'DIRECT', requisitionId: '' });

  const [interviewOpen, setInterviewOpen] = useState(false);
  const [interviewForm, setInterviewForm] = useState({
    interviewRound: '一面',
    interviewType: 'ONSITE',
    interviewTime: '',
    location: '',
    interviewerIds: [] as number[],
  });

  const [offerOpen, setOfferOpen] = useState(false);
  const [offerForm, setOfferForm] = useState({ candidateId: '', salary: '', expectedArrivalDate: '', expireDate: '', offerContent: '' });

  const [channelOpen, setChannelOpen] = useState(false);
  const [channelForm, setChannelForm] = useState({ channelCode: '', channelName: '', channelType: 'JOB_BOARD', costAmount: '0' });

  const [referralOpen, setReferralOpen] = useState(false);
  const [referralForm, setReferralForm] = useState({ candidateName: '', contactPhone: '', email: '', targetPositionId: '', referralReason: '' });

  const [screenReferral, setScreenReferral] = useState<HrReferralVO | null>(null);
  const [screenForm, setScreenForm] = useState({ accepted: 'true', reason: '' });

  const requisitionsQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'requisitions'],
    queryFn: () => hrRecruitmentApi.listRequisitions({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'requisitions' || candOpen,
  });

  const candidatesQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'candidates'],
    queryFn: () => hrRecruitmentApi.listCandidates({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'candidates' || offerOpen,
  });

  const offersQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'offers'],
    queryFn: () => hrRecruitmentApi.listOffers(),
    enabled: activeTab === 'offers',
  });

  const channelsQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'channels'],
    queryFn: () => hrRecruitmentApi.listChannels(),
    enabled: activeTab === 'channels',
  });

  const referralsQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'referrals'],
    queryFn: () => hrRecruitmentApi.listReferrals({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'referrals',
  });

  const positionsQuery = useQuery({
    queryKey: ['hr', 'positions', 'all'],
    queryFn: () => hrPeopleOrgApi.listPositions(),
    enabled: referralOpen,
  });

  const candidateInterviewsQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'interviews', selectedCandidate?.id],
    queryFn: () => hrRecruitmentApi.listInterviews({ candidateId: selectedCandidate!.id }),
    enabled: selectedCandidate != null,
  });

  const invalidateRecruitment = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'recruitment'] });

  const createReqMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.createRequisition({
        title: reqForm.title.trim(),
        deptId: reqForm.deptId,
        headcount: Number(reqForm.headcount) || 1,
        expectedOnboardDate: reqForm.expectedOnboardDate || undefined,
      }),
    onSuccess: () => {
      toast.success('招聘需求已创建');
      setReqDialogOpen(false);
      setReqForm({ title: '', deptId: undefined, headcount: '1', expectedOnboardDate: '' });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建招聘需求失败')),
  });

  const reqActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'cancel' | 'complete' }) =>
      hrRecruitmentApi.changeRequisitionStatus(id, action),
    onSuccess: () => { toast.success('招聘需求状态已更新'); invalidateRecruitment(); },
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const createCandMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.createCandidate({
        name: candForm.name.trim(),
        phone: candForm.phone.trim() || undefined,
        email: candForm.email.trim() || undefined,
        source: candForm.source,
        requisitionId: candForm.requisitionId ? Number(candForm.requisitionId) : undefined,
      }),
    onSuccess: () => {
      toast.success('候选人已入库');
      setCandOpen(false);
      setCandForm({ name: '', phone: '', email: '', source: 'DIRECT', requisitionId: '' });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建候选人失败')),
  });

  const updateCandStatusMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) => hrRecruitmentApi.updateCandidateStatus(id, status),
    onSuccess: (_, vars) => {
      toast.success('候选人阶段已更新');
      setSelectedCandidate((prev) => (prev && prev.id === vars.id ? { ...prev, status: vars.status } : prev));
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新阶段失败')),
  });

  const createInterviewMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.createInterview({
        candidateId: selectedCandidate!.id,
        interviewRound: interviewForm.interviewRound,
        interviewType: interviewForm.interviewType,
        interviewTime: interviewForm.interviewTime.length === 16 ? `${interviewForm.interviewTime}:00` : interviewForm.interviewTime,
        location: interviewForm.location.trim() || undefined,
        interviewerIds: interviewForm.interviewerIds,
      }),
    onSuccess: () => {
      toast.success('面试日程已安排');
      setInterviewOpen(false);
      setInterviewForm({ interviewRound: '一面', interviewType: 'ONSITE', interviewTime: '', location: '', interviewerIds: [] });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '安排面试失败')),
  });

  const createOfferMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.createOffer({
        candidateId: Number(offerForm.candidateId),
        salary: Number(offerForm.salary) || 0,
        expectedArrivalDate: offerForm.expectedArrivalDate || undefined,
        expireDate: offerForm.expireDate || undefined,
        offerContent: offerForm.offerContent.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('Offer 草稿已生成');
      setOfferOpen(false);
      setOfferForm({ candidateId: '', salary: '', expectedArrivalDate: '', expireDate: '', offerContent: '' });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '生成 Offer 失败')),
  });

  const offerActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'accept' | 'decline' | 'cancel' }) =>
      hrRecruitmentApi.changeOfferStatus(id, action),
    onSuccess: () => { toast.success('Offer 状态已更新'); invalidateRecruitment(); },
    onError: (err) => toast.error(getErrorMessage(err, '更新 Offer 状态失败')),
  });

  const convertOfferMutation = useMutation({
    mutationFn: (offerId: number) => hrRecruitmentApi.convertOfferToOnboarding(offerId),
    onSuccess: () => { toast.success('已一键转入职申请'); invalidateRecruitment(); },
    onError: (err) => toast.error(getErrorMessage(err, 'Offer 转入职失败')),
  });

  const createChannelMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.createChannel({
        channelCode: channelForm.channelCode.trim(),
        channelName: channelForm.channelName.trim(),
        channelType: channelForm.channelType,
        costAmount: Number(channelForm.costAmount) || 0,
        status: 'ACTIVE',
      }),
    onSuccess: () => {
      toast.success('招聘渠道已创建');
      setChannelOpen(false);
      setChannelForm({ channelCode: '', channelName: '', channelType: 'JOB_BOARD', costAmount: '0' });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建渠道失败')),
  });

  const deleteChannelMutation = useMutation({
    mutationFn: (id: number) => hrRecruitmentApi.deleteChannel(id),
    onSuccess: () => { toast.success('招聘渠道已删除'); invalidateRecruitment(); },
    onError: (err) => toast.error(getErrorMessage(err, '删除渠道失败')),
  });

  const submitReferralMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.submitReferral({
        candidateName: referralForm.candidateName.trim(),
        contactPhone: referralForm.contactPhone.trim() || undefined,
        email: referralForm.email.trim() || undefined,
        targetPositionId: Number(referralForm.targetPositionId),
        resumeFileId: 1,
        referralReason: referralForm.referralReason.trim() || undefined,
      }),
    onSuccess: () => {
      toast.success('员工内推已提交');
      setReferralOpen(false);
      setReferralForm({ candidateName: '', contactPhone: '', email: '', targetPositionId: '', referralReason: '' });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交内推失败')),
  });

  const screenReferralMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.screenReferral(screenReferral!.referralId, {
        version: 0,
        accepted: screenForm.accepted === 'true',
        reason: screenForm.reason.trim(),
      }),
    onSuccess: () => {
      toast.success('内推初筛结论已记录');
      setScreenReferral(null);
      setScreenForm({ accepted: 'true', reason: '' });
      invalidateRecruitment();
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交初筛失败')),
  });

  const reqColumns = useMemo<DataTableColumn<HrRecruitmentRequisitionVO>[]>(
    () => [
      { key: 'no', title: '需求编号', width: 140, render: (r) => <span className="tabular-nums">{r.requisitionNo || `#${r.id}`}</span> },
      { key: 'title', title: '招聘职位', render: (r) => <span className="font-medium">{r.title}</span> },
      { key: 'dept', title: '需求部门', render: (r) => r.deptName || '—' },
      { key: 'hc', title: '人数进度', width: 100, align: 'right', render: (r) => <span className="tabular-nums">{r.hiredCount ?? 0} / {r.headcount}</span> },
      { key: 'date', title: '期望到岗', width: 110, render: (r) => formatDateText(r.expectedOnboardDate) },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
      {
        key: 'ops',
        title: '操作',
        width: 180,
        align: 'right',
        render: (r) => (
          <div className="flex justify-end gap-1">
            {r.status === 'DRAFT' || r.status === 'REJECTED' ? (
              <Button variant="outline" size="sm" onClick={() => reqActionMutation.mutate({ id: r.id, action: 'submit' })}>
                <IconSend className="size-3" stroke={1.75} />
                提审
              </Button>
            ) : null}
            {r.status === 'APPROVED' || r.status === 'RECRUITING' ? (
              <Button variant="outline" size="sm" onClick={() => reqActionMutation.mutate({ id: r.id, action: 'complete' })}>
                <IconCheck className="size-3" stroke={1.75} />
                完成
              </Button>
            ) : null}
            {['DRAFT', 'SUBMITTED', 'APPROVING'].includes(r.status) ? (
              <Button variant="ghost" size="sm" onClick={() => reqActionMutation.mutate({ id: r.id, action: 'cancel' })}>撤回</Button>
            ) : null}
          </div>
        ),
      },
    ],
    [reqActionMutation],
  );

  const candidateColumns = useMemo<DataTableColumn<HrCandidateVO>[]>(
    () => [
      { key: 'name', title: '候选人', render: (r) => <span className="font-medium">{r.name}</span> },
      { key: 'phone', title: '联系方式', render: (r) => r.phone || r.email || '—' },
      { key: 'source', title: '渠道来源', render: (r) => r.source || '—' },
      { key: 'stage', title: '当前阶段', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
      { key: 'time', title: '投递时间', width: 120, render: (r) => formatDateText(r.createTime) },
    ],
    [],
  );

  const offerColumns = useMemo<DataTableColumn<HrOfferVO>[]>(
    () => [
      { key: 'no', title: 'Offer 编号', width: 140, render: (r) => r.offerNo || `#${r.id}` },
      { key: 'name', title: '候选人', render: (r) => <span className="font-medium">{r.candidateName || `#${r.candidateId}`}</span> },
      { key: 'salary', title: '拟定基本薪资', width: 130, align: 'right', render: (r) => formatMoney(r.baseSalary) },
      { key: 'date', title: '预计入职', width: 110, render: (r) => formatDateText(r.expectedJoinDate) },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
      {
        key: 'ops',
        title: '操作',
        width: 210,
        align: 'right',
        render: (r) => (
          <div className="flex justify-end gap-1">
            {r.status === 'DRAFT' ? (
              <Button variant="outline" size="sm" onClick={() => offerActionMutation.mutate({ id: r.id, action: 'submit' })}>提审</Button>
            ) : null}
            {r.status === 'APPROVED' || r.status === 'SENT' ? (
              <>
                <Button variant="outline" size="sm" onClick={() => offerActionMutation.mutate({ id: r.id, action: 'accept' })}>接受</Button>
                <Button variant="ghost" size="sm" onClick={() => offerActionMutation.mutate({ id: r.id, action: 'decline' })}>拒绝</Button>
              </>
            ) : null}
            {r.status === 'ACCEPTED' || r.status === 'APPROVED' ? (
              <Button variant="outline" size="sm" onClick={() => convertOfferMutation.mutate(r.id)}>
                <IconUserPlus className="size-3" stroke={1.75} />
                转入职
              </Button>
            ) : null}
          </div>
        ),
      },
    ],
    [convertOfferMutation, offerActionMutation],
  );

  const channelColumns = useMemo<DataTableColumn<HrRecruitmentChannelVO>[]>(
    () => [
      { key: 'code', title: '渠道编码', width: 120, render: (r) => r.channelCode },
      { key: 'name', title: '渠道名称', render: (r) => <span className="font-medium">{r.channelName}</span> },
      { key: 'type', title: '类型', render: (r) => r.channelType || '—' },
      { key: 'budget', title: '预算', width: 120, align: 'right', render: (r) => formatMoney(r.costBudget) },
      {
        key: 'ops',
        title: '操作',
        width: 75,
        align: 'right',
        render: (r) => (
          <Button variant="ghost" size="sm" onClick={() => deleteChannelMutation.mutate(r.id)}>
            <IconTrash className="size-3.5 text-destructive" stroke={1.75} />
          </Button>
        ),
      },
    ],
    [deleteChannelMutation],
  );

  const referralColumns = useMemo<DataTableColumn<HrReferralVO>[]>(
    () => [
      { key: 'no', title: '推荐单号', width: 140, render: (r) => r.referralNo || `#${r.referralId}` },
      { key: 'cand', title: '被推荐人', render: (r) => <span className="font-medium">{r.candidateName}</span> },
      { key: 'ref', title: '推荐人', render: (r) => r.referrerName || '—' },
      { key: 'pos', title: '目标职位', render: (r) => r.positionName || '—' },
      { key: 'bonus', title: '推荐奖金', width: 120, align: 'right', render: (r) => formatMoney(r.bonusAmount) },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
      {
        key: 'ops',
        title: '操作',
        width: 100,
        align: 'right',
        render: (r) =>
          r.status === 'SUBMITTED' ? (
            <Button variant="outline" size="sm" onClick={() => setScreenReferral(r)}>初筛</Button>
          ) : null,
      },
    ],
    [],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="招聘与内推"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={invalidateRecruitment}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {activeTab === 'requisitions' ? (
              <Button size="sm" onClick={() => setReqDialogOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建招聘需求
              </Button>
            ) : null}
            {activeTab === 'candidates' ? (
              <Button size="sm" onClick={() => setCandOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                录入候选人
              </Button>
            ) : null}
            {activeTab === 'offers' ? (
              <Button size="sm" onClick={() => setOfferOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                发放 Offer
              </Button>
            ) : null}
            {activeTab === 'channels' ? (
              <Button size="sm" onClick={() => setChannelOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增渠道
              </Button>
            ) : null}
            {activeTab === 'referrals' ? (
              <Button size="sm" onClick={() => setReferralOpen(true)}>
                <IconPlus className="size-3.5" stroke={1.75} />
                推荐候选人
              </Button>
            ) : null}
          </>
        }
      />

      <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))} className="min-h-0 flex-1">
        <TabsList>
          <TabsTrigger value="requisitions">招聘需求</TabsTrigger>
          <TabsTrigger value="candidates">候选人漏斗</TabsTrigger>
          <TabsTrigger value="offers">Offer 与转入职</TabsTrigger>
          <TabsTrigger value="channels">渠道与简历解析</TabsTrigger>
          <TabsTrigger value="referrals">员工内推与奖金</TabsTrigger>
        </TabsList>

        <TabsContent value="requisitions" className="p-4">
          <DataTablePro columns={reqColumns} data={requisitionsQuery.data?.items ?? []} rowKey={(r) => r.id} loading={requisitionsQuery.isLoading} />
        </TabsContent>

        <TabsContent value="candidates" className="p-4">
          <DataTablePro
            columns={candidateColumns}
            data={candidatesQuery.data?.items ?? []}
            rowKey={(r) => r.id}
            loading={candidatesQuery.isLoading}
            onRowClick={(row) => setSelectedCandidate(row)}
          />
        </TabsContent>

        <TabsContent value="offers" className="p-4">
          <DataTablePro columns={offerColumns} data={offersQuery.data ?? []} rowKey={(r) => r.id} loading={offersQuery.isLoading} />
        </TabsContent>

        <TabsContent value="channels" className="p-4">
          <DataTablePro columns={channelColumns} data={channelsQuery.data ?? []} rowKey={(r) => r.id} loading={channelsQuery.isLoading} />
        </TabsContent>

        <TabsContent value="referrals" className="p-4">
          <DataTablePro columns={referralColumns} data={referralsQuery.data?.items ?? []} rowKey={(r) => r.referralId} loading={referralsQuery.isLoading} />
        </TabsContent>
      </Tabs>

      {/* 候选人详情与面试抽屉 */}
      <DetailDrawer
        open={selectedCandidate != null}
        onOpenChange={(open) => { if (!open) setSelectedCandidate(null); }}
        size="lg"
        title={selectedCandidate?.name || '候选人详情'}
        description={`${selectedCandidate?.phone || ''} · ${selectedCandidate?.email || ''}`}
        headerExtra={
          selectedCandidate ? (
            <Button size="sm" variant="outline" onClick={() => setInterviewOpen(true)}>
              <IconCalendarPlus className="size-3.5" stroke={1.75} />
              安排面试
            </Button>
          ) : null
        }
      >
        {selectedCandidate ? (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-[8px] border border-border p-3 text-[13px]">
              <div>
                <div>渠道：{selectedCandidate.source || '—'} · 状态：<Badge tone={statusMeta(selectedCandidate.status).tone}>{statusMeta(selectedCandidate.status).label}</Badge></div>
                <div className="mt-1 text-muted-foreground">{selectedCandidate.resumeSummary || '暂无简历摘要'}</div>
              </div>
              <div className="w-40">
                <Select
                  value={selectedCandidate.status}
                  onValueChange={(v) => updateCandStatusMutation.mutate({ id: selectedCandidate.id, status: String(v) })}
                >
                  <SelectTrigger><SelectValue placeholder="流转阶段" /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="NEW">新投递</SelectItem>
                    <SelectItem value="SCREENING">简历筛选</SelectItem>
                    <SelectItem value="INTERVIEWING">面试中</SelectItem>
                    <SelectItem value="OFFERED">已发 Offer</SelectItem>
                    <SelectItem value="HIRED">已录用</SelectItem>
                    <SelectItem value="REJECTED">淘汰</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div>
              <h4 className="mb-2 text-xs font-semibold text-muted-foreground">面试记录</h4>
              <DataTablePro
                columns={[
                  { key: 'round', title: '轮次', width: 70, render: (r) => `第${r.round ?? 1}轮` },
                  { key: 'interviewer', title: '面试官', render: (r) => r.interviewerName || '—' },
                  { key: 'time', title: '时间', render: (r) => formatDateText(r.scheduledTime) },
                  { key: 'score', title: '评分', width: 70, render: (r) => r.score ?? '—' },
                  { key: 'status', title: '状态', render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
                ]}
                data={candidateInterviewsQuery.data ?? []}
                rowKey={(r) => r.id}
                loading={candidateInterviewsQuery.isLoading}
              />
            </div>
          </div>
        ) : null}
      </DetailDrawer>

      {/* 新建招聘需求 */}
      <Dialog open={reqDialogOpen} onOpenChange={setReqDialogOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建招聘需求</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">需求标题 *</label>
              <Input value={reqForm.title} onChange={(e) => setReqForm((p) => ({ ...p, title: e.target.value }))} placeholder="例如：高级前端工程师" />
            </div>
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">需求部门</label>
              <UnifiedOrgPicker
                mode="dept"
                value={reqForm.deptId}
                onChange={(val) => setReqForm((p) => ({ ...p, deptId: typeof val === 'number' ? val : undefined }))}
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">招聘人数</label>
                <Input type="number" min={1} value={reqForm.headcount} onChange={(e) => setReqForm((p) => ({ ...p, headcount: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs font-medium text-muted-foreground">期望到岗日期</label>
                <Input type="date" value={reqForm.expectedOnboardDate} onChange={(e) => setReqForm((p) => ({ ...p, expectedOnboardDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setReqDialogOpen(false)}>取消</Button>
            <Button size="sm" disabled={!reqForm.title.trim() || createReqMutation.isPending} onClick={() => createReqMutation.mutate()}>保存需求</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 录入候选人 */}
      <Dialog open={candOpen} onOpenChange={setCandOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>录入候选人</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">姓名 *</label>
                <Input value={candForm.name} onChange={(e) => setCandForm((p) => ({ ...p, name: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">关联招聘需求</label>
                <Select value={candForm.requisitionId} onValueChange={(v) => setCandForm((p) => ({ ...p, requisitionId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择招聘需求" /></SelectTrigger>
                  <SelectContent>
                    {(requisitionsQuery.data?.items ?? []).map((r) => <SelectItem key={r.id} value={String(r.id)}>{r.title}</SelectItem>)}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">手机号</label>
                <Input value={candForm.phone} onChange={(e) => setCandForm((p) => ({ ...p, phone: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">邮箱</label>
                <Input value={candForm.email} onChange={(e) => setCandForm((p) => ({ ...p, email: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setCandOpen(false)}>取消</Button>
            <Button size="sm" disabled={!candForm.name.trim() || createCandMutation.isPending} onClick={() => createCandMutation.mutate()}>保存候选人</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 安排面试 */}
      <Dialog open={interviewOpen} onOpenChange={setInterviewOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>安排面试 · {selectedCandidate?.name}</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">轮次</label>
                <Input value={interviewForm.interviewRound} onChange={(e) => setInterviewForm((p) => ({ ...p, interviewRound: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">面试时间 *</label>
                <Input type="datetime-local" value={interviewForm.interviewTime} onChange={(e) => setInterviewForm((p) => ({ ...p, interviewTime: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">面试官 *</label>
              <UnifiedOrgPicker
                mode="user"
                multiple
                value={interviewForm.interviewerIds}
                onChange={(val) => setInterviewForm((p) => ({ ...p, interviewerIds: Array.isArray(val) ? val : [] }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">地点 / 会议链接</label>
              <Input value={interviewForm.location} onChange={(e) => setInterviewForm((p) => ({ ...p, location: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setInterviewOpen(false)}>取消</Button>
            <Button size="sm" disabled={!interviewForm.interviewTime || createInterviewMutation.isPending} onClick={() => createInterviewMutation.mutate()}>确认安排</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 发放 Offer */}
      <Dialog open={offerOpen} onOpenChange={setOfferOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>创建 Offer 草稿</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">候选人 *</label>
              <Select value={offerForm.candidateId} onValueChange={(v) => setOfferForm((p) => ({ ...p, candidateId: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择候选人" /></SelectTrigger>
                <SelectContent>
                  {(candidatesQuery.data?.items ?? []).map((c) => <SelectItem key={c.id} value={String(c.id)}>{c.name}</SelectItem>)}
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-3 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">月薪（元）*</label>
                <Input type="number" min={0} value={offerForm.salary} onChange={(e) => setOfferForm((p) => ({ ...p, salary: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">预计报到日</label>
                <Input type="date" value={offerForm.expectedArrivalDate} onChange={(e) => setOfferForm((p) => ({ ...p, expectedArrivalDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">Offer 失效日</label>
                <Input type="date" value={offerForm.expireDate} onChange={(e) => setOfferForm((p) => ({ ...p, expireDate: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">补充条款</label>
              <Textarea value={offerForm.offerContent} onChange={(e) => setOfferForm((p) => ({ ...p, offerContent: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setOfferOpen(false)}>取消</Button>
            <Button size="sm" disabled={!offerForm.candidateId || !offerForm.salary || createOfferMutation.isPending} onClick={() => createOfferMutation.mutate()}>保存 Offer</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 新增渠道 */}
      <Dialog open={channelOpen} onOpenChange={setChannelOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增招聘渠道</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">渠道编码 *</label>
                <Input value={channelForm.channelCode} onChange={(e) => setChannelForm((p) => ({ ...p, channelCode: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">渠道名称 *</label>
                <Input value={channelForm.channelName} onChange={(e) => setChannelForm((p) => ({ ...p, channelName: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">类型</label>
                <Select value={channelForm.channelType} onValueChange={(v) => setChannelForm((p) => ({ ...p, channelType: String(v ?? 'JOB_BOARD') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="JOB_BOARD">招聘平台</SelectItem>
                    <SelectItem value="HEADHUNTER">猎头机构</SelectItem>
                    <SelectItem value="CAMPUS">校园招聘</SelectItem>
                    <SelectItem value="REFERRAL">员工内推</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">预算金额（元）</label>
                <Input type="number" min={0} value={channelForm.costAmount} onChange={(e) => setChannelForm((p) => ({ ...p, costAmount: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setChannelOpen(false)}>取消</Button>
            <Button size="sm" disabled={!channelForm.channelCode.trim() || !channelForm.channelName.trim() || createChannelMutation.isPending} onClick={() => createChannelMutation.mutate()}>保存渠道</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 员工内推 */}
      <Dialog open={referralOpen} onOpenChange={setReferralOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>员工内推候选人</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">候选人姓名 *</label>
                <Input value={referralForm.candidateName} onChange={(e) => setReferralForm((p) => ({ ...p, candidateName: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">目标职位 *</label>
                <Select value={referralForm.targetPositionId} onValueChange={(v) => setReferralForm((p) => ({ ...p, targetPositionId: String(v ?? '') }))}>
                  <SelectTrigger><SelectValue placeholder="选择职位" /></SelectTrigger>
                  <SelectContent>
                    {(positionsQuery.data ?? []).map((p) => <SelectItem key={p.id} value={String(p.id)}>{p.positionName}</SelectItem>)}
                  </SelectContent>
                </Select>
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">联系电话</label>
                <Input value={referralForm.contactPhone} onChange={(e) => setReferralForm((p) => ({ ...p, contactPhone: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-xs text-muted-foreground">邮箱</label>
                <Input value={referralForm.email} onChange={(e) => setReferralForm((p) => ({ ...p, email: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">推荐理由</label>
              <Textarea value={referralForm.referralReason} onChange={(e) => setReferralForm((p) => ({ ...p, referralReason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setReferralOpen(false)}>取消</Button>
            <Button size="sm" disabled={!referralForm.candidateName.trim() || !referralForm.targetPositionId || submitReferralMutation.isPending} onClick={() => submitReferralMutation.mutate()}>提交内推</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 内推初筛 */}
      <Dialog open={screenReferral != null} onOpenChange={(o) => { if (!o) setScreenReferral(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>内推简历初筛 · {screenReferral?.candidateName}</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">初筛结论</label>
              <Select value={screenForm.accepted} onValueChange={(v) => setScreenForm((p) => ({ ...p, accepted: String(v ?? 'true') }))}>
                <SelectTrigger><SelectValue /></SelectTrigger>
                <SelectContent>
                  <SelectItem value="true">通过（进入面试）</SelectItem>
                  <SelectItem value="false">不通过（淘汰）</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <div className="space-y-1">
              <label className="text-xs text-muted-foreground">评审意见 *</label>
              <Textarea value={screenForm.reason} onChange={(e) => setScreenForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setScreenReferral(null)}>取消</Button>
            <Button size="sm" disabled={!screenForm.reason.trim() || screenReferralMutation.isPending} onClick={() => screenReferralMutation.mutate()}>提交初筛</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

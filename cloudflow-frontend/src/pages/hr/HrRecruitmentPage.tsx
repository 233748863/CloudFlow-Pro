import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlus, IconRefresh, IconSend, IconUserPlus } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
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

export default function HrRecruitmentPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('requisitions');
  const [selectedCandidate, setSelectedCandidate] = useState<HrCandidateVO | null>(null);
  const [reqDialogOpen, setReqDialogOpen] = useState(false);
  const [reqForm, setReqForm] = useState({ title: '', headcount: '1', expectedOnboardDate: '' });

  const requisitionsQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'requisitions'],
    queryFn: () => hrRecruitmentApi.listRequisitions({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'requisitions',
  });

  const candidatesQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'candidates'],
    queryFn: () => hrRecruitmentApi.listCandidates({ pageNum: 1, pageSize: 50 }),
    enabled: activeTab === 'candidates',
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

  const candidateInterviewsQuery = useQuery({
    queryKey: ['hr', 'recruitment', 'interviews', selectedCandidate?.id],
    queryFn: () => hrRecruitmentApi.listInterviews({ candidateId: selectedCandidate!.id }),
    enabled: selectedCandidate != null,
  });

  const createReqMutation = useMutation({
    mutationFn: () =>
      hrRecruitmentApi.createRequisition({
        title: reqForm.title.trim(),
        headcount: Number(reqForm.headcount) || 1,
        expectedOnboardDate: reqForm.expectedOnboardDate || undefined,
      }),
    onSuccess: () => {
      toast.success('招聘需求已创建');
      setReqDialogOpen(false);
      setReqForm({ title: '', headcount: '1', expectedOnboardDate: '' });
      void queryClient.invalidateQueries({ queryKey: ['hr', 'recruitment'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建招聘需求失败')),
  });

  const reqActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'cancel' | 'complete' }) =>
      hrRecruitmentApi.changeRequisitionStatus(id, action),
    onSuccess: () => {
      toast.success('招聘需求状态已更新');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'recruitment'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '操作失败')),
  });

  const convertOfferMutation = useMutation({
    mutationFn: (offerId: number) => hrRecruitmentApi.convertOfferToOnboarding(offerId),
    onSuccess: () => {
      toast.success('已一键转入职申请');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'recruitment'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Offer 转入职失败')),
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
        width: 120,
        align: 'right',
        render: (r) =>
          r.status === 'DRAFT' || r.status === 'REJECTED' ? (
            <Button variant="outline" size="sm" onClick={() => reqActionMutation.mutate({ id: r.id, action: 'submit' })}>
              <IconSend className="size-3" stroke={1.75} />
              提审
            </Button>
          ) : null,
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
        width: 130,
        align: 'right',
        render: (r) =>
          r.status === 'ACCEPTED' || r.status === 'APPROVED' ? (
            <Button variant="outline" size="sm" onClick={() => convertOfferMutation.mutate(r.id)}>
              <IconUserPlus className="size-3" stroke={1.75} />
              转入职
            </Button>
          ) : null,
      },
    ],
    [convertOfferMutation],
  );

  const channelColumns = useMemo<DataTableColumn<HrRecruitmentChannelVO>[]>(
    () => [
      { key: 'code', title: '渠道编码', width: 120, render: (r) => r.channelCode },
      { key: 'name', title: '渠道名称', render: (r) => <span className="font-medium">{r.channelName}</span> },
      { key: 'type', title: '类型', render: (r) => r.channelType || '—' },
      { key: 'budget', title: '预算', width: 120, align: 'right', render: (r) => formatMoney(r.costBudget) },
    ],
    [],
  );

  const referralColumns = useMemo<DataTableColumn<HrReferralVO>[]>(
    () => [
      { key: 'no', title: '推荐单号', width: 140, render: (r) => r.referralNo || `#${r.referralId}` },
      { key: 'cand', title: '被推荐人', render: (r) => <span className="font-medium">{r.candidateName}</span> },
      { key: 'ref', title: '推荐人', render: (r) => r.referrerName || '—' },
      { key: 'pos', title: '目标职位', render: (r) => r.positionName || '—' },
      { key: 'bonus', title: '推荐奖金', width: 120, align: 'right', render: (r) => formatMoney(r.bonusAmount) },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone}>{statusMeta(r.status).label}</Badge> },
    ],
    [],
  );

  return (
    <div className="flex h-full min-h-0 flex-col bg-background">
      <PageHeader
        title="招聘与内推"
        actions={
          <>
            <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr', 'recruitment'] })}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            <Button size="sm" onClick={() => setReqDialogOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建招聘需求
            </Button>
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

      <DetailDrawer
        open={selectedCandidate != null}
        onOpenChange={(open) => { if (!open) setSelectedCandidate(null); }}
        size="lg"
        title={selectedCandidate?.name || '候选人详情'}
        description={`${selectedCandidate?.phone || ''} · ${selectedCandidate?.email || ''}`}
      >
        {selectedCandidate ? (
          <div className="space-y-4">
            <div className="rounded-[8px] border border-border p-3 text-[13px]">
              <div>渠道：{selectedCandidate.source || '—'} · 状态：{statusMeta(selectedCandidate.status).label}</div>
              <div className="mt-1 text-muted-foreground">{selectedCandidate.resumeSummary || '暂无简历摘要'}</div>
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

      <Dialog open={reqDialogOpen} onOpenChange={setReqDialogOpen}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>新建招聘需求</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4">
            <div className="space-y-1">
              <label className="text-xs font-medium text-muted-foreground">需求标题 *</label>
              <Input value={reqForm.title} onChange={(e) => setReqForm((p) => ({ ...p, title: e.target.value }))} placeholder="例如：高级前端工程师" />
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
            <Button size="sm" disabled={!reqForm.title.trim() || createReqMutation.isPending} onClick={() => createReqMutation.mutate()}>
              保存需求
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

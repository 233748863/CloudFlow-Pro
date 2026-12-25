import React, { useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconRefresh, IconSend } from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
import { hrRelationsApi } from '@/services/hr/relations';
import type { HrGrievanceVO, HrLaborDisputeVO, HrWorkInjuryVO } from '@/services/hr/types';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatDateText, formatMoney, statusMeta } from './_components/hrFormat';

export default function HrEmployeeRelationPage() {
  const queryClient = useQueryClient();
  const [activeTab, setActiveTab] = useState('grievances');
  const [disputeDrawerId, setDisputeDrawerId] = useState<number | null>(null);
  const [disputeInnerTab, setDisputeInnerTab] = useState('mediations');
  const [injuryDrawerId, setInjuryDrawerId] = useState<number | null>(null);
  const [injuryInnerTab, setInjuryInnerTab] = useState('investigations');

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

  const submitDisputeMutation = useMutation({
    mutationFn: (id: number) => hrRelationsApi.submitDispute(id),
    onSuccess: () => {
      toast.success('劳动争议已提交流程处理');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'relations'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交失败')),
  });

  const submitInjuryMutation = useMutation({
    mutationFn: (id: number) => hrRelationsApi.submitWorkInjuryDetermination(id),
    onSuccess: () => {
      toast.success('工伤认定申请已提交审批');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'relations'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交认定失败')),
  });

  const grievanceColumns = useMemo<DataTableColumn<HrGrievanceVO>[]>(
    () => [
      { key: 'no', title: '申诉编号', width: 140, render: (r) => r.grievanceNo || `#${r.grievanceId}` },
      { key: 'subject', title: '申诉主题', render: (r) => <span className="font-medium">{r.subject}</span> },
      { key: 'type', title: '分类', width: 110, render: (r) => r.grievanceType || '—' },
      { key: 'anon', title: '匿名', width: 75, render: (r) => (r.anonymousFlag === 1 ? <Badge tone="purple">匿名</Badge> : '实名') },
      { key: 'handler', title: '当前处理人', render: (r) => r.handlerName || '待指派' },
      { key: 'status', title: '状态', width: 100, render: (r) => <Badge tone={statusMeta(r.status).tone} dot>{statusMeta(r.status).label}</Badge> },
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
          <Button variant="outline" size="sm" onClick={() => queryClient.invalidateQueries({ queryKey: ['hr', 'relations'] })}>
            <IconRefresh className="size-3.5" stroke={1.75} />
            刷新
          </Button>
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

      <DetailDrawer
        open={disputeDrawerId != null}
        onOpenChange={(open) => { if (!open) setDisputeDrawerId(null); }}
        size="xl"
        title={disputeDetail?.dispute?.disputeNo || '劳动争议全案抽屉'}
        description={disputeDetail?.dispute?.claimDescription || ''}
        footer={
          disputeDetail?.dispute && ['REGISTERED', 'MEDIATED'].includes(disputeDetail.dispute.status) ? (
            <Button size="sm" onClick={() => submitDisputeMutation.mutate(disputeDetail.dispute.id)}>
              <IconSend className="size-3.5" stroke={1.75} />
              提交争议审批流
            </Button>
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
            <TabsContent value="mediations">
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
            <TabsContent value="arbitrations">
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

      <DetailDrawer
        open={injuryDrawerId != null}
        onOpenChange={(open) => { if (!open) setInjuryDrawerId(null); }}
        size="xl"
        title={injuryDetail?.injury?.injuryNo || '工伤全生命周期抽屉'}
        description={injuryDetail?.injury ? `${injuryDetail.injury.employeeName || ''} · 事故日 ${formatDateText(injuryDetail.injury.injuryDate)}` : ''}
        footer={
          injuryDetail?.injury && injuryDetail.injury.status === 'REGISTERED' ? (
            <Button size="sm" onClick={() => submitInjuryMutation.mutate(injuryDetail.injury.id)}>
              <IconSend className="size-3.5" stroke={1.75} />
              提交工伤认定审批
            </Button>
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
            <TabsContent value="investigations">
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
            <TabsContent value="treatments">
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
            <TabsContent value="compensations">
              <DataTablePro
                columns={[
                  { key: 'type', title: '赔付项', render: (r) => r.compensationType || '—' },
                  { key: 'amt', title: '金额', align: 'right', render: (r) => formatMoney(r.amount) },
                  { key: 'paid', title: '支付状态', render: (r) => <Badge tone={r.paidFlag === 1 ? 'success' : 'warning'}>{r.paidFlag === 1 ? '已支付' : '待支付'}</Badge> },
                ]}
                data={injuryDetail.compensations ?? []}
                rowKey={(r) => r.id}
              />
            </TabsContent>
            <TabsContent value="rehab">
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
    </div>
  );
}

import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCheck, IconPlayerPlay } from '@tabler/icons-react';
import { DataTablePro } from '@/components/patterns/data-table/DataTablePro';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrPerformanceApi } from '@/services/hr/performance';
import { getErrorMessage } from '@/utils/errorMessage';
import { statusMeta } from './hrFormat';

type Rec = Record<string, unknown>;

function str(r: Rec, ...keys: string[]): string {
  for (const k of keys) {
    const v = r[k];
    if (v != null && String(v).trim() !== '') return String(v);
  }
  return '—';
}

function num(r: Rec, ...keys: string[]): number {
  for (const k of keys) {
    const v = r[k];
    if (v != null && Number.isFinite(Number(v))) return Number(v);
  }
  return 0;
}

export function HrPerformanceGovTab() {
  const queryClient = useQueryClient();
  const [respondTarget, setRespondTarget] = useState<Rec | null>(null);
  const [respondForm, setRespondForm] = useState({ score: '85', commentText: '' });

  const invitationsQuery = useQuery({
    queryKey: ['hr', 'perf', 'invitations-mine'],
    queryFn: () => hrPerformanceApi.listMyInvitations({ pageNum: 1, pageSize: 50 }),
  });

  const papersQuery = useQuery({
    queryKey: ['hr', 'training', 'papers'],
    queryFn: () => hrPerformanceApi.listExamPapers({ pageNum: 1, pageSize: 50 }),
  });

  const attemptsQuery = useQuery({
    queryKey: ['hr', 'training', 'attempts-mine'],
    queryFn: () => hrPerformanceApi.listMyExamAttempts({ pageNum: 1, pageSize: 50 }),
  });

  const respondMutation = useMutation({
    mutationFn: () => {
      if (!respondTarget) throw new Error('未选择评分邀约');
      return hrPerformanceApi.respondInvitation(num(respondTarget, 'invitationId', 'id'), {
        version: num(respondTarget, 'version'),
        score: Number(respondForm.score) || 0,
        commentText: respondForm.commentText.trim() || '表现达标',
      });
    },
    onSuccess: () => {
      toast.success('360 绩效评分已提交');
      setRespondTarget(null);
      setRespondForm({ score: '85', commentText: '' });
      void queryClient.invalidateQueries({ queryKey: ['hr', 'perf'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交评分失败')),
  });

  const startExamMutation = useMutation({
    mutationFn: (paperId: number) => hrPerformanceApi.startExamAttempt(paperId),
    onSuccess: (res) => {
      toast.success(`已开考（答卷 #${res.attemptId}），可在下方交卷记录查看`);
      void queryClient.invalidateQueries({ queryKey: ['hr', 'training'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '发起在线考试失败')),
  });

  const submitExamMutation = useMutation({
    mutationFn: (attemptId: number) => hrPerformanceApi.submitExamAttempt(attemptId, []),
    onSuccess: () => {
      toast.success('答卷已提交并完成自动阅卷');
      void queryClient.invalidateQueries({ queryKey: ['hr', 'training'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交答卷失败')),
  });

  return (
    <div className="space-y-4 p-4">
      <div className="space-y-2">
        <h3 className="text-xs font-semibold text-muted-foreground">我的 360 绩效互评邀约</h3>
        <DataTablePro<Rec>
          columns={[
            { key: 'cycle', title: '考核周期', render: (r) => <span className="font-medium">{str(r, 'cycleName', 'cycleId')}</span> },
            { key: 'target', title: '被评估人', render: (r) => str(r, 'revieweeName', 'employeeName') },
            { key: 'role', title: '评估视角', width: 110, render: (r) => str(r, 'reviewerRole', 'relationType') },
            { key: 'score', title: '已评分数', width: 95, align: 'right', render: (r) => (r.score != null ? String(r.score) : '—') },
            { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(str(r, 'status')).tone}>{statusMeta(str(r, 'status')).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 110,
              align: 'right',
              render: (r) =>
                str(r, 'status') === 'PENDING' ? (
                  <Button size="sm" variant="outline" onClick={() => setRespondTarget(r)}>
                    <IconCheck className="size-3" stroke={1.75} />
                    评分
                  </Button>
                ) : null,
            },
          ]}
          data={invitationsQuery.data?.items ?? []}
          rowKey={(r) => num(r, 'invitationId', 'id')}
          loading={invitationsQuery.isLoading}
        />
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        <div className="space-y-2">
          <h3 className="text-xs font-semibold text-muted-foreground">培训在线考试试卷库</h3>
          <DataTablePro<Rec>
            columns={[
              { key: 'name', title: '试卷名称', render: (r) => <span className="font-medium">{str(r, 'paperName', 'title')}</span> },
              { key: 'score', title: '总分 / 及格分', width: 115, render: (r) => `${num(r, 'totalScore')} / ${num(r, 'passScore')}` },
              { key: 'dur', title: '时长(分)', width: 80, align: 'right', render: (r) => num(r, 'durationMinutes', 'timeLimitMinutes') },
              {
                key: 'ops',
                title: '操作',
                width: 100,
                align: 'right',
                render: (r) => (
                  <Button size="sm" variant="outline" disabled={startExamMutation.isPending} onClick={() => startExamMutation.mutate(num(r, 'id', 'paperId'))}>
                    <IconPlayerPlay className="size-3" stroke={1.75} />
                    开考
                  </Button>
                ),
              },
            ]}
            data={papersQuery.data?.items ?? []}
            rowKey={(r) => num(r, 'id', 'paperId')}
            loading={papersQuery.isLoading}
          />
        </div>

        <div className="space-y-2">
          <h3 className="text-xs font-semibold text-muted-foreground">我的在线考试记录</h3>
          <DataTablePro<Rec>
            columns={[
              { key: 'id', title: '答卷编号', width: 95, render: (r) => `#${num(r, 'id', 'attemptId')}` },
              { key: 'paper', title: '试卷', render: (r) => str(r, 'paperName', 'paperId') },
              { key: 'score', title: '得分', width: 80, align: 'right', render: (r) => (r.score != null ? String(r.score) : '—') },
              { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(str(r, 'status')).tone}>{statusMeta(str(r, 'status')).label}</Badge> },
              {
                key: 'ops',
                title: '操作',
                width: 95,
                align: 'right',
                render: (r) =>
                  str(r, 'status') === 'IN_PROGRESS' ? (
                    <Button size="sm" variant="outline" onClick={() => submitExamMutation.mutate(num(r, 'id', 'attemptId'))}>
                      交卷
                    </Button>
                  ) : null,
              },
            ]}
            data={attemptsQuery.data?.items ?? []}
            rowKey={(r) => num(r, 'id', 'attemptId')}
            loading={attemptsQuery.isLoading}
          />
        </div>
      </div>

      <Dialog open={respondTarget != null} onOpenChange={(o) => { if (!o) setRespondTarget(null); }}>
        <DialogContent>
          <DialogHeader><DialogTitle>提交 360 绩效评分</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="text-muted-foreground">评分（0~100）*</label>
              <Input type="number" value={respondForm.score} onChange={(e) => setRespondForm((p) => ({ ...p, score: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">评价说明 *</label>
              <Textarea value={respondForm.commentText} onChange={(e) => setRespondForm((p) => ({ ...p, commentText: e.target.value }))} placeholder="输入关键成果、协作表现及改进建议" />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setRespondTarget(null)}>取消</Button>
            <Button size="sm" disabled={respondMutation.isPending} onClick={() => respondMutation.mutate()}>提交评分</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

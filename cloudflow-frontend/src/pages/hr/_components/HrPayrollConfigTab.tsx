import React, { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconCheck, IconLock, IconPlus, IconSend } from '@tabler/icons-react';
import { DataTablePro } from '@/components/patterns/data-table/DataTablePro';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Textarea } from '@/components/ui/textarea';
import { toast } from '@/components/ui/toast';
import { hrPayrollApi } from '@/services/hr/payroll';
import { getErrorMessage } from '@/utils/errorMessage';
import { formatMoney, statusMeta } from './hrFormat';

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

export function HrPayrollConfigTab() {
  const queryClient = useQueryClient();
  const [subTab, setSubTab] = useState<'periods' | 'empComps' | 'changes' | 'benefits' | 'corrections'>('periods');

  const [periodOpen, setPeriodOpen] = useState(false);
  const [periodForm, setPeriodForm] = useState({
    periodName: `${new Date().toISOString().slice(0, 7)} 薪资周期`,
    startDate: `${new Date().toISOString().slice(0, 7)}-01`,
    endDate: `${new Date().toISOString().slice(0, 7)}-28`,
    payDate: `${new Date().toISOString().slice(0, 7)}-10`,
    frequency: 'MONTHLY',
  });

  const [empCompOpen, setEmpCompOpen] = useState(false);
  const [empCompForm, setEmpCompForm] = useState({
    employeeId: undefined as number | undefined,
    structureId: '',
    totalSalary: '',
    effectiveDate: new Date().toISOString().slice(0, 10),
  });

  const [changeOpen, setChangeOpen] = useState(false);
  const [changeForm, setChangeForm] = useState({
    employeeId: undefined as number | undefined,
    changeType: 'RAISE',
    beforeTotal: '',
    afterTotal: '',
    effectiveDate: new Date().toISOString().slice(0, 10),
    reason: '',
  });

  const [schemeOpen, setSchemeOpen] = useState(false);
  const [schemeForm, setSchemeForm] = useState({
    schemeCode: '',
    schemeName: '',
    city: '上海',
    effectiveDate: new Date().toISOString().slice(0, 10),
  });

  const periodsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'config', 'periods'],
    queryFn: () => hrPayrollApi.listPeriods(),
    enabled: subTab === 'periods',
  });

  const structuresQuery = useQuery({
    queryKey: ['hr', 'payroll', 'config', 'structures'],
    queryFn: () => hrPayrollApi.listStructures(),
    enabled: subTab === 'empComps' || empCompOpen,
  });

  const empCompsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'config', 'emp-comps'],
    queryFn: () => hrPayrollApi.listEmployeeComps(),
    enabled: subTab === 'empComps',
  });

  const changesQuery = useQuery({
    queryKey: ['hr', 'payroll', 'config', 'changes'],
    queryFn: () => hrPayrollApi.listCompChanges({ pageNum: 1, pageSize: 50 }),
    enabled: subTab === 'changes',
  });

  const benefitsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'config', 'benefits'],
    queryFn: () => hrPayrollApi.listBenefitSchemes(),
    enabled: subTab === 'benefits',
  });

  const correctionsQuery = useQuery({
    queryKey: ['hr', 'payroll', 'config', 'corrections'],
    queryFn: () => hrPayrollApi.listCorrections(),
    enabled: subTab === 'corrections',
  });

  const invalidate = () => void queryClient.invalidateQueries({ queryKey: ['hr', 'payroll'] });

  const createPeriodMutation = useMutation({
    mutationFn: () => hrPayrollApi.createPeriod({ ...periodForm, status: 'OPEN' }),
    onSuccess: () => {
      toast.success('薪资周期已创建');
      setPeriodOpen(false);
      invalidate();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建薪资周期失败')),
  });

  const closePeriodMutation = useMutation({
    mutationFn: (id: number) => hrPayrollApi.closePeriod(id),
    onSuccess: () => { toast.success('薪资周期已关闭'); invalidate(); },
    onError: (err) => toast.error(getErrorMessage(err, '关闭周期失败')),
  });

  const createEmpCompMutation = useMutation({
    mutationFn: () => {
      if (!empCompForm.employeeId || !empCompForm.totalSalary) {
        throw new Error('请选择员工并填写月薪总额');
      }
      const total = Number(empCompForm.totalSalary);
      return hrPayrollApi.createEmployeeComp({
        employeeId: empCompForm.employeeId,
        structureId: empCompForm.structureId ? Number(empCompForm.structureId) : undefined,
        totalSalary: total,
        componentValues: { BASE_SALARY: total },
        effectiveDate: empCompForm.effectiveDate,
        status: 'ACTIVE',
      });
    },
    onSuccess: () => {
      toast.success('员工定薪档案已保存');
      setEmpCompOpen(false);
      setEmpCompForm({ employeeId: undefined, structureId: '', totalSalary: '', effectiveDate: new Date().toISOString().slice(0, 10) });
      invalidate();
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存员工定薪失败')),
  });

  const createChangeMutation = useMutation({
    mutationFn: () => {
      if (!changeForm.employeeId || !changeForm.afterTotal) {
        throw new Error('请选择员工并填写调整后总额');
      }
      const before = Number(changeForm.beforeTotal) || 0;
      const after = Number(changeForm.afterTotal);
      return hrPayrollApi.createCompChange({
        employeeId: changeForm.employeeId,
        changeType: changeForm.changeType,
        beforeTotal: before,
        afterTotal: after,
        changeAmount: after - before,
        effectiveDate: changeForm.effectiveDate,
        reason: changeForm.reason.trim() || '常规调薪',
      });
    },
    onSuccess: () => {
      toast.success('调薪变更单已创建');
      setChangeOpen(false);
      setChangeForm({ employeeId: undefined, changeType: 'RAISE', beforeTotal: '', afterTotal: '', effectiveDate: new Date().toISOString().slice(0, 10), reason: '' });
      invalidate();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建调薪单失败')),
  });

  const compChangeActionMutation = useMutation({
    mutationFn: ({ id, action }: { id: number; action: 'submit' | 'effective' | 'cancel' }) =>
      hrPayrollApi.changeCompChangeStatus(id, action),
    onSuccess: () => {
      toast.success('调薪状态已更新（生效单已同步回写员工定薪档案）');
      invalidate();
    },
    onError: (err) => toast.error(getErrorMessage(err, '更新调薪状态失败')),
  });

  const createSchemeMutation = useMutation({
    mutationFn: () => {
      if (!schemeForm.schemeCode.trim() || !schemeForm.schemeName.trim()) {
        throw new Error('请填写方案编码与名称');
      }
      return hrPayrollApi.createBenefitScheme({
        schemeCode: schemeForm.schemeCode.trim(),
        schemeName: schemeForm.schemeName.trim(),
        city: schemeForm.city.trim() || '上海',
        effectiveDate: schemeForm.effectiveDate,
        status: 1,
      });
    },
    onSuccess: () => {
      toast.success('社保福利方案已创建');
      setSchemeOpen(false);
      setSchemeForm({ schemeCode: '', schemeName: '', city: '上海', effectiveDate: new Date().toISOString().slice(0, 10) });
      invalidate();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建社保福利方案失败')),
  });

  const payCorrectionMutation = useMutation({
    mutationFn: (id: number) => hrPayrollApi.payCorrection(id),
    onSuccess: () => { toast.success('工资补正已确认发放'); invalidate(); },
    onError: (err) => toast.error(getErrorMessage(err, '补正发放失败')),
  });

  return (
    <div className="space-y-3 p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex flex-wrap items-center gap-1.5">
          {[
            { id: 'periods', label: '薪资周期' },
            { id: 'empComps', label: '员工定薪档案' },
            { id: 'changes', label: '调薪变更与生效' },
            { id: 'benefits', label: '社保福利方案' },
            { id: 'corrections', label: '工资补正台账' },
          ].map((item) => (
            <Button
              key={item.id}
              size="sm"
              variant={subTab === item.id ? 'default' : 'outline'}
              onClick={() => setSubTab(item.id as typeof subTab)}
            >
              {item.label}
            </Button>
          ))}
        </div>
        <div className="flex items-center gap-1.5">
          {subTab === 'periods' ? (
            <Button size="sm" onClick={() => setPeriodOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建薪资周期
            </Button>
          ) : null}
          {subTab === 'empComps' ? (
            <Button size="sm" onClick={() => setEmpCompOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新增员工定薪
            </Button>
          ) : null}
          {subTab === 'changes' ? (
            <Button size="sm" onClick={() => setChangeOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建调薪单
            </Button>
          ) : null}
          {subTab === 'benefits' ? (
            <Button size="sm" onClick={() => setSchemeOpen(true)}>
              <IconPlus className="size-3.5" stroke={1.75} />
              新建福利方案
            </Button>
          ) : null}
        </div>
      </div>

      {subTab === 'periods' ? (
        <DataTablePro<Rec>
          columns={[
            { key: 'name', title: '周期名称', render: (r) => <span className="font-medium">{str(r, 'periodName', 'name')}</span> },
            { key: 'range', title: '计薪区间', render: (r) => `${str(r, 'startDate')} ~ ${str(r, 'endDate')}` },
            { key: 'payDate', title: '发薪日', width: 110, render: (r) => str(r, 'payDate') },
            { key: 'freq', title: '频率', width: 100, render: (r) => str(r, 'frequency') },
            { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(str(r, 'status')).tone}>{statusMeta(str(r, 'status')).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 100,
              align: 'right',
              render: (r) =>
                str(r, 'status') !== 'CLOSED' ? (
                  <Button variant="outline" size="sm" onClick={() => closePeriodMutation.mutate(num(r, 'id', 'periodId'))}>
                    <IconLock className="size-3" stroke={1.75} />
                    关账
                  </Button>
                ) : null,
            },
          ]}
          data={periodsQuery.data ?? []}
          rowKey={(r) => num(r, 'id', 'periodId')}
          loading={periodsQuery.isLoading}
        />
      ) : null}

      {subTab === 'empComps' ? (
        <DataTablePro<Rec>
          columns={[
            { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{str(r, 'employeeName', 'employeeId')}</span> },
            { key: 'struct', title: '薪资结构', render: (r) => str(r, 'structureName', 'structureId') },
            { key: 'total', title: '核定月薪', width: 130, align: 'right', render: (r) => formatMoney(num(r, 'totalSalary')) },
            { key: 'eff', title: '生效日期', width: 115, render: (r) => str(r, 'effectiveDate') },
            { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(str(r, 'status')).tone}>{statusMeta(str(r, 'status')).label}</Badge> },
          ]}
          data={empCompsQuery.data ?? []}
          rowKey={(r) => num(r, 'id')}
          loading={empCompsQuery.isLoading}
        />
      ) : null}

      {subTab === 'changes' ? (
        <DataTablePro<Rec>
          columns={[
            { key: 'no', title: '调薪单号', width: 145, render: (r) => <span className="font-mono text-xs">{str(r, 'changeNo', 'id')}</span> },
            { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{str(r, 'employeeName', 'employeeId')}</span> },
            { key: 'type', title: '类型', width: 110, render: (r) => str(r, 'changeType') },
            { key: 'before', title: '调前总额', width: 115, align: 'right', render: (r) => formatMoney(num(r, 'beforeTotal')) },
            { key: 'after', title: '调后总额', width: 115, align: 'right', render: (r) => <span className="font-medium">{formatMoney(num(r, 'afterTotal'))}</span> },
            { key: 'eff', title: '生效日期', width: 110, render: (r) => str(r, 'effectiveDate') },
            { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(str(r, 'status')).tone}>{statusMeta(str(r, 'status')).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 170,
              align: 'right',
              render: (r) => {
                const st = str(r, 'status');
                const id = num(r, 'id');
                return (
                  <div className="flex justify-end gap-1">
                    {st === 'DRAFT' ? (
                      <Button variant="outline" size="sm" onClick={() => compChangeActionMutation.mutate({ id, action: 'submit' })}>
                        <IconSend className="size-3" stroke={1.75} />
                        提审
                      </Button>
                    ) : null}
                    {st === 'APPROVED' ? (
                      <Button size="sm" onClick={() => compChangeActionMutation.mutate({ id, action: 'effective' })}>
                        <IconCheck className="size-3" stroke={1.75} />
                        生效回写
                      </Button>
                    ) : null}
                  </div>
                );
              },
            },
          ]}
          data={changesQuery.data?.items ?? []}
          rowKey={(r) => num(r, 'id')}
          loading={changesQuery.isLoading}
        />
      ) : null}

      {subTab === 'benefits' ? (
        <DataTablePro<Rec>
          columns={[
            { key: 'code', title: '方案编码', width: 140, render: (r) => <span className="font-mono text-xs">{str(r, 'schemeCode')}</span> },
            { key: 'name', title: '方案名称', render: (r) => <span className="font-medium">{str(r, 'schemeName')}</span> },
            { key: 'city', title: '参保城市', width: 100, render: (r) => str(r, 'city') },
            { key: 'eff', title: '生效日期', width: 115, render: (r) => str(r, 'effectiveDate') },
            { key: 'status', title: '状态', width: 90, render: (r) => <Badge tone={num(r, 'status') === 1 ? 'success' : 'neutral'}>{num(r, 'status') === 1 ? '启用' : '停用'}</Badge> },
          ]}
          data={benefitsQuery.data ?? []}
          rowKey={(r) => num(r, 'id')}
          loading={benefitsQuery.isLoading}
        />
      ) : null}

      {subTab === 'corrections' ? (
        <DataTablePro<Rec>
          columns={[
            { key: 'no', title: '补正单号', width: 145, render: (r) => <span className="font-mono text-xs">{str(r, 'correctionNo', 'id')}</span> },
            { key: 'emp', title: '员工', render: (r) => <span className="font-medium">{str(r, 'employeeName', 'employeeId')}</span> },
            { key: 'diff', title: '补发差额', width: 120, align: 'right', render: (r) => formatMoney(num(r, 'netDiff', 'amount')) },
            { key: 'status', title: '状态', width: 95, render: (r) => <Badge tone={statusMeta(str(r, 'status')).tone}>{statusMeta(str(r, 'status')).label}</Badge> },
            {
              key: 'ops',
              title: '操作',
              width: 110,
              align: 'right',
              render: (r) =>
                str(r, 'status') === 'APPROVED' ? (
                  <Button size="sm" variant="outline" onClick={() => payCorrectionMutation.mutate(num(r, 'id'))}>
                    确认发放
                  </Button>
                ) : null,
            },
          ]}
          data={correctionsQuery.data ?? []}
          rowKey={(r) => num(r, 'id')}
          loading={correctionsQuery.isLoading}
        />
      ) : null}

      <Dialog open={periodOpen} onOpenChange={setPeriodOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建薪资周期</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="text-muted-foreground">周期名称 *</label>
              <Input value={periodForm.periodName} onChange={(e) => setPeriodForm((p) => ({ ...p, periodName: e.target.value }))} />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">开始日期 *</label>
                <Input type="date" value={periodForm.startDate} onChange={(e) => setPeriodForm((p) => ({ ...p, startDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">结束日期 *</label>
                <Input type="date" value={periodForm.endDate} onChange={(e) => setPeriodForm((p) => ({ ...p, endDate: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">发薪日 *</label>
                <Input type="date" value={periodForm.payDate} onChange={(e) => setPeriodForm((p) => ({ ...p, payDate: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">发薪频率</label>
                <Select value={periodForm.frequency} onValueChange={(v) => setPeriodForm((p) => ({ ...p, frequency: String(v ?? 'MONTHLY') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="MONTHLY">按月 (MONTHLY)</SelectItem>
                    <SelectItem value="SEMI_MONTHLY">半月 (SEMI_MONTHLY)</SelectItem>
                    <SelectItem value="WEEKLY">按周 (WEEKLY)</SelectItem>
                  </SelectContent>
                </Select>
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setPeriodOpen(false)}>取消</Button>
            <Button size="sm" disabled={createPeriodMutation.isPending} onClick={() => createPeriodMutation.mutate()}>保存周期</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={empCompOpen} onOpenChange={setEmpCompOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新增员工定薪档案</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="text-muted-foreground">员工 *</label>
              <UnifiedOrgPicker
                mode="employee"
                value={empCompForm.employeeId}
                onChange={(v) => setEmpCompForm((p) => ({ ...p, employeeId: typeof v === 'number' ? v : undefined }))}
              />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">薪资结构</label>
              <Select value={empCompForm.structureId} onValueChange={(v) => setEmpCompForm((p) => ({ ...p, structureId: String(v ?? '') }))}>
                <SelectTrigger><SelectValue placeholder="选择薪资结构（可选）" /></SelectTrigger>
                <SelectContent>
                  {(structuresQuery.data ?? []).map((s) => (
                    <SelectItem key={num(s, 'id')} value={String(num(s, 'id'))}>{str(s, 'structureName', 'name')}</SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">核定月薪总额（元）*</label>
                <Input type="number" value={empCompForm.totalSalary} onChange={(e) => setEmpCompForm((p) => ({ ...p, totalSalary: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">生效日期 *</label>
                <Input type="date" value={empCompForm.effectiveDate} onChange={(e) => setEmpCompForm((p) => ({ ...p, effectiveDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setEmpCompOpen(false)}>取消</Button>
            <Button size="sm" disabled={createEmpCompMutation.isPending} onClick={() => createEmpCompMutation.mutate()}>保存定薪</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={changeOpen} onOpenChange={setChangeOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建调薪变更单</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="space-y-1">
              <label className="text-muted-foreground">员工 *</label>
              <UnifiedOrgPicker
                mode="employee"
                value={changeForm.employeeId}
                onChange={(v) => setChangeForm((p) => ({ ...p, employeeId: typeof v === 'number' ? v : undefined }))}
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">变更类型</label>
                <Select value={changeForm.changeType} onValueChange={(v) => setChangeForm((p) => ({ ...p, changeType: String(v ?? 'RAISE') }))}>
                  <SelectTrigger><SelectValue /></SelectTrigger>
                  <SelectContent>
                    <SelectItem value="RAISE">常规调薪 (RAISE)</SelectItem>
                    <SelectItem value="PROMOTION">晋升调薪 (PROMOTION)</SelectItem>
                    <SelectItem value="PERFORMANCE_BONUS">绩效奖金 (PERFORMANCE_BONUS)</SelectItem>
                    <SelectItem value="BONUS">专项奖金 (BONUS)</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">生效日期 *</label>
                <Input type="date" value={changeForm.effectiveDate} onChange={(e) => setChangeForm((p) => ({ ...p, effectiveDate: e.target.value }))} />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">调前月薪（元）</label>
                <Input type="number" value={changeForm.beforeTotal} onChange={(e) => setChangeForm((p) => ({ ...p, beforeTotal: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">调后月薪 / 金额（元）*</label>
                <Input type="number" value={changeForm.afterTotal} onChange={(e) => setChangeForm((p) => ({ ...p, afterTotal: e.target.value }))} />
              </div>
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">调薪原因</label>
              <Textarea value={changeForm.reason} onChange={(e) => setChangeForm((p) => ({ ...p, reason: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setChangeOpen(false)}>取消</Button>
            <Button size="sm" disabled={createChangeMutation.isPending} onClick={() => createChangeMutation.mutate()}>提交创建</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={schemeOpen} onOpenChange={setSchemeOpen}>
        <DialogContent>
          <DialogHeader><DialogTitle>新建社保福利方案</DialogTitle></DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">方案编码 *</label>
                <Input value={schemeForm.schemeCode} onChange={(e) => setSchemeForm((p) => ({ ...p, schemeCode: e.target.value }))} placeholder="SH_2027_STD" />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">方案名称 *</label>
                <Input value={schemeForm.schemeName} onChange={(e) => setSchemeForm((p) => ({ ...p, schemeName: e.target.value }))} placeholder="上海五险一金标准方案" />
              </div>
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div className="space-y-1">
                <label className="text-muted-foreground">参保城市 *</label>
                <Input value={schemeForm.city} onChange={(e) => setSchemeForm((p) => ({ ...p, city: e.target.value }))} />
              </div>
              <div className="space-y-1">
                <label className="text-muted-foreground">生效日期 *</label>
                <Input type="date" value={schemeForm.effectiveDate} onChange={(e) => setSchemeForm((p) => ({ ...p, effectiveDate: e.target.value }))} />
              </div>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" size="sm" onClick={() => setSchemeOpen(false)}>取消</Button>
            <Button size="sm" disabled={createSchemeMutation.isPending} onClick={() => createSchemeMutation.mutate()}>保存方案</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

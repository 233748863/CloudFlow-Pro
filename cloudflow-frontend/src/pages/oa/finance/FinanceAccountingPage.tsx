import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowsLeftRight,
  IconBook,
  IconBuildingBank,
  IconCheck,
  IconFileInvoice,
  IconPlus,
  IconRefresh,
  IconRotate2,
  IconUpload,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { KpiBoard } from '@/components/ui/kpi-board';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import {
  oaAccountingApi,
  type FinAccountVO,
  type FinApVO,
  type FinBankStatementVO,
  type FinVoucherVO,
} from '@/services/oa/accounting';
import { getErrorMessage } from '@/utils/errorMessage';

type TabKey = 'vouchers' | 'accounts' | 'ap' | 'bank';

function fmtMoney(val?: number) {
  return `¥${Number(val ?? 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export default function FinanceAccountingPage() {
  const queryClient = useQueryClient();
  const [tab, setTab] = React.useState<TabKey>('vouchers');
  const [periodMonth, setPeriodMonth] = React.useState(() => new Date().toISOString().slice(0, 7));

  // Dialog states
  const [voucherOpen, setVoucherOpen] = React.useState(false);
  const [voucherForm, setVoucherForm] = React.useState({
    summary: '',
    voucherWord: '记',
    debitAccountCode: '660202',
    creditAccountCode: '1002',
    amount: '',
    autoPost: true,
  });
  const [accountOpen, setAccountOpen] = React.useState(false);
  const [accountForm, setAccountForm] = React.useState({
    accountCode: '',
    accountName: '',
    accountType: 'EXPENSE',
    balanceDirection: 'DEBIT',
    auxiliaryType: 'DEPT',
  });
  const [apOpen, setApOpen] = React.useState(false);
  const [apForm, setApForm] = React.useState({
    supplierName: '',
    sourceNo: '',
    totalAmount: '',
    dueDate: '',
    remark: '',
  });
  const [settleTarget, setSettleTarget] = React.useState<FinApVO | null>(null);
  const [settleAmount, setSettleAmount] = React.useState('');
  const [bankImportOpen, setBankImportOpen] = React.useState(false);
  const [bankCsv, setBankCsv] = React.useState(
    '6225880100001234,招商银行,2027-01-02,CMB20270102001,OUT,15000.00,星辰云供应商,采购货款\n6225880100001234,招商银行,2027-01-02,CMB20270102002,IN,88000.00,华为客户,年度软件服务回款',
  );
  const [claimTarget, setClaimTarget] = React.useState<FinBankStatementVO | null>(null);
  const [claimForm, setClaimForm] = React.useState({
    bizType: 'CRM_RECEIVABLE',
    bizNo: '',
    accountCode: '1122',
    generateVoucher: true,
  });

  const accountsQuery = useQuery({
    queryKey: ['oa-fin', 'accounts'],
    queryFn: () => oaAccountingApi.listAccounts(),
  });

  const vouchersQuery = useQuery({
    queryKey: ['oa-fin', 'vouchers', periodMonth],
    queryFn: () => oaAccountingApi.listVouchers({ periodMonth }),
  });

  const trialBalanceQuery = useQuery({
    queryKey: ['oa-fin', 'trial-balance', periodMonth],
    queryFn: () => oaAccountingApi.getTrialBalance(periodMonth),
  });

  const apQuery = useQuery({
    queryKey: ['oa-fin', 'ap'],
    queryFn: () => oaAccountingApi.listAp(),
  });

  const apAgingQuery = useQuery({
    queryKey: ['oa-fin', 'ap-aging'],
    queryFn: () => oaAccountingApi.getApAging(),
  });

  const bankQuery = useQuery({
    queryKey: ['oa-fin', 'bank'],
    queryFn: () => oaAccountingApi.listBankStatements(),
  });

  const invalidateAll = async () => {
    await queryClient.invalidateQueries({ queryKey: ['oa-fin'] });
  };

  const createVoucherMut = useMutation({
    mutationFn: () => {
      const amt = Number(voucherForm.amount);
      if (!voucherForm.summary.trim() || !Number.isFinite(amt) || amt <= 0) {
        throw new Error('请填写摘要与大于 0 的金额');
      }
      return oaAccountingApi.createVoucher({
        summary: voucherForm.summary.trim(),
        voucherWord: voucherForm.voucherWord,
        autoPost: voucherForm.autoPost,
        lines: [
          { accountCode: voucherForm.debitAccountCode.trim(), debitAmount: amt, creditAmount: 0 },
          { accountCode: voucherForm.creditAccountCode.trim(), debitAmount: 0, creditAmount: amt },
        ],
      });
    },
    onSuccess: async () => {
      toast.success('借贷记账凭证已生成');
      setVoucherOpen(false);
      setVoucherForm({ summary: '', voucherWord: '记', debitAccountCode: '660202', creditAccountCode: '1002', amount: '', autoPost: true });
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '创建凭证失败')),
  });

  const postVoucherMut = useMutation({
    mutationFn: (id: number) => oaAccountingApi.postVoucher(id),
    onSuccess: async () => {
      toast.success('凭证已过账入总账');
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '凭证过账失败')),
  });

  const reverseVoucherMut = useMutation({
    mutationFn: (id: number) => oaAccountingApi.reverseVoucher(id, '财务手工红字冲销'),
    onSuccess: async () => {
      toast.success('已生成红字冲销凭证');
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '红字冲销失败')),
  });

  const saveAccountMut = useMutation({
    mutationFn: () => oaAccountingApi.saveAccount(accountForm),
    onSuccess: async () => {
      toast.success('会计科目已保存');
      setAccountOpen(false);
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存科目失败')),
  });

  const createApMut = useMutation({
    mutationFn: () =>
      oaAccountingApi.createAp({
        supplierName: apForm.supplierName.trim(),
        sourceNo: apForm.sourceNo.trim() || undefined,
        dueDate: apForm.dueDate || undefined,
        totalAmount: Number(apForm.totalAmount),
        remark: apForm.remark.trim() || undefined,
      }),
    onSuccess: async () => {
      toast.success('应付账款台账已立账');
      setApOpen(false);
      setApForm({ supplierName: '', sourceNo: '', totalAmount: '', dueDate: '', remark: '' });
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '登记应付账款失败')),
  });

  const settleApMut = useMutation({
    mutationFn: () => oaAccountingApi.settleAp(settleTarget!.apId, Number(settleAmount), '财务手工核销'),
    onSuccess: async () => {
      toast.success('应付账款核销成功');
      setSettleTarget(null);
      setSettleAmount('');
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '应付核销失败')),
  });

  const importBankMut = useMutation({
    mutationFn: () => {
      const lines = bankCsv
        .split(/\r?\n/)
        .map((line) => line.trim())
        .filter(Boolean);
      const rows = lines.map((line) => {
        const parts = line.split(',').map((s) => s.trim());
        return {
          bankAccountNo: parts[0] || '',
          bankName: parts[1] || '对公银行',
          txDate: parts[2] || undefined,
          serialNo: parts[3] || '',
          direction: (parts[4]?.toUpperCase() === 'IN' ? 'IN' : 'OUT') as 'IN' | 'OUT',
          amount: Number(parts[5] || 0),
          counterpartyName: parts[6] || '',
          purpose: parts[7] || '',
        };
      });
      return oaAccountingApi.importBankStatements(rows);
    },
    onSuccess: async (res) => {
      toast.success(`银行流水导入成功 ${res.importedCount} 条，自动去重跳过 ${res.skippedDuplicates} 条`);
      setBankImportOpen(false);
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '银行流水导入失败')),
  });

  const autoMatchMut = useMutation({
    mutationFn: () => oaAccountingApi.autoMatchStatements(),
    onSuccess: async (res) => {
      toast.success(`自动勾稽完成：匹配 ${res.matchedCount} 条，待人工认领 ${res.remainingUnmatched} 条`);
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '自动对账失败')),
  });

  const claimBankMut = useMutation({
    mutationFn: () =>
      oaAccountingApi.claimStatement(claimTarget!.statementId, {
        bizType: claimForm.bizType,
        bizNo: claimForm.bizNo.trim() || undefined,
        accountCode: claimForm.accountCode.trim() || undefined,
        generateVoucher: claimForm.generateVoucher,
      }),
    onSuccess: async () => {
      toast.success('银行流水认领完成');
      setClaimTarget(null);
      await invalidateAll();
    },
    onError: (err) => toast.error(getErrorMessage(err, '流水认领失败')),
  });

  const voucherColumns: DataTableColumn<FinVoucherVO>[] = [
    {
      key: 'voucherNo',
      title: '凭证号 / 日期',
      render: (r) => (
        <div>
          <div className="font-mono font-medium">{r.voucherWord} · {r.voucherNo}</div>
          <div className="text-xs text-muted-foreground">{r.voucherDate} · {r.sourceType}{r.sourceNo ? ` (${r.sourceNo})` : ''}</div>
        </div>
      ),
    },
    {
      key: 'summary',
      title: '摘要与借贷分录',
      render: (r) => (
        <div className="space-y-0.5">
          <div className="font-medium text-sm">{r.summary}</div>
          {(r.lines ?? []).map((l) => (
            <div key={l.lineId ?? `${l.lineNo}-${l.accountCode}`} className="text-xs text-muted-foreground">
              {l.debitAmount !== 0 ? '借' : '贷'} {l.accountCode} {l.accountName}：{fmtMoney(l.debitAmount !== 0 ? l.debitAmount : l.creditAmount)}
            </div>
          ))}
        </div>
      ),
    },
    {
      key: 'amount',
      title: '借 / 贷合计',
      render: (r) => (
        <div className="font-mono text-xs tabular-nums">
          <div>借 {fmtMoney(r.totalDebit)}</div>
          <div>贷 {fmtMoney(r.totalCredit)}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (r) => (
        <Badge tone={r.status === 'POSTED' ? 'success' : r.status === 'REVERSED' ? 'warning' : 'neutral'}>
          {r.status === 'POSTED' ? '已过账' : r.status === 'REVERSED' ? '已冲销' : '草稿'}
        </Badge>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 140,
      align: 'right',
      render: (r) => (
        <div className="flex items-center justify-end gap-1">
          {r.status === 'DRAFT' && (
            <Button size="xs" variant="outline" onClick={() => postVoucherMut.mutate(r.voucherId)}>
              <IconCheck className="size-3.5" />
              过账
            </Button>
          )}
          {r.status === 'POSTED' && (
            <Button size="xs" variant="outline" onClick={() => reverseVoucherMut.mutate(r.voucherId)}>
              <IconRotate2 className="size-3.5" />
              冲销
            </Button>
          )}
        </div>
      ),
    },
  ];

  const accountColumns: DataTableColumn<FinAccountVO>[] = [
    { key: 'accountCode', title: '科目编码', render: (r) => <span className="font-mono font-medium">{r.accountCode}</span> },
    { key: 'accountName', title: '科目名称', render: (r) => r.accountName },
    { key: 'accountType', title: '大类', render: (r) => <Badge tone="info">{r.accountType}</Badge> },
    { key: 'balanceDirection', title: '方向', render: (r) => (r.balanceDirection === 'DEBIT' ? '借方' : '贷方') },
    { key: 'auxiliaryType', title: '辅助核算', render: (r) => r.auxiliaryType || 'NONE' },
    { key: 'status', title: '状态', render: (r) => <Badge tone={r.status === 'ACTIVE' ? 'success' : 'neutral'}>{r.status}</Badge> },
  ];

  const apColumns: DataTableColumn<FinApVO>[] = [
    {
      key: 'apNo',
      title: '应付单号 / 供应商',
      render: (r) => (
        <div>
          <div className="font-medium">{r.supplierName}</div>
          <div className="font-mono text-xs text-muted-foreground">{r.apNo} · {r.sourceType}</div>
        </div>
      ),
    },
    { key: 'dueDate', title: '立账 / 到期日', render: (r) => <span className="font-mono text-xs">{r.billDate} → {r.dueDate}</span> },
    {
      key: 'amounts',
      title: '总额 / 未付余额',
      render: (r) => (
        <div className="font-mono text-xs tabular-nums">
          <div>总 {fmtMoney(r.totalAmount)}</div>
          <div className="text-amber-700">未付 {fmtMoney(r.unpaidAmount)}</div>
        </div>
      ),
    },
    {
      key: 'status',
      title: '状态 / 逾期',
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Badge tone={r.status === 'PAID' ? 'success' : r.overdueDays > 0 ? 'danger' : 'warning'}>{r.status}</Badge>
          {r.overdueDays > 0 && <span className="text-xs text-destructive">逾期 {r.overdueDays} 天</span>}
        </div>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (r) =>
        r.unpaidAmount > 0 ? (
          <Button
            size="xs"
            variant="outline"
            onClick={() => {
              setSettleTarget(r);
              setSettleAmount(String(r.unpaidAmount));
            }}
          >
            付款核销
          </Button>
        ) : null,
    },
  ];

  const bankColumns: DataTableColumn<FinBankStatementVO>[] = [
    {
      key: 'serial',
      title: '交易日期 / 流水号',
      render: (r) => (
        <div>
          <div className="font-mono text-xs font-medium">{r.serialNo}</div>
          <div className="text-xs text-muted-foreground">{r.txDate} · {r.bankName || r.bankAccountNo}</div>
        </div>
      ),
    },
    {
      key: 'dir',
      title: '收支与金额',
      render: (r) => (
        <div className="flex items-center gap-1.5">
          <Badge tone={r.direction === 'IN' ? 'success' : 'warning'}>{r.direction === 'IN' ? '收款' : '付款'}</Badge>
          <span className="font-mono font-medium tabular-nums">{fmtMoney(r.amount)}</span>
        </div>
      ),
    },
    {
      key: 'cp',
      title: '对方户名与附言',
      render: (r) => (
        <div>
          <div className="text-sm">{r.counterpartyName || '-'}</div>
          <div className="text-xs text-muted-foreground">{r.purpose || '-'}</div>
        </div>
      ),
    },
    {
      key: 'match',
      title: '对账状态',
      render: (r) => (
        <div>
          <Badge tone={r.matchStatus === 'MATCHED' ? 'success' : 'neutral'}>
            {r.matchStatus === 'MATCHED' ? `已认领 (${r.matchedBizNo || r.matchedBizType})` : '未认领'}
          </Badge>
        </div>
      ),
    },
    {
      key: 'actions',
      title: '操作',
      width: 110,
      align: 'right',
      render: (r) =>
        r.matchStatus !== 'MATCHED' ? (
          <Button
            size="xs"
            variant="outline"
            onClick={() => {
              setClaimTarget(r);
              setClaimForm({
                bizType: r.direction === 'IN' ? 'CRM_RECEIVABLE' : 'OA_PAYMENT',
                bizNo: '',
                accountCode: r.direction === 'IN' ? '1122' : '2202',
                generateVoucher: true,
              });
            }}
          >
            认领生凭
          </Button>
        ) : null,
    },
  ];

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        title="业财一体核算与对账中心"
        subtitle="企业会计科目表、自动借贷记账凭证与试算平衡、统一应付台账账龄、银行流水导入与智能对账"
        actions={
          <div className="flex items-center gap-2">
            <Input
              type="month"
              value={periodMonth}
              onChange={(e) => setPeriodMonth(e.target.value)}
              className="w-36"
            />
            <Button size="sm" variant="outline" onClick={() => void invalidateAll()}>
              <IconRefresh className="size-3.5" />
              刷新
            </Button>
            {tab === 'vouchers' && (
              <Button size="sm" onClick={() => setVoucherOpen(true)}>
                <IconPlus className="size-3.5" />
                录入凭证
              </Button>
            )}
            {tab === 'accounts' && (
              <Button size="sm" onClick={() => setAccountOpen(true)}>
                <IconPlus className="size-3.5" />
                新增科目
              </Button>
            )}
            {tab === 'ap' && (
              <Button size="sm" onClick={() => setApOpen(true)}>
                <IconPlus className="size-3.5" />
                登记应付
              </Button>
            )}
            {tab === 'bank' && (
              <>
                <Button size="sm" variant="outline" disabled={autoMatchMut.isPending} onClick={() => autoMatchMut.mutate()}>
                  <IconArrowsLeftRight className="size-3.5" />
                  自动勾稽对账
                </Button>
                <Button size="sm" onClick={() => setBankImportOpen(true)}>
                  <IconUpload className="size-3.5" />
                  导入流水
                </Button>
              </>
            )}
          </div>
        }
        filterBar={
          <div className="flex flex-wrap gap-1.5">
            <Button size="sm" variant={tab === 'vouchers' ? 'default' : 'outline'} onClick={() => setTab('vouchers')}>
              <IconFileInvoice className="size-3.5" />
              记账凭证与试算平衡
            </Button>
            <Button size="sm" variant={tab === 'accounts' ? 'default' : 'outline'} onClick={() => setTab('accounts')}>
              <IconBook className="size-3.5" />
              会计科目表
            </Button>
            <Button size="sm" variant={tab === 'ap' ? 'default' : 'outline'} onClick={() => setTab('ap')}>
              统一应付台账与账龄
            </Button>
            <Button size="sm" variant={tab === 'bank' ? 'default' : 'outline'} onClick={() => setTab('bank')}>
              <IconBuildingBank className="size-3.5" />
              银行流水对账
            </Button>
          </div>
        }
      />

      <div className="flex min-h-0 flex-1 flex-col gap-3 p-4">
        <KpiBoard
          items={[
            {
              id: 'tb',
              label: `${periodMonth} 试算平衡`,
              value: trialBalanceQuery.data?.balanced === false ? '不平' : '借贷平衡',
              tone: trialBalanceQuery.data?.balanced === false ? 'danger' : 'success',
            },
            {
              id: 'dr',
              label: '本期已过账发生额',
              value: fmtMoney(trialBalanceQuery.data?.totalDebit),
              tone: 'info',
            },
            {
              id: 'ap',
              label: '未结清应付余额',
              value: fmtMoney(apAgingQuery.data?.totalUnpaid),
              tone: 'warning',
            },
            {
              id: 'bank',
              label: '待认领银行流水',
              value: (bankQuery.data ?? []).filter((b) => b.matchStatus === 'UNMATCHED').length,
              tone: 'default',
            },
          ]}
        />

        {tab === 'vouchers' && (
          <DataTablePro
            className="min-h-0 flex-1"
            columns={voucherColumns}
            data={vouchersQuery.data ?? []}
            rowKey={(r) => r.voucherId}
            loading={vouchersQuery.isLoading}
          />
        )}
        {tab === 'accounts' && (
          <DataTablePro
            className="min-h-0 flex-1"
            columns={accountColumns}
            data={accountsQuery.data ?? []}
            rowKey={(r) => r.accountId}
            loading={accountsQuery.isLoading}
          />
        )}
        {tab === 'ap' && (
          <DataTablePro
            className="min-h-0 flex-1"
            columns={apColumns}
            data={apQuery.data ?? []}
            rowKey={(r) => r.apId}
            loading={apQuery.isLoading}
          />
        )}
        {tab === 'bank' && (
          <DataTablePro
            className="min-h-0 flex-1"
            columns={bankColumns}
            data={bankQuery.data ?? []}
            rowKey={(r) => r.statementId}
            loading={bankQuery.isLoading}
          />
        )}
      </div>

      <Dialog open={voucherOpen} onOpenChange={setVoucherOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle>手工录入借贷记账凭证</DialogTitle>
            <DialogDescription>严格执行有借必有贷、借贷必相等校验，过账后不可删除仅支持红字冲销</DialogDescription>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="text-muted-foreground">凭证摘要</label>
              <Input value={voucherForm.summary} onChange={(e) => setVoucherForm((p) => ({ ...p, summary: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">借方科目编码</label>
              <Input value={voucherForm.debitAccountCode} onChange={(e) => setVoucherForm((p) => ({ ...p, debitAccountCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">贷方科目编码</label>
              <Input value={voucherForm.creditAccountCode} onChange={(e) => setVoucherForm((p) => ({ ...p, creditAccountCode: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-muted-foreground">借贷发生额（CNY）</label>
              <Input type="number" value={voucherForm.amount} onChange={(e) => setVoucherForm((p) => ({ ...p, amount: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setVoucherOpen(false)}>取消</Button>
            <Button disabled={createVoucherMut.isPending} onClick={() => createVoucherMut.mutate()}>保存并过账</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={accountOpen} onOpenChange={setAccountOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader><DialogTitle>新增/编辑会计科目</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="text-muted-foreground">科目编码</label>
              <Input value={accountForm.accountCode} onChange={(e) => setAccountForm((p) => ({ ...p, accountCode: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">科目名称</label>
              <Input value={accountForm.accountName} onChange={(e) => setAccountForm((p) => ({ ...p, accountName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">大类(ASSET/LIABILITY/REVENUE/EXPENSE)</label>
              <Input value={accountForm.accountType} onChange={(e) => setAccountForm((p) => ({ ...p, accountType: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">余额方向(DEBIT/CREDIT)</label>
              <Input value={accountForm.balanceDirection} onChange={(e) => setAccountForm((p) => ({ ...p, balanceDirection: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setAccountOpen(false)}>取消</Button>
            <Button disabled={saveAccountMut.isPending} onClick={() => saveAccountMut.mutate()}>保存</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={apOpen} onOpenChange={setApOpen}>
        <DialogContent className="max-w-md">
          <DialogHeader><DialogTitle>登记应付账款</DialogTitle></DialogHeader>
          <div className="grid grid-cols-2 gap-3 py-2 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="text-muted-foreground">供应商名称</label>
              <Input value={apForm.supplierName} onChange={(e) => setApForm((p) => ({ ...p, supplierName: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">应付金额</label>
              <Input type="number" value={apForm.totalAmount} onChange={(e) => setApForm((p) => ({ ...p, totalAmount: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">应付到期日</label>
              <Input type="date" value={apForm.dueDate} onChange={(e) => setApForm((p) => ({ ...p, dueDate: e.target.value }))} />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="text-muted-foreground">来源单号 / 备注</label>
              <Input value={apForm.sourceNo} onChange={(e) => setApForm((p) => ({ ...p, sourceNo: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setApOpen(false)}>取消</Button>
            <Button disabled={createApMut.isPending} onClick={() => createApMut.mutate()}>确认立账</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(settleTarget)} onOpenChange={(o) => { if (!o) setSettleTarget(null); }}>
        <DialogContent className="max-w-sm">
          <DialogHeader><DialogTitle>核销应付账款 — {settleTarget?.supplierName}</DialogTitle></DialogHeader>
          <div className="space-y-2 py-2 text-xs">
            <div>当前未付余额：<span className="font-mono font-semibold">{fmtMoney(settleTarget?.unpaidAmount)}</span></div>
            <Input type="number" value={settleAmount} onChange={(e) => setSettleAmount(e.target.value)} placeholder="本次核销金额" />
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setSettleTarget(null)}>取消</Button>
            <Button disabled={settleApMut.isPending} onClick={() => settleApMut.mutate()}>确认核销</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={bankImportOpen} onOpenChange={setBankImportOpen}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>批量导入银行对账流水（CSV）</DialogTitle>
            <DialogDescription>每行格式：本方账号,开户行,交易日期,流水号,IN/OUT,金额,对方户名,附言（按账号+流水号自动去重）</DialogDescription>
          </DialogHeader>
          <textarea
            className="h-44 w-full rounded-md border border-input bg-background p-2 font-mono text-xs"
            value={bankCsv}
            onChange={(e) => setBankCsv(e.target.value)}
          />
          <DialogFooter>
            <Button variant="outline" onClick={() => setBankImportOpen(false)}>取消</Button>
            <Button disabled={importBankMut.isPending} onClick={() => importBankMut.mutate()}>导入流水</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(claimTarget)} onOpenChange={(o) => { if (!o) setClaimTarget(null); }}>
        <DialogContent className="max-w-md">
          <DialogHeader>
            <DialogTitle>人工认领流水并自动生成凭证</DialogTitle>
            <DialogDescription>流水号 {claimTarget?.serialNo} · {fmtMoney(claimTarget?.amount)}</DialogDescription>
          </DialogHeader>
          <div className="space-y-3 py-2 text-xs">
            <div className="space-y-1">
              <label className="text-muted-foreground">业务类型 (CRM_RECEIVABLE / OA_PAYMENT / OA_EXPENSE / AP_LEDGER)</label>
              <Input value={claimForm.bizType} onChange={(e) => setClaimForm((p) => ({ ...p, bizType: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">关联业务单号</label>
              <Input value={claimForm.bizNo} onChange={(e) => setClaimForm((p) => ({ ...p, bizNo: e.target.value }))} />
            </div>
            <div className="space-y-1">
              <label className="text-muted-foreground">对方会计科目编码（收款默认 1122 应收，付款默认 2202 应付）</label>
              <Input value={claimForm.accountCode} onChange={(e) => setClaimForm((p) => ({ ...p, accountCode: e.target.value }))} />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setClaimTarget(null)}>取消</Button>
            <Button disabled={claimBankMut.isPending} onClick={() => claimBankMut.mutate()}>认领并生成过账凭证</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlus, IconTrash } from '@tabler/icons-react';
import {
  assignCrmCustomerOwner,
  deleteCrmTerritory,
  listCrmCustomerPoolLogs,
  listCrmTerritoryTree,
  releaseCrmCustomerToPool,
  revealCrmContactSensitive,
  revealCrmCustomerSensitive,
  saveCrmContact,
  saveCrmTerritory,
  submitCrmCustomerCredit,
  updateCrmCustomer,
  type CrmContactSavePayload,
  type CrmCustomerDrawerData,
  type CrmTerritoryVO,
} from '@/services/crm/customers';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { CRM_POOL_ACTION_LABELS, labelOf } from '@/lib/enum-labels';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';

/* ==================== 1. 编辑客户 ==================== */
export function CrmCustomerEditDialog({
  open,
  onOpenChange,
  overview,
  canViewPlaintext = false,
  onSuccess,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  overview: CrmCustomerDrawerData['overview'] | null;
  canViewPlaintext?: boolean;
  onSuccess: () => void;
}) {
  const [form, setForm] = React.useState({
    customerName: '',
    levelCode: 'B',
    industry: '',
    phone: '',
    email: '',
    province: '',
    city: '',
    address: '',
    customerTags: '',
    remark: '',
  });
  const [loadedVersion, setLoadedVersion] = React.useState<number | undefined>(undefined);
  const [loadingPlaintext, setLoadingPlaintext] = React.useState(false);

  React.useEffect(() => {
    if (!open || !overview) return;
    let active = true;
    setLoadedVersion(overview.version);
    setForm({
      customerName: overview.customerName || '',
      levelCode: overview.levelCode || 'B',
      industry: overview.industry || '',
      phone: overview.phone || '',
      email: overview.email || '',
      province: overview.province || '',
      city: overview.city || '',
      address: overview.address || '',
      customerTags: overview.customerTags || '',
      remark: overview.remark || '',
    });

    if (!canViewPlaintext) {
      setLoadingPlaintext(false);
      return;
    }
    setLoadingPlaintext(true);
    revealCrmCustomerSensitive(overview.customerId, 'EDIT')
      .then((plain) => {
        if (!active) return;
        setForm((prev) => ({
          ...prev,
          phone: plain.phone ?? '',
          email: plain.email ?? '',
          address: plain.address ?? '',
        }));
        if (plain.version !== undefined) {
          setLoadedVersion(plain.version);
        }
      })
      .catch((err) => {
        if (!active) return;
        toast({ message: getErrorMessage(err, '加载客户敏感明文失败，敏感字段保存时将保留原值'), state: 'warning' });
      })
      .finally(() => {
        if (active) setLoadingPlaintext(false);
      });

    return () => {
      active = false;
    };
  }, [open, overview, canViewPlaintext]);

  const mutation = useMutation({
    mutationFn: () =>
      updateCrmCustomer({
        customerId: overview!.customerId,
        version: loadedVersion ?? overview?.version,
        ...form,
      }),
    onSuccess: () => {
      toast({ message: '客户资料已更新', state: 'success' });
      onOpenChange(false);
      onSuccess();
    },
    onError: (err) => toast({ message: getErrorMessage(err, '更新客户失败'), state: 'error' }),
  });

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[520px]">
        <DialogHeader>
          <DialogTitle>编辑客户档案</DialogTitle>
          <DialogDescription>
            {loadingPlaintext
              ? '正在加载敏感字段明文（已记入审计日志）…'
              : canViewPlaintext
                ? '已自动加载敏感字段明文，防止保存时被脱敏星号覆盖'
                : '当前角色无敏感明文权限，敏感字段保持只读并保留库中原值'}
          </DialogDescription>
        </DialogHeader>
        <div className="grid grid-cols-2 gap-3 p-5 text-xs">
          <div className="col-span-2 space-y-1">
            <label className="font-medium text-foreground">客户名称 *</label>
            <Input
              value={form.customerName}
              onChange={(e) => setForm((p) => ({ ...p, customerName: e.target.value }))}
            />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">客户分层</label>
            <Select
              value={form.levelCode}
              onValueChange={(v) => {
                if (v) setForm((p) => ({ ...p, levelCode: v }));
              }}
            >
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="VIP">VIP 战略</SelectItem>
                <SelectItem value="A">A 级（重点）</SelectItem>
                <SelectItem value="B">B 级（成长）</SelectItem>
                <SelectItem value="C">C 级（普通）</SelectItem>
              </SelectContent>
            </Select>
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">所属行业</label>
            <Input value={form.industry} onChange={(e) => setForm((p) => ({ ...p, industry: e.target.value }))} />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">联系电话</label>
            <Input
              value={form.phone}
              disabled={loadingPlaintext || !canViewPlaintext}
              onChange={(e) => setForm((p) => ({ ...p, phone: e.target.value }))}
            />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">联系邮箱</label>
            <Input
              value={form.email}
              disabled={loadingPlaintext || !canViewPlaintext}
              onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
            />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">所在城市</label>
            <Input value={form.city} onChange={(e) => setForm((p) => ({ ...p, city: e.target.value }))} />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">客户标签</label>
            <Input value={form.customerTags} onChange={(e) => setForm((p) => ({ ...p, customerTags: e.target.value }))} />
          </div>
          <div className="col-span-2 space-y-1">
            <label className="font-medium text-foreground">详细地址</label>
            <Input
              value={form.address}
              disabled={loadingPlaintext || !canViewPlaintext}
              onChange={(e) => setForm((p) => ({ ...p, address: e.target.value }))}
            />
          </div>
          <div className="col-span-2 space-y-1">
            <label className="font-medium text-foreground">备注</label>
            <Textarea
              className="min-h-16"
              value={form.remark}
              onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))}
            />
          </div>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>取消</Button>
          <Button
            disabled={!form.customerName.trim() || loadingPlaintext || mutation.isPending}
            onClick={() => mutation.mutate()}
          >
            {loadingPlaintext ? '加载明文中…' : '保存修改'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/* ==================== 2. 退回公海 / 指派负责人 ==================== */
export function CrmCustomerPoolActionDialog({
  mode,
  customerId,
  customerName,
  onClose,
  onSuccess,
}: {
  mode: 'RELEASE' | 'ASSIGN' | null;
  customerId: number | null;
  customerName?: string;
  onClose: () => void;
  onSuccess: () => void;
}) {
  const [ownerId, setOwnerId] = React.useState<number | undefined>(undefined);
  const [ownerName, setOwnerName] = React.useState('');
  const [reason, setReason] = React.useState('');

  React.useEffect(() => {
    if (mode) {
      setOwnerId(undefined);
      setOwnerName('');
      setReason('');
    }
  }, [mode, customerId]);

  const mutation = useMutation({
    mutationFn: async () => {
      if (!customerId) return;
      if (mode === 'RELEASE') {
        await releaseCrmCustomerToPool(customerId, reason.trim() || '主动退回公海');
      } else if (mode === 'ASSIGN' && ownerId) {
        await assignCrmCustomerOwner({
          customerId,
          ownerId,
          ownerName: ownerName || undefined,
          reason: reason.trim() || undefined,
        });
      }
    },
    onSuccess: () => {
      toast({
        message: mode === 'RELEASE' ? '客户已退回公海池' : '客户负责人已指派',
        state: 'success',
      });
      onClose();
      onSuccess();
    },
    onError: (err) => toast({ message: getErrorMessage(err, '操作失败'), state: 'error' }),
  });

  return (
    <Dialog open={mode !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent className="w-[440px]">
        <DialogHeader>
          <DialogTitle>{mode === 'RELEASE' ? '退回客户至公海池' : '指派客户负责人'}</DialogTitle>
          <DialogDescription>{customerName || `客户 #${customerId}`}</DialogDescription>
        </DialogHeader>
        <div className="space-y-3 p-5 text-xs">
          {mode === 'ASSIGN' ? (
            <div className="space-y-1">
              <label className="font-medium text-foreground">新负责人 *</label>
              <UnifiedOrgPicker
                mode="user"
                placeholder="搜索并选择新负责人…"
                value={ownerId}
                onChange={(val, items) => {
                  setOwnerId(typeof val === 'number' ? val : undefined);
                  setOwnerName(items[0]?.name ?? '');
                }}
              />
            </div>
          ) : null}
          <div className="space-y-1">
            <label className="font-medium text-foreground">
              {mode === 'RELEASE' ? '退回原因 *' : '指派说明（可选）'}
            </label>
            <Textarea
              rows={3}
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              placeholder={mode === 'RELEASE' ? '填写退回公海原因…' : '填写交接说明…'}
            />
          </div>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={onClose}>取消</Button>
          <Button
            disabled={
              mutation.isPending ||
              (mode === 'ASSIGN' && !ownerId) ||
              (mode === 'RELEASE' && !reason.trim())
            }
            onClick={() => mutation.mutate()}
          >
            确认提交
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/* ==================== 3. 公海流转日志抽屉 ==================== */
export function CrmCustomerPoolLogsSheet({
  open,
  onOpenChange,
  customerId,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  customerId?: number;
}) {
  const logsQuery = useQuery({
    queryKey: ['crm', 'pool-logs', customerId ?? 'ALL'],
    queryFn: () => listCrmCustomerPoolLogs({ customerId, pageNum: 1, pageSize: 50 }),
    enabled: open,
  });

  return (
    <Sheet open={open} onOpenChange={onOpenChange}>
      <SheetContent side="right" size="md" className="overflow-y-auto p-5">
        <SheetHeader className="pb-3">
          <SheetTitle>公海池流转日志</SheetTitle>
          <SheetDescription>记录客户退回公海、认领、主管指派及超期自动回收轨迹</SheetDescription>
        </SheetHeader>
        <div className="mt-3 space-y-2.5">
          {logsQuery.isLoading ? (
            <div className="py-10 text-center text-xs text-muted-foreground">正在加载流转记录…</div>
          ) : (logsQuery.data?.items ?? []).length === 0 ? (
            <div className="py-10 text-center text-xs text-muted-foreground">暂无公海流转记录</div>
          ) : (
            (logsQuery.data?.items ?? []).map((log, idx) => (
              <div key={log.logId ?? log.id ?? idx} className="rounded-[8px] border border-border bg-card p-3 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-1.5">
                    <Badge tone="info">{labelOf(log.actionType, CRM_POOL_ACTION_LABELS, '流转')}</Badge>
                    <span className="font-medium text-foreground">{log.customerName || `客户 #${log.customerId}`}</span>
                  </div>
                  <span className="text-[11px] text-muted-foreground tabular-nums">{log.createTime || '-'}</span>
                </div>
                <div className="mt-1 text-muted-foreground">
                  {log.fromOwnerName || '公海'} → {log.toOwnerName || '公海'}
                  {log.operatorName || log.createBy ? ` · 操作人：${log.operatorName || log.createBy}` : ''}
                </div>
                {log.reason ? <div className="mt-1 text-foreground">原因：{log.reason}</div> : null}
              </div>
            ))
          )}
        </div>
      </SheetContent>
    </Sheet>
  );
}

/* ==================== 4. 联系人新增/编辑 ==================== */
export function CrmContactFormDialog({
  open,
  onOpenChange,
  customerId,
  editing,
  canViewPlaintext = false,
  onSuccess,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  customerId: number;
  editing: Partial<CrmContactSavePayload> | null;
  canViewPlaintext?: boolean;
  onSuccess: () => void;
}) {
  const [form, setForm] = React.useState({
    contactName: '',
    department: '',
    position: '',
    mobile: '',
    phone: '',
    email: '',
    wechat: '',
    primaryFlag: 0,
    remark: '',
  });
  const [loadedVersion, setLoadedVersion] = React.useState<number | undefined>(undefined);
  const [loadingPlaintext, setLoadingPlaintext] = React.useState(false);

  const isEditMode = Boolean(editing?.contactId);

  React.useEffect(() => {
    if (!open) return;
    let active = true;
    setLoadedVersion(editing?.version);
    setForm({
      contactName: editing?.contactName || '',
      department: editing?.department || '',
      position: editing?.position || '',
      mobile: editing?.mobile || '',
      phone: editing?.phone || '',
      email: editing?.email || '',
      wechat: editing?.wechat || '',
      primaryFlag: editing?.primaryFlag ?? 0,
      remark: editing?.remark || '',
    });

    if (!editing?.contactId || !canViewPlaintext) {
      setLoadingPlaintext(false);
      return;
    }
    setLoadingPlaintext(true);
    revealCrmContactSensitive(editing.contactId, 'EDIT')
      .then((plain) => {
        if (!active) return;
        setForm((prev) => ({
          ...prev,
          mobile: plain.mobile ?? '',
          phone: plain.phone ?? '',
          email: plain.email ?? '',
        }));
        if (plain.version !== undefined) {
          setLoadedVersion(plain.version);
        }
      })
      .catch((err) => {
        if (!active) return;
        toast({ message: getErrorMessage(err, '加载联系人明文失败，敏感字段保存时将保留原值'), state: 'warning' });
      })
      .finally(() => {
        if (active) setLoadingPlaintext(false);
      });

    return () => {
      active = false;
    };
  }, [open, editing, canViewPlaintext]);

  const mutation = useMutation({
    mutationFn: () =>
      saveCrmContact({
        contactId: editing?.contactId,
        version: loadedVersion ?? editing?.version,
        customerId,
        ...form,
      }),
    onSuccess: () => {
      toast({ message: editing?.contactId ? '联系人已更新' : '联系人已新增', state: 'success' });
      onOpenChange(false);
      onSuccess();
    },
    onError: (err) => toast({ message: getErrorMessage(err, '保存联系人失败'), state: 'error' }),
  });

  const sensitiveDisabled = isEditMode && (loadingPlaintext || !canViewPlaintext);

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[480px]">
        <DialogHeader>
          <DialogTitle>{isEditMode ? '编辑联系人' : '新增客户联系人'}</DialogTitle>
          {isEditMode ? (
            <DialogDescription>
              {loadingPlaintext
                ? '正在加载联系方式明文（已记入审计日志）…'
                : canViewPlaintext
                  ? '已自动加载手机与邮箱明文，防止保存时被脱敏星号覆盖'
                  : '当前角色无明文权限，手机与邮箱保持只读并保留库中原值'}
            </DialogDescription>
          ) : null}
        </DialogHeader>
        <div className="grid grid-cols-2 gap-3 p-5 text-xs">
          <div className="space-y-1">
            <label className="font-medium text-foreground">姓名 *</label>
            <Input value={form.contactName} onChange={(e) => setForm((p) => ({ ...p, contactName: e.target.value }))} />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">主联系人</label>
            <Select
              value={String(form.primaryFlag)}
              onValueChange={(v) => setForm((p) => ({ ...p, primaryFlag: v === '1' ? 1 : 0 }))}
            >
              <SelectTrigger><SelectValue /></SelectTrigger>
              <SelectContent>
                <SelectItem value="0">普通联系人</SelectItem>
                <SelectItem value="1">设为客户主联系人</SelectItem>
              </SelectContent>
            </Select>
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">部门</label>
            <Input value={form.department} onChange={(e) => setForm((p) => ({ ...p, department: e.target.value }))} />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">职位</label>
            <Input value={form.position} onChange={(e) => setForm((p) => ({ ...p, position: e.target.value }))} />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">手机号</label>
            <Input
              value={form.mobile}
              disabled={sensitiveDisabled}
              onChange={(e) => setForm((p) => ({ ...p, mobile: e.target.value }))}
            />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">邮箱</label>
            <Input
              value={form.email}
              disabled={sensitiveDisabled}
              onChange={(e) => setForm((p) => ({ ...p, email: e.target.value }))}
            />
          </div>
          <div className="col-span-2 space-y-1">
            <label className="font-medium text-foreground">备注</label>
            <Textarea
              className="min-h-14"
              value={form.remark}
              onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))}
            />
          </div>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>取消</Button>
          <Button
            disabled={!form.contactName.trim() || loadingPlaintext || mutation.isPending}
            onClick={() => mutation.mutate()}
          >
            {loadingPlaintext ? '加载明文中…' : '保存联系人'}
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/* ==================== 5. 授信额度申请/调整 ==================== */
export function CrmCreditSubmitDialog({
  open,
  onOpenChange,
  customerId,
  credit,
  onSuccess,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  customerId: number;
  credit: CrmCustomerDrawerData['credit'];
  onSuccess: () => void;
}) {
  const [form, setForm] = React.useState({
    creditLimit: '',
    overdueThreshold: '',
    effectiveStart: '',
    effectiveEnd: '',
    remark: '',
  });

  React.useEffect(() => {
    if (open) {
      setForm({
        creditLimit: credit?.creditLimit ? String(credit.creditLimit) : '',
        overdueThreshold: credit?.overdueThreshold ? String(credit.overdueThreshold) : '',
        effectiveStart: credit?.effectiveStart || '',
        effectiveEnd: credit?.effectiveEnd || '',
        remark: credit?.remark || '',
      });
    }
  }, [open, credit]);

  const mutation = useMutation({
    mutationFn: () =>
      submitCrmCustomerCredit(customerId, {
        customerId,
        creditLimit: Number(form.creditLimit),
        overdueThreshold: form.overdueThreshold ? Number(form.overdueThreshold) : undefined,
        effectiveStart: form.effectiveStart || undefined,
        effectiveEnd: form.effectiveEnd || undefined,
        remark: form.remark || undefined,
      }),
    onSuccess: () => {
      toast({ message: '客户授信额度申请已提交审批', state: 'success' });
      onOpenChange(false);
      onSuccess();
    },
    onError: (err) => toast({ message: getErrorMessage(err, '提交授信申请失败'), state: 'error' }),
  });

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[460px]">
        <DialogHeader>
          <DialogTitle>申请 / 调整客户授信额度</DialogTitle>
          <DialogDescription>提交后将进入信用审批流，审批通过后自动生效</DialogDescription>
        </DialogHeader>
        <div className="grid grid-cols-2 gap-3 p-5 text-xs">
          <div className="space-y-1">
            <label className="font-medium text-foreground">授信总额度（元）*</label>
            <Input
              type="number"
              value={form.creditLimit}
              onChange={(e) => setForm((p) => ({ ...p, creditLimit: e.target.value }))}
              placeholder="例如：500000"
            />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">逾期预警阈值（元）</label>
            <Input
              type="number"
              value={form.overdueThreshold}
              onChange={(e) => setForm((p) => ({ ...p, overdueThreshold: e.target.value }))}
              placeholder="例如：100000"
            />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">生效开始日</label>
            <Input type="date" value={form.effectiveStart} onChange={(e) => setForm((p) => ({ ...p, effectiveStart: e.target.value }))} />
          </div>
          <div className="space-y-1">
            <label className="font-medium text-foreground">生效截止日</label>
            <Input type="date" value={form.effectiveEnd} onChange={(e) => setForm((p) => ({ ...p, effectiveEnd: e.target.value }))} />
          </div>
          <div className="col-span-2 space-y-1">
            <label className="font-medium text-foreground">申请说明</label>
            <Textarea
              rows={2}
              value={form.remark}
              onChange={(e) => setForm((p) => ({ ...p, remark: e.target.value }))}
              placeholder="说明年度合作规模及授信依据…"
            />
          </div>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>取消</Button>
          <Button disabled={!form.creditLimit || Number(form.creditLimit) <= 0 || mutation.isPending} onClick={() => mutation.mutate()}>
            提交授信审批
          </Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/* ==================== 6. 销售区域树维护 ==================== */
function flattenTerritories(nodes: CrmTerritoryVO[], depth = 0): Array<CrmTerritoryVO & { depth: number }> {
  const out: Array<CrmTerritoryVO & { depth: number }> = [];
  for (const n of nodes) {
    out.push({ ...n, depth });
    if (Array.isArray(n.children) && n.children.length > 0) {
      out.push(...flattenTerritories(n.children, depth + 1));
    }
  }
  return out;
}

export function CrmTerritoryDialog({
  open,
  onOpenChange,
}: {
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const queryClient = useQueryClient();
  const [name, setName] = React.useState('');
  const [code, setCode] = React.useState('');
  const [parentId, setParentId] = React.useState<string>('0');
  const [ownerId, setOwnerId] = React.useState<number | undefined>(undefined);

  const treeQuery = useQuery({
    queryKey: ['crm', 'territories', 'tree'],
    queryFn: listCrmTerritoryTree,
    enabled: open,
  });

  const flatList = React.useMemo(() => flattenTerritories(treeQuery.data ?? []), [treeQuery.data]);

  const saveMutation = useMutation({
    mutationFn: () =>
      saveCrmTerritory({
        territoryName: name.trim(),
        territoryCode: code.trim() || undefined,
        parentId: parentId === '0' ? 0 : Number(parentId),
        ownerId,
        status: 'ACTIVE',
      }),
    onSuccess: () => {
      toast({ message: '销售区域已保存', state: 'success' });
      setName('');
      setCode('');
      setOwnerId(undefined);
      void queryClient.invalidateQueries({ queryKey: ['crm', 'territories'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '保存销售区域失败'), state: 'error' }),
  });

  const deleteMutation = useMutation({
    mutationFn: (id: number) => deleteCrmTerritory(id),
    onSuccess: () => {
      toast({ message: '销售区域已删除', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'territories'] });
      void queryClient.invalidateQueries({ queryKey: ['stage0', 'crm-customers'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '删除销售区域失败'), state: 'error' }),
  });

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[580px]">
        <DialogHeader>
          <DialogTitle>销售区域树管理</DialogTitle>
          <DialogDescription>维护区域层级、区域编码与区域负责人</DialogDescription>
        </DialogHeader>
        <div className="space-y-4 p-5 text-xs">
          <div className="grid grid-cols-2 gap-2.5 rounded-[8px] border border-border bg-muted/20 p-3">
            <Input placeholder="区域名称 *" value={name} onChange={(e) => setName(e.target.value)} />
            <Input placeholder="区域编码（如 EAST-CN）" value={code} onChange={(e) => setCode(e.target.value)} />
            <Select value={parentId} onValueChange={(v) => setParentId(v || '0')}>
              <SelectTrigger><SelectValue placeholder="上级区域" /></SelectTrigger>
              <SelectContent>
                <SelectItem value="0">顶级区域</SelectItem>
                {flatList.map((t) => (
                  <SelectItem key={t.territoryId} value={String(t.territoryId)}>
                    {'— '.repeat(t.depth)}{t.territoryName}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <UnifiedOrgPicker
              mode="user"
              placeholder="区域负责人（可选）"
              value={ownerId}
              onChange={(v) => setOwnerId(typeof v === 'number' ? v : undefined)}
            />
            <div className="col-span-2 flex justify-end">
              <Button size="sm" disabled={!name.trim() || saveMutation.isPending} onClick={() => saveMutation.mutate()}>
                <IconPlus className="mr-1 size-3.5" />
                新增区域节点
              </Button>
            </div>
          </div>

          <div className="max-h-64 divide-y divide-border overflow-y-auto rounded-[8px] border border-border">
            {flatList.length === 0 ? (
              <div className="py-8 text-center text-muted-foreground">暂无销售区域节点</div>
            ) : (
              flatList.map((t) => (
                <div key={t.territoryId} className="flex items-center justify-between px-3 py-2">
                  <div className="flex items-center gap-2">
                    <span className="font-medium text-foreground">
                      {'└─ '.repeat(t.depth)}{t.territoryName}
                    </span>
                    {t.territoryCode ? <Badge tone="neutral">{t.territoryCode}</Badge> : null}
                    {t.ownerName ? <span className="text-muted-foreground">负责人：{t.ownerName}</span> : null}
                  </div>
                  <Button
                    size="icon-xs"
                    variant="ghost"
                    disabled={deleteMutation.isPending}
                    onClick={() => deleteMutation.mutate(t.territoryId)}
                  >
                    <IconTrash className="size-3.5 text-destructive" />
                  </Button>
                </div>
              ))
            )}
          </div>
        </div>
        <DialogFooter>
          <Button variant="outline" onClick={() => onOpenChange(false)}>关闭</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

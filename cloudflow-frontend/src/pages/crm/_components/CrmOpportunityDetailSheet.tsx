import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconPlus, IconTrash } from '@tabler/icons-react';
import {
  getCrmDealTeamView,
  getCrmOpportunityItemsView,
  saveCrmDealTeam,
  saveCrmOpportunityItems,
  type CrmOpportunityItemSaveRow,
} from '@/services/crm/opportunities';
import { BusinessEntityPicker } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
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
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { toast } from '@/components/ui/toast';
import { getErrorMessage } from '@/utils/errorMessage';

interface DraftTeamRow {
  salesUserId?: number;
  userName?: string;
  roleType: string;
  allocatedPercentage: number;
}

export function CrmOpportunityDetailSheet({
  opportunity,
  onClose,
}: {
  opportunity: { opportunityId: number; opportunityName: string; version?: number } | null;
  onClose: () => void;
}) {
  const queryClient = useQueryClient();
  const [tab, setTab] = React.useState('items');
  const [items, setItems] = React.useState<CrmOpportunityItemSaveRow[]>([]);
  const [team, setTeam] = React.useState<DraftTeamRow[]>([]);
  const [teamRemark, setTeamRemark] = React.useState('');

  const oppId = opportunity?.opportunityId ?? 0;

  const itemsQuery = useQuery({
    queryKey: ['crm', 'opportunity-items', oppId],
    queryFn: () => getCrmOpportunityItemsView(oppId),
    enabled: oppId > 0,
  });

  const teamQuery = useQuery({
    queryKey: ['crm', 'deal-team', 'OPPORTUNITY', oppId],
    queryFn: () => getCrmDealTeamView('OPPORTUNITY', oppId),
    enabled: oppId > 0,
  });

  React.useEffect(() => {
    if (itemsQuery.data) {
      setItems(
        itemsQuery.data.items.map((it) => ({
          productId: it.productId,
          productNo: it.productCode,
          productName: it.productName,
          unit: it.unit || '套',
          quantity: Number(it.quantity ?? 1),
          unitPrice: Number(it.unitPrice ?? 0),
          discountRate: Number(it.discountRate ?? 100),
          taxRate: 0,
          remark: it.remark || '',
        })),
      );
    }
  }, [itemsQuery.data]);

  React.useEffect(() => {
    if (teamQuery.data) {
      setTeam(
        teamQuery.data.members.map((m) => ({
          salesUserId: m.userId,
          userName: m.userName,
          roleType: m.memberRole || 'COLLABORATOR',
          allocatedPercentage: Number(m.splitRatio ?? 0),
        })),
      );
    }
  }, [teamQuery.data]);

  const saveItemsMutation = useMutation({
    mutationFn: () =>
      saveCrmOpportunityItems(
        oppId,
        items.filter((r) => r.productName.trim()),
        itemsQuery.data?.version ?? opportunity?.version,
      ),
    onSuccess: () => {
      toast({ message: '商机产品明细已保存并重算商机金额', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunity-items', oppId] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunity-board'] });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'opportunities'] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '保存产品明细失败'), state: 'error' }),
  });

  const saveTeamMutation = useMutation({
    mutationFn: () =>
      saveCrmDealTeam('OPPORTUNITY', oppId, {
        teamVersion: teamQuery.data?.teamVersion,
        businessVersion: teamQuery.data?.businessVersion ?? opportunity?.version,
        members: team
          .filter((m) => m.salesUserId && m.salesUserId > 0)
          .map((m) => ({
            salesUserId: m.salesUserId!,
            roleType: m.roleType,
            allocatedPercentage: Number(m.allocatedPercentage || 0),
          })),
        remark: teamRemark.trim() || undefined,
      }),
    onSuccess: () => {
      toast({ message: '协作分摊团队已保存', state: 'success' });
      void queryClient.invalidateQueries({ queryKey: ['crm', 'deal-team', 'OPPORTUNITY', oppId] });
    },
    onError: (err) => toast({ message: getErrorMessage(err, '保存协作团队失败'), state: 'error' }),
  });

  const itemsTotal = React.useMemo(
    () =>
      items.reduce((sum, it) => {
        const rate = it.discountRate != null && it.discountRate > 0 ? it.discountRate / 100 : 1;
        return sum + Number(it.quantity || 0) * Number(it.unitPrice || 0) * rate;
      }, 0),
    [items],
  );

  const teamPercentSum = React.useMemo(
    () => team.reduce((sum, m) => sum + Number(m.allocatedPercentage || 0), 0),
    [team],
  );

  return (
    <Sheet open={Boolean(opportunity)} onOpenChange={(open) => !open && onClose()}>
      <SheetContent side="right" size="lg" className="overflow-y-auto p-5">
        <SheetHeader className="pb-3">
          <SheetTitle>{opportunity?.opportunityName}</SheetTitle>
          <SheetDescription>维护商机产品明细行与销售协作分摊比例，保存后自动联动报价单与业绩提成</SheetDescription>
        </SheetHeader>

        <Tabs value={tab} onValueChange={setTab} className="mt-3">
          <TabsList variant="tray">
            <TabsTrigger value="items">产品明细行 ({items.length})</TabsTrigger>
            <TabsTrigger value="team">协作分摊团队 ({team.length})</TabsTrigger>
          </TabsList>

          <TabsContent value="items" className="mt-3 space-y-3">
            <div className="flex items-center justify-between">
              <div className="text-xs text-muted-foreground">
                当前折后合计：
                <strong className="ml-1 text-sm text-foreground tabular-nums">
                  ¥{itemsTotal.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}
                </strong>
              </div>
              <Button
                size="sm"
                variant="outline"
                onClick={() =>
                  setItems((prev) => [
                    ...prev,
                    { productName: '', unit: '套', quantity: 1, unitPrice: 0, discountRate: 100, taxRate: 0 },
                  ])
                }
              >
                <IconPlus className="mr-1 size-3.5" />
                添加产品行
              </Button>
            </div>

            {items.length === 0 ? (
              <div className="rounded-[8px] border border-dashed border-border py-10 text-center text-xs text-muted-foreground">
                暂无产品明细，点击右上角「添加产品行」选择 CRM 产品库产品
              </div>
            ) : (
              <div className="space-y-2.5">
                {items.map((row, idx) => (
                  <div key={idx} className="grid grid-cols-12 gap-2 rounded-[8px] border border-border bg-card p-3 text-xs">
                    <div className="col-span-5 space-y-1">
                      <label className="text-[11px] text-muted-foreground">选择产品</label>
                      <BusinessEntityPicker
                        entityType="product"
                        value={row.productId}
                        selectedLabel={row.productName}
                        onChange={(id, opt) => {
                          const raw = opt?.raw ?? {};
                          setItems((prev) => {
                            const next = [...prev];
                            next[idx] = {
                              ...next[idx],
                              productId: id,
                              productName: opt?.label || next[idx].productName,
                              productNo: raw.productCode ? String(raw.productCode) : next[idx].productNo,
                              unit: raw.unit ? String(raw.unit) : next[idx].unit,
                              unitPrice:
                                raw.standardPrice != null ? Number(raw.standardPrice) : next[idx].unitPrice,
                            };
                            return next;
                          });
                        }}
                      />
                    </div>
                    <div className="col-span-2 space-y-1">
                      <label className="text-[11px] text-muted-foreground">数量</label>
                      <Input
                        type="number"
                        value={row.quantity}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, quantity: v } : it)));
                        }}
                      />
                    </div>
                    <div className="col-span-2 space-y-1">
                      <label className="text-[11px] text-muted-foreground">单价（元）</label>
                      <Input
                        type="number"
                        value={row.unitPrice}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, unitPrice: v } : it)));
                        }}
                      />
                    </div>
                    <div className="col-span-2 space-y-1">
                      <label className="text-[11px] text-muted-foreground">折扣 (%)</label>
                      <Input
                        type="number"
                        value={row.discountRate ?? 100}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setItems((prev) => prev.map((it, i) => (i === idx ? { ...it, discountRate: v } : it)));
                        }}
                      />
                    </div>
                    <div className="col-span-1 flex items-end justify-end">
                      <Button
                        size="icon-xs"
                        variant="ghost"
                        onClick={() => setItems((prev) => prev.filter((_, i) => i !== idx))}
                      >
                        <IconTrash className="size-3.5 text-destructive" />
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            )}

            <div className="flex justify-end pt-2">
              <Button disabled={saveItemsMutation.isPending} onClick={() => saveItemsMutation.mutate()}>
                保存产品明细
              </Button>
            </div>
          </TabsContent>

          <TabsContent value="team" className="mt-3 space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2 text-xs">
                <span className="text-muted-foreground">分摊比例合计：</span>
                <Badge tone={Math.abs(teamPercentSum - 100) < 0.01 ? 'success' : 'warning'}>
                  {teamPercentSum.toFixed(1)}%
                </Badge>
                {Math.abs(teamPercentSum - 100) >= 0.01 ? (
                  <span className="text-[11px] text-amber-600">（建议合计等于 100%）</span>
                ) : null}
              </div>
              <Button
                size="sm"
                variant="outline"
                onClick={() =>
                  setTeam((prev) => [
                    ...prev,
                    { roleType: prev.length === 0 ? 'OWNER' : 'COLLABORATOR', allocatedPercentage: prev.length === 0 ? 100 : 0 },
                  ])
                }
              >
                <IconPlus className="mr-1 size-3.5" />
                添加成员
              </Button>
            </div>

            {team.length === 0 ? (
              <div className="rounded-[8px] border border-dashed border-border py-10 text-center text-xs text-muted-foreground">
                暂无协作分摊成员，点击「添加成员」配置销售与售前业绩分摊比例
              </div>
            ) : (
              <div className="space-y-2">
                {team.map((m, idx) => (
                  <div key={idx} className="grid grid-cols-12 gap-2 rounded-[8px] border border-border bg-card p-3 text-xs">
                    <div className="col-span-5 space-y-1">
                      <label className="text-[11px] text-muted-foreground">成员</label>
                      <UnifiedOrgPicker
                        mode="user"
                        value={m.salesUserId}
                        selectedLabel={m.userName}
                        onChange={(val, picked) => {
                          setTeam((prev) =>
                            prev.map((row, i) =>
                              i === idx
                                ? {
                                    ...row,
                                    salesUserId: typeof val === 'number' ? val : undefined,
                                    userName: picked[0]?.name,
                                  }
                                : row,
                            ),
                          );
                        }}
                      />
                    </div>
                    <div className="col-span-4 space-y-1">
                      <label className="text-[11px] text-muted-foreground">协作角色</label>
                      <Select
                        value={m.roleType}
                        onValueChange={(v) => {
                          if (v) setTeam((prev) => prev.map((row, i) => (i === idx ? { ...row, roleType: v } : row)));
                        }}
                      >
                        <SelectTrigger><SelectValue /></SelectTrigger>
                        <SelectContent>
                          <SelectItem value="OWNER">主负责人 (OWNER)</SelectItem>
                          <SelectItem value="COLLABORATOR">协同销售 (COLLABORATOR)</SelectItem>
                          <SelectItem value="PRESALES">售前支持 (PRESALES)</SelectItem>
                          <SelectItem value="SUPPORT">交付/大客支持 (SUPPORT)</SelectItem>
                        </SelectContent>
                      </Select>
                    </div>
                    <div className="col-span-2 space-y-1">
                      <label className="text-[11px] text-muted-foreground">占比 (%)</label>
                      <Input
                        type="number"
                        value={m.allocatedPercentage}
                        onChange={(e) => {
                          const v = Number(e.target.value);
                          setTeam((prev) => prev.map((row, i) => (i === idx ? { ...row, allocatedPercentage: v } : row)));
                        }}
                      />
                    </div>
                    <div className="col-span-1 flex items-end justify-end">
                      <Button size="icon-xs" variant="ghost" onClick={() => setTeam((prev) => prev.filter((_, i) => i !== idx))}>
                        <IconTrash className="size-3.5 text-destructive" />
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            )}

            <Input
              placeholder="分摊调整说明（可选）"
              value={teamRemark}
              onChange={(e) => setTeamRemark(e.target.value)}
            />

            <div className="flex justify-end pt-2">
              <Button disabled={team.length === 0 || saveTeamMutation.isPending} onClick={() => saveTeamMutation.mutate()}>
                保存协作团队
              </Button>
            </div>
          </TabsContent>
        </Tabs>
      </SheetContent>
    </Sheet>
  );
}

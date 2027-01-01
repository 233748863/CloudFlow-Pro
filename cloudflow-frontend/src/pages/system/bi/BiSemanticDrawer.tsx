import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconArrowDown,
  IconArrowUp,
  IconCalculator,
  IconCheck,
  IconDatabase,
  IconEdit,
  IconHierarchy2,
  IconPlus,
  IconShieldCheck,
  IconTrash,
} from '@tabler/icons-react';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Alert, AlertDescription, AlertTitle } from '@/components/ui/alert';
import { ConfirmAlertDialog } from '@/components/ui/confirm-alert';
import { toast } from '@/components/ui/toast';
import type { BiDatasetVO } from '@/services/system/bi';
import {
  deleteBiDrillHierarchy,
  deleteBiSemanticMetric,
  getBiSemanticOverview,
  saveBiDrillHierarchy,
  saveBiSemanticFields,
  saveBiSemanticMetric,
  validateBiSemanticMetric,
  type BiFormatPattern,
  type BiSemanticType,
  type ReportDrillHierarchyVO,
  type ReportMetricVO,
  type ReportMetricValidateVO,
  type ReportSemanticFieldSaveItem,
} from '@/services/system/biSemantic';
import { getErrorMessage } from '@/utils/errorMessage';

const SEMANTIC_TYPE_OPTIONS: Array<{ value: BiSemanticType; label: string }> = [
  { value: 'DIMENSION', label: '常规维度' },
  { value: 'TIME', label: '日期时间' },
  { value: 'MEASURE_RAW', label: '原始度量' },
  { value: 'ORG_DEPT', label: '组织部门' },
  { value: 'ORG_USER', label: '员工用户' },
  { value: 'DICT', label: '系统字典' },
];

const FORMAT_OPTIONS: Array<{ value: BiFormatPattern; label: string }> = [
  { value: 'NONE', label: '无格式' },
  { value: 'CURRENCY_CNY', label: '人民币 (¥#,##0.00)' },
  { value: 'PERCENT_2', label: '百分比 (0.00%)' },
  { value: 'INTEGER', label: '整数 (#,##0)' },
  { value: 'NUMBER_2', label: '两位小数 (#,##0.00)' },
  { value: 'HOURS', label: '时长/小时' },
];

const FORMAT_LABELS: Record<string, string> = Object.fromEntries(
  FORMAT_OPTIONS.map((item) => [item.value, item.label]),
);

export interface BiSemanticDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  datasets: BiDatasetVO[];
  initialDatasetCode?: string;
}

interface MetricFormState {
  metricId?: number;
  version?: number;
  metricCode: string;
  metricName: string;
  formula: string;
  formatPattern: BiFormatPattern;
  supportYoyMom: boolean;
  businessDefinition: string;
}

const DEFAULT_METRIC_FORM: MetricFormState = {
  metricCode: '',
  metricName: '',
  formula: '',
  formatPattern: 'PERCENT_2',
  supportYoyMom: true,
  businessDefinition: '',
};

interface HierarchyFormState {
  hierarchyId?: number;
  version?: number;
  hierarchyName: string;
  levelColumns: string[];
}

const DEFAULT_HIERARCHY_FORM: HierarchyFormState = {
  hierarchyName: '',
  levelColumns: [],
};

export function BiSemanticDrawer({
  open,
  onOpenChange,
  datasets,
  initialDatasetCode,
}: BiSemanticDrawerProps) {
  const queryClient = useQueryClient();
  const [selectedCode, setSelectedCode] = React.useState(initialDatasetCode || '');
  const [activeTab, setActiveTab] = React.useState('fields');

  const [editableFields, setEditableFields] = React.useState<ReportSemanticFieldSaveItem[]>([]);
  const [metricForm, setMetricForm] = React.useState<MetricFormState>(DEFAULT_METRIC_FORM);
  const [validateResult, setValidateResult] = React.useState<ReportMetricValidateVO | null>(null);
  const [hierarchyForm, setHierarchyForm] = React.useState<HierarchyFormState>(DEFAULT_HIERARCHY_FORM);
  const [deleteMetricTarget, setDeleteMetricTarget] = React.useState<ReportMetricVO | null>(null);
  const [deleteHierarchyTarget, setDeleteHierarchyTarget] = React.useState<ReportDrillHierarchyVO | null>(null);

  React.useEffect(() => {
    if (!open) return;
    if (initialDatasetCode) {
      setSelectedCode(initialDatasetCode);
    } else if (!selectedCode && datasets.length > 0) {
      setSelectedCode(datasets[0].code);
    }
  }, [open, initialDatasetCode, datasets, selectedCode]);

  const overviewQuery = useQuery({
    queryKey: ['bi', 'semantic', selectedCode],
    queryFn: () => getBiSemanticOverview(selectedCode),
    enabled: open && Boolean(selectedCode),
  });

  React.useEffect(() => {
    if (!overviewQuery.data) return;
    setEditableFields(
      overviewQuery.data.fields.map((f) => ({
        columnCode: f.columnCode,
        displayName: f.displayName,
        semanticType: f.semanticType,
        dictType: f.dictType || undefined,
        formatPattern: f.formatPattern,
        timeGrains: f.timeGrains,
        businessDefinition: f.businessDefinition || '',
        filterable: f.filterable,
        drillable: f.drillable,
        sortNo: f.sortNo,
      })),
    );
    setValidateResult(null);
  }, [overviewQuery.data]);

  const saveFieldsMutation = useMutation({
    mutationFn: () => saveBiSemanticFields(selectedCode, editableFields),
    onSuccess: async () => {
      toast.success('字段语义与业务口径已保存');
      await queryClient.invalidateQueries({ queryKey: ['bi', 'semantic', selectedCode] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存字段语义失败')),
  });

  const validateMetricMutation = useMutation({
    mutationFn: () => {
      if (!metricForm.formula.trim()) {
        throw new Error('请先输入计算指标公式');
      }
      return validateBiSemanticMetric(selectedCode, metricForm.formula.trim());
    },
    onSuccess: (res) => {
      setValidateResult(res);
      if (res.valid) {
        toast.success('安全 AST 校验通过');
      } else {
        toast.error(res.errorMessage || '公式未通过安全门禁校验');
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, '公式校验失败')),
  });

  const saveMetricMutation = useMutation({
    mutationFn: () => {
      if (!metricForm.metricCode.trim() || !metricForm.metricName.trim() || !metricForm.formula.trim()) {
        throw new Error('请填写指标编码、指标名称与受控公式');
      }
      return saveBiSemanticMetric(selectedCode, {
        metricId: metricForm.metricId,
        version: metricForm.version,
        metricCode: metricForm.metricCode.trim(),
        metricName: metricForm.metricName.trim(),
        formula: metricForm.formula.trim(),
        formatPattern: metricForm.formatPattern,
        supportYoyMom: metricForm.supportYoyMom,
        businessDefinition: metricForm.businessDefinition.trim() || undefined,
      });
    },
    onSuccess: async () => {
      toast.success(metricForm.metricId ? '计算指标已更新' : '计算指标已保存');
      setMetricForm(DEFAULT_METRIC_FORM);
      setValidateResult(null);
      await queryClient.invalidateQueries({ queryKey: ['bi', 'semantic', selectedCode] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存计算指标失败')),
  });

  const deleteMetricMutation = useMutation({
    mutationFn: (metricId: number) => deleteBiSemanticMetric(selectedCode, metricId),
    onSuccess: async () => {
      toast.success('计算指标已删除');
      setDeleteMetricTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['bi', 'semantic', selectedCode] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除计算指标失败')),
  });

  const saveHierarchyMutation = useMutation({
    mutationFn: () => {
      if (!hierarchyForm.hierarchyName.trim() || hierarchyForm.levelColumns.length < 2) {
        throw new Error('请填写路径名称并至少选择 2 个有序下钻维度');
      }
      return saveBiDrillHierarchy(selectedCode, {
        hierarchyId: hierarchyForm.hierarchyId,
        version: hierarchyForm.version,
        hierarchyName: hierarchyForm.hierarchyName.trim(),
        levelColumns: hierarchyForm.levelColumns,
      });
    },
    onSuccess: async () => {
      toast.success(hierarchyForm.hierarchyId ? '下钻层级已更新' : '下钻层级已保存');
      setHierarchyForm(DEFAULT_HIERARCHY_FORM);
      await queryClient.invalidateQueries({ queryKey: ['bi', 'semantic', selectedCode] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存下钻层级失败')),
  });

  const deleteHierarchyMutation = useMutation({
    mutationFn: (hierarchyId: number) => deleteBiDrillHierarchy(selectedCode, hierarchyId),
    onSuccess: async () => {
      toast.success('下钻层级已删除');
      setDeleteHierarchyTarget(null);
      await queryClient.invalidateQueries({ queryKey: ['bi', 'semantic', selectedCode] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除下钻层级失败')),
  });

  const dimensionFields = React.useMemo(
    () => (overviewQuery.data?.fields ?? []).filter((f) => f.dimension),
    [overviewQuery.data],
  );

  const insertFormulaToken = (snippet: string) => {
    setMetricForm((prev) => ({
      ...prev,
      formula: prev.formula ? `${prev.formula} ${snippet}` : snippet,
    }));
  };

  const toggleHierarchyLevel = (columnCode: string) => {
    setHierarchyForm((prev) => ({
      ...prev,
      levelColumns: prev.levelColumns.includes(columnCode)
        ? prev.levelColumns.filter((c) => c !== columnCode)
        : [...prev.levelColumns, columnCode],
    }));
  };

  const moveHierarchyLevel = (index: number, delta: -1 | 1) => {
    setHierarchyForm((prev) => {
      const target = index + delta;
      if (target < 0 || target >= prev.levelColumns.length) return prev;
      const next = [...prev.levelColumns];
      [next[index], next[target]] = [next[target], next[index]];
      return { ...prev, levelColumns: next };
    });
  };

  return (
    <>
      <DetailDrawer
        open={open}
        onOpenChange={onOpenChange}
        size="xl"
        title="BI 受控语义指标治理（V2-BI-01）"
        description="维护预置白名单数据集字段语义、零自由 SQL 安全计算指标与维度下钻层级路径"
      >
        <div className="space-y-4 text-xs">
          <div className="flex flex-wrap items-center justify-between gap-3 rounded border border-border bg-muted/20 p-3">
            <div className="flex items-center gap-2">
              <IconDatabase className="size-4 text-primary" />
              <span className="font-medium text-foreground">目标白名单数据集</span>
              <Select value={selectedCode} onValueChange={(v) => setSelectedCode(String(v ?? ''))}>
                <SelectTrigger className="w-64">
                  <SelectValue placeholder="选择预置数据集" />
                </SelectTrigger>
                <SelectContent>
                  {datasets.map((ds) => (
                    <SelectItem key={ds.code} value={ds.code}>
                      {ds.name} ({ds.code})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            {overviewQuery.data?.description ? (
              <span className="max-w-md truncate text-muted-foreground">
                {overviewQuery.data.description}
              </span>
            ) : null}
          </div>

          <Tabs value={activeTab} onValueChange={(v) => setActiveTab(String(v))}>
            <TabsList variant="tray">
              <TabsTrigger value="fields">
                <IconDatabase className="mr-1 size-3.5" />
                字段语义与口径 ({editableFields.length})
              </TabsTrigger>
              <TabsTrigger value="metrics">
                <IconCalculator className="mr-1 size-3.5" />
                安全计算指标 ({overviewQuery.data?.metrics.length ?? 0})
              </TabsTrigger>
              <TabsTrigger value="hierarchies">
                <IconHierarchy2 className="mr-1 size-3.5" />
                维度下钻层级 ({overviewQuery.data?.hierarchies.length ?? 0})
              </TabsTrigger>
            </TabsList>

            {/* Tab 1: 字段语义治理 */}
            <TabsContent value="fields" className="space-y-3 pt-2">
              <div className="flex items-center justify-between">
                <span className="text-muted-foreground">
                  仅展示服务器白名单注册字段，可补充业务中文名、语义类型、格式与口径说明。
                </span>
                <Button
                  size="xs"
                  disabled={saveFieldsMutation.isPending || editableFields.length === 0}
                  onClick={() => saveFieldsMutation.mutate()}
                >
                  <IconCheck className="size-3.5" />
                  保存字段语义
                </Button>
              </div>

              <div className="space-y-2">
                {editableFields.map((field, idx) => (
                  <Card key={field.columnCode}>
                    <CardContent className="grid grid-cols-1 gap-2.5 pt-3 md:grid-cols-12">
                      <div className="space-y-1 md:col-span-3">
                        <div className="font-mono text-[11px] text-muted-foreground">{field.columnCode}</div>
                        <Input
                          value={field.displayName}
                          onChange={(e) =>
                            setEditableFields((prev) =>
                              prev.map((f, i) => (i === idx ? { ...f, displayName: e.target.value } : f)),
                            )
                          }
                          placeholder="业务中文名"
                        />
                      </div>
                      <div className="space-y-1 md:col-span-2">
                        <label className="text-[11px] text-muted-foreground">语义类型</label>
                        <Select
                          value={field.semanticType}
                          onValueChange={(v) =>
                            setEditableFields((prev) =>
                              prev.map((f, i) => (i === idx ? { ...f, semanticType: String(v ?? 'DIMENSION') } : f)),
                            )
                          }
                        >
                          <SelectTrigger>
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            {SEMANTIC_TYPE_OPTIONS.map((opt) => (
                              <SelectItem key={opt.value} value={opt.value}>
                                {opt.label}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      </div>
                      <div className="space-y-1 md:col-span-2">
                        <label className="text-[11px] text-muted-foreground">显示格式</label>
                        <Select
                          value={field.formatPattern}
                          onValueChange={(v) =>
                            setEditableFields((prev) =>
                              prev.map((f, i) => (i === idx ? { ...f, formatPattern: String(v ?? 'NONE') } : f)),
                            )
                          }
                        >
                          <SelectTrigger>
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            {FORMAT_OPTIONS.map((opt) => (
                              <SelectItem key={opt.value} value={opt.value}>
                                {opt.label}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      </div>
                      <div className="space-y-1 md:col-span-3">
                        <label className="text-[11px] text-muted-foreground">业务口径说明（图表 ? 提示）</label>
                        <Input
                          value={field.businessDefinition ?? ''}
                          onChange={(e) =>
                            setEditableFields((prev) =>
                              prev.map((f, i) => (i === idx ? { ...f, businessDefinition: e.target.value } : f)),
                            )
                          }
                          placeholder="如 含税已确认签约金额，剔除作废单"
                        />
                      </div>
                      <div className="flex items-center justify-end gap-3 md:col-span-2">
                        <label className="flex items-center gap-1 text-[11px] text-muted-foreground">
                          <Switch
                            checked={field.filterable}
                            onCheckedChange={(v) =>
                              setEditableFields((prev) =>
                                prev.map((f, i) => (i === idx ? { ...f, filterable: v } : f)),
                              )
                            }
                          />
                          筛选
                        </label>
                        <label className="flex items-center gap-1 text-[11px] text-muted-foreground">
                          <Switch
                            checked={field.drillable}
                            onCheckedChange={(v) =>
                              setEditableFields((prev) =>
                                prev.map((f, i) => (i === idx ? { ...f, drillable: v } : f)),
                              )
                            }
                          />
                          下钻
                        </label>
                      </div>
                    </CardContent>
                  </Card>
                ))}
              </div>
            </TabsContent>

            {/* Tab 2: 安全计算指标 */}
            <TabsContent value="metrics" className="space-y-3 pt-2">
              <Card>
                <CardHeader className="pb-2">
                  <div className="flex items-center justify-between">
                    <CardTitle className="flex items-center gap-1.5 text-xs">
                      <IconShieldCheck className="size-4 text-primary" />
                      {metricForm.metricId ? '编辑受控计算指标' : '新增受控计算指标（零自由 SQL 白名单 AST）'}
                    </CardTitle>
                    {metricForm.metricId ? (
                      <Button
                        size="xs"
                        variant="ghost"
                        onClick={() => {
                          setMetricForm(DEFAULT_METRIC_FORM);
                          setValidateResult(null);
                        }}
                      >
                        取消编辑
                      </Button>
                    ) : null}
                  </div>
                </CardHeader>
                <CardContent className="space-y-3">
                  <div className="grid grid-cols-1 gap-2.5 md:grid-cols-3">
                    <div className="space-y-1">
                      <label className="text-muted-foreground">指标编码 *</label>
                      <Input
                        disabled={Boolean(metricForm.metricId)}
                        value={metricForm.metricCode}
                        onChange={(e) => setMetricForm((p) => ({ ...p, metricCode: e.target.value }))}
                        placeholder="如 COLLECTION_RATE"
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-muted-foreground">指标中文名 *</label>
                      <Input
                        value={metricForm.metricName}
                        onChange={(e) => setMetricForm((p) => ({ ...p, metricName: e.target.value }))}
                        placeholder="如 回款率"
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-muted-foreground">显示格式</label>
                      <Select
                        value={metricForm.formatPattern}
                        onValueChange={(v) =>
                          setMetricForm((p) => ({ ...p, formatPattern: String(v ?? 'NUMBER_2') as BiFormatPattern }))
                        }
                      >
                        <SelectTrigger>
                          <SelectValue />
                        </SelectTrigger>
                        <SelectContent>
                          {FORMAT_OPTIONS.map((opt) => (
                            <SelectItem key={opt.value} value={opt.value}>
                              {opt.label}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>
                    </div>
                  </div>

                  <div className="space-y-1.5">
                    <div className="flex flex-wrap items-center gap-1">
                      <span className="text-[11px] text-muted-foreground">白名单函数：</span>
                      {(overviewQuery.data?.allowedFunctions ?? ['SAFE_DIV', 'SUM', 'AVG', 'COUNT', 'COUNT_DISTINCT']).map((fn) => (
                        <Button
                          key={fn}
                          type="button"
                          size="xs"
                          variant="outline"
                          className="h-6 font-mono text-[11px]"
                          onClick={() => insertFormulaToken(fn === 'SAFE_DIV' ? 'SAFE_DIV( , )' : `${fn}()`)}
                        >
                          {fn}
                        </Button>
                      ))}
                    </div>
                    <div className="flex flex-wrap items-center gap-1">
                      <span className="text-[11px] text-muted-foreground">当前数据集白名单字段：</span>
                      {(overviewQuery.data?.fields ?? []).map((f) => (
                        <Button
                          key={f.columnCode}
                          type="button"
                          size="xs"
                          variant="ghost"
                          className="h-6 font-mono text-[11px]"
                          onClick={() => insertFormulaToken(f.columnCode)}
                        >
                          {f.displayName}({f.columnCode})
                        </Button>
                      ))}
                    </div>
                    <Textarea
                      rows={2}
                      className="font-mono text-xs"
                      value={metricForm.formula}
                      onChange={(e) => setMetricForm((p) => ({ ...p, formula: e.target.value }))}
                      placeholder="示例：SAFE_DIV(SUM(RECEIVED_AMOUNT), SUM(PLANNED_AMOUNT))"
                    />
                  </div>

                  <div className="grid grid-cols-1 gap-2.5 md:grid-cols-3">
                    <div className="space-y-1 md:col-span-2">
                      <label className="text-muted-foreground">业务口径说明</label>
                      <Input
                        value={metricForm.businessDefinition}
                        onChange={(e) => setMetricForm((p) => ({ ...p, businessDefinition: e.target.value }))}
                        placeholder="如 已收金额 ÷ 应收金额，分母为 0 时安全输出 0.00%"
                      />
                    </div>
                    <div className="flex items-end justify-between gap-2">
                      <label className="flex items-center gap-1.5 pb-1.5">
                        <Switch
                          checked={metricForm.supportYoyMom}
                          onCheckedChange={(v) => setMetricForm((p) => ({ ...p, supportYoyMom: v }))}
                        />
                        <span>支持同环比</span>
                      </label>
                      <div className="flex items-center gap-1.5">
                        <Button
                          type="button"
                          size="xs"
                          variant="outline"
                          disabled={validateMetricMutation.isPending}
                          onClick={() => validateMetricMutation.mutate()}
                        >
                          AST 校验
                        </Button>
                        <Button
                          type="button"
                          size="xs"
                          disabled={saveMetricMutation.isPending}
                          onClick={() => saveMetricMutation.mutate()}
                        >
                          <IconPlus className="size-3.5" />
                          保存指标
                        </Button>
                      </div>
                    </div>
                  </div>

                  {validateResult ? (
                    <Alert variant={validateResult.valid ? 'success' : 'error'}>
                      <AlertTitle>{validateResult.valid ? 'AST 安全编译预览通过' : '安全门禁拦截'}</AlertTitle>
                      <AlertDescription className="font-mono text-[11px]">
                        {validateResult.valid
                          ? `编译表达式：${validateResult.compiledExpression}`
                          : validateResult.errorMessage}
                      </AlertDescription>
                    </Alert>
                  ) : null}
                </CardContent>
              </Card>

              <div className="space-y-2">
                {(overviewQuery.data?.metrics ?? []).length === 0 ? (
                  <div className="rounded border border-dashed border-border p-6 text-center text-muted-foreground">
                    当前数据集尚未配置衍生计算指标，可使用上方安全公式构造器新增。
                  </div>
                ) : (
                  (overviewQuery.data?.metrics ?? []).map((m) => (
                    <Card key={m.metricId}>
                      <CardContent className="flex flex-wrap items-start justify-between gap-3 pt-3">
                        <div className="min-w-0 flex-1 space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-medium text-foreground">{m.metricName}</span>
                            <Badge tone="neutral" className="font-mono text-[10px]">
                              {m.metricCode}
                            </Badge>
                            <Badge tone="info">{FORMAT_LABELS[m.formatPattern] || m.formatPattern}</Badge>
                            {m.supportYoyMom ? <Badge tone="purple">支持同环比</Badge> : null}
                          </div>
                          <div className="font-mono text-[11px] text-primary">{m.exprDisplay}</div>
                          {m.businessDefinition ? (
                            <div className="text-[11px] text-muted-foreground">{m.businessDefinition}</div>
                          ) : null}
                        </div>
                        <div className="flex items-center gap-1">
                          <Button
                            size="icon-xs"
                            variant="ghost"
                            onClick={() => {
                              setMetricForm({
                                metricId: m.metricId,
                                version: m.version,
                                metricCode: m.metricCode,
                                metricName: m.metricName,
                                formula: m.exprDisplay,
                                formatPattern: (m.formatPattern as BiFormatPattern) || 'NUMBER_2',
                                supportYoyMom: m.supportYoyMom,
                                businessDefinition: m.businessDefinition || '',
                              });
                              setValidateResult(null);
                            }}
                          >
                            <IconEdit className="size-3.5" />
                          </Button>
                          <Button
                            size="icon-xs"
                            variant="ghost"
                            onClick={() => setDeleteMetricTarget(m)}
                          >
                            <IconTrash className="size-3.5 text-destructive" />
                          </Button>
                        </div>
                      </CardContent>
                    </Card>
                  ))
                )}
              </div>
            </TabsContent>

            {/* Tab 3: 维度下钻层级 */}
            <TabsContent value="hierarchies" className="space-y-3 pt-2">
              <Card>
                <CardHeader className="pb-2">
                  <div className="flex items-center justify-between">
                    <CardTitle className="text-xs">
                      {hierarchyForm.hierarchyId ? '编辑维度下钻路径' : '新增有序维度下钻路径'}
                    </CardTitle>
                    {hierarchyForm.hierarchyId ? (
                      <Button size="xs" variant="ghost" onClick={() => setHierarchyForm(DEFAULT_HIERARCHY_FORM)}>
                        取消编辑
                      </Button>
                    ) : null}
                  </div>
                </CardHeader>
                <CardContent className="space-y-3">
                  <div className="flex items-end gap-2">
                    <div className="flex-1 space-y-1">
                      <label className="text-muted-foreground">下钻路径名称 *</label>
                      <Input
                        value={hierarchyForm.hierarchyName}
                        onChange={(e) => setHierarchyForm((p) => ({ ...p, hierarchyName: e.target.value }))}
                        placeholder="如 组织-负责人-阶段钻取链"
                      />
                    </div>
                    <Button
                      size="xs"
                      disabled={saveHierarchyMutation.isPending}
                      onClick={() => saveHierarchyMutation.mutate()}
                    >
                      <IconPlus className="size-3.5" />
                      保存下钻路径
                    </Button>
                  </div>

                  <div className="space-y-1.5">
                    <div className="text-[11px] text-muted-foreground">点击勾选当前数据集注册维度（至少 2 级）：</div>
                    <div className="flex flex-wrap gap-1.5">
                      {dimensionFields.map((dim) => {
                        const selected = hierarchyForm.levelColumns.includes(dim.columnCode);
                        return (
                          <Button
                            key={dim.columnCode}
                            type="button"
                            size="xs"
                            variant={selected ? 'default' : 'outline'}
                            onClick={() => toggleHierarchyLevel(dim.columnCode)}
                          >
                            {dim.displayName} ({dim.columnCode})
                          </Button>
                        );
                      })}
                    </div>
                  </div>

                  {hierarchyForm.levelColumns.length > 0 ? (
                    <div className="space-y-1">
                      <div className="text-[11px] font-medium text-foreground">当前钻取顺序：</div>
                      {hierarchyForm.levelColumns.map((col, idx) => (
                        <div
                          key={col}
                          className="flex items-center justify-between rounded border border-border px-2.5 py-1.5"
                        >
                          <span className="font-mono">
                            第 {idx + 1} 级 · {col}
                          </span>
                          <div className="flex items-center gap-1">
                            <Button
                              type="button"
                              size="icon-xs"
                              variant="ghost"
                              disabled={idx === 0}
                              onClick={() => moveHierarchyLevel(idx, -1)}
                            >
                              <IconArrowUp className="size-3.5" />
                            </Button>
                            <Button
                              type="button"
                              size="icon-xs"
                              variant="ghost"
                              disabled={idx === hierarchyForm.levelColumns.length - 1}
                              onClick={() => moveHierarchyLevel(idx, 1)}
                            >
                              <IconArrowDown className="size-3.5" />
                            </Button>
                            <Button
                              type="button"
                              size="icon-xs"
                              variant="ghost"
                              onClick={() => toggleHierarchyLevel(col)}
                            >
                              <IconTrash className="size-3.5 text-destructive" />
                            </Button>
                          </div>
                        </div>
                      ))}
                    </div>
                  ) : null}
                </CardContent>
              </Card>

              <div className="space-y-2">
                {(overviewQuery.data?.hierarchies ?? []).length === 0 ? (
                  <div className="rounded border border-dashed border-border p-6 text-center text-muted-foreground">
                    当前数据集尚未定义维度下钻路径。
                  </div>
                ) : (
                  (overviewQuery.data?.hierarchies ?? []).map((h) => (
                    <Card key={h.hierarchyId}>
                      <CardContent className="flex items-center justify-between gap-3 pt-3">
                        <div className="space-y-1">
                          <div className="font-medium text-foreground">{h.hierarchyName}</div>
                          <div className="flex flex-wrap items-center gap-1 font-mono text-[11px] text-muted-foreground">
                            {h.levelColumns.join(' → ')}
                          </div>
                        </div>
                        <div className="flex items-center gap-1">
                          <Button
                            size="icon-xs"
                            variant="ghost"
                            onClick={() =>
                              setHierarchyForm({
                                hierarchyId: h.hierarchyId,
                                version: h.version,
                                hierarchyName: h.hierarchyName,
                                levelColumns: h.levelColumns,
                              })
                            }
                          >
                            <IconEdit className="size-3.5" />
                          </Button>
                          <Button
                            size="icon-xs"
                            variant="ghost"
                            onClick={() => setDeleteHierarchyTarget(h)}
                          >
                            <IconTrash className="size-3.5 text-destructive" />
                          </Button>
                        </div>
                      </CardContent>
                    </Card>
                  ))
                )}
              </div>
            </TabsContent>
          </Tabs>
        </div>
      </DetailDrawer>

      <ConfirmAlertDialog
        open={Boolean(deleteMetricTarget)}
        onOpenChange={(open) => !open && setDeleteMetricTarget(null)}
        title="删除 BI 计算指标"
        description={`确定要删除计算指标「${deleteMetricTarget?.metricName ?? ''}」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={deleteMetricMutation.isPending}
        onConfirm={() => {
          if (deleteMetricTarget) {
            deleteMetricMutation.mutate(deleteMetricTarget.metricId);
          }
        }}
      />

      <ConfirmAlertDialog
        open={Boolean(deleteHierarchyTarget)}
        onOpenChange={(open) => !open && setDeleteHierarchyTarget(null)}
        title="删除维度下钻层级"
        description={`确定要删除下钻路径「${deleteHierarchyTarget?.hierarchyName ?? ''}」吗？`}
        destructive
        confirmLabel="确认删除"
        loading={deleteHierarchyMutation.isPending}
        onConfirm={() => {
          if (deleteHierarchyTarget) {
            deleteHierarchyMutation.mutate(deleteHierarchyTarget.hierarchyId);
          }
        }}
      />
    </>
  );
}

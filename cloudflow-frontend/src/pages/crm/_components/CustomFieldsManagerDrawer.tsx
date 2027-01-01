import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconEdit,
  IconPlus,
  IconSettings,
  IconTrash,
  IconX,
} from '@tabler/icons-react';
import {
  CRM_OBJECT_TYPE_OPTIONS,
  CUSTOM_FIELD_TYPE_OPTIONS,
  createCrmCustomField,
  deleteCrmCustomField,
  listCrmCustomFields,
  updateCrmCustomField,
  updateCrmCustomFieldStatus,
  type CrmCustomFieldDefSavePayload,
  type CrmCustomFieldDefVO,
  type CrmObjectType,
  type CustomFieldOption,
  type CustomFieldType,
} from '@/services/crm/metadataViews';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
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
import { Tabs, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { Empty, EmptyDescription, EmptyIcon, EmptyTitle } from '@/components/ui/empty';
import { toast } from '@/components/ui/toast';

const FIELD_KEY_REGEX = /^[a-z][a-z0-9_]{1,31}$/;
const MAX_ACTIVE_FIELDS = 50;

const COLOR_TONE_OPTIONS: Array<{ value: BadgeTone; label: string }> = [
  { value: 'info', label: '科技蓝' },
  { value: 'success', label: '成功绿' },
  { value: 'warning', label: '琥珀橙' },
  { value: 'danger', label: '预警红' },
  { value: 'purple', label: '尊贵紫' },
  { value: 'neutral', label: '中性灰' },
];

interface FieldFormState {
  fieldId?: number;
  fieldKey: string;
  fieldLabel: string;
  fieldType: CustomFieldType;
  groupName: string;
  placeholder: string;
  defaultValue: string;
  requiredFlag: boolean;
  filterableFlag: boolean;
  defaultVisibleFlag: boolean;
  sortNo: number;
  status: 'ACTIVE' | 'DISABLED';
  options: CustomFieldOption[];
}

function createInitialFormState(nextSortNo: number): FieldFormState {
  return {
    fieldKey: '',
    fieldLabel: '',
    fieldType: 'TEXT',
    groupName: '扩展信息',
    placeholder: '',
    defaultValue: '',
    requiredFlag: false,
    filterableFlag: true,
    defaultVisibleFlag: false,
    sortNo: nextSortNo,
    status: 'ACTIVE',
    options: [
      { value: 'OPTION_1', label: '选项一', color: 'info' },
      { value: 'OPTION_2', label: '选项二', color: 'success' },
    ],
  };
}

function fieldTypeLabel(type: CustomFieldType): string {
  return CUSTOM_FIELD_TYPE_OPTIONS.find((item) => item.value === type)?.label ?? type;
}

export interface CustomFieldsManagerDrawerProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  defaultObjectType?: CrmObjectType;
  canManage?: boolean;
  onChanged?: () => void;
}

export function CustomFieldsManagerDrawer({
  open,
  onOpenChange,
  defaultObjectType = 'CUSTOMER',
  canManage = true,
  onChanged,
}: CustomFieldsManagerDrawerProps) {
  const queryClient = useQueryClient();
  const [objectType, setObjectType] = React.useState<CrmObjectType>(defaultObjectType);
  const [formOpen, setFormOpen] = React.useState(false);
  const [deleteTarget, setDeleteTarget] = React.useState<CrmCustomFieldDefVO | null>(null);
  const [form, setForm] = React.useState<FieldFormState>(() => createInitialFormState(10));

  React.useEffect(() => {
    if (open) {
      setObjectType(defaultObjectType);
    }
  }, [open, defaultObjectType]);

  const fieldsQuery = useQuery({
    queryKey: ['crm-custom-fields-manage', objectType],
    queryFn: () => listCrmCustomFields(objectType, true),
    enabled: open,
  });

  const invalidateAll = React.useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['crm-custom-fields-manage'] });
    void queryClient.invalidateQueries({ queryKey: ['crm-metadata-workspace'] });
    void queryClient.invalidateQueries({ queryKey: ['crm-custom-field-matrix'] });
    void queryClient.invalidateQueries({ queryKey: ['crm-record-custom-values'] });
    onChanged?.();
  }, [onChanged, queryClient]);

  const saveMutation = useMutation({
    mutationFn: (payload: CrmCustomFieldDefSavePayload) =>
      payload.fieldId
        ? updateCrmCustomField(payload.fieldId, payload)
        : createCrmCustomField(payload),
    onSuccess: () => {
      toast({ message: form.fieldId ? '自定义字段已更新' : '自定义字段创建成功', state: 'success' });
      setFormOpen(false);
      invalidateAll();
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '保存自定义字段失败'), state: 'error' });
    },
  });

  const statusMutation = useMutation({
    mutationFn: ({ fieldId, status }: { fieldId: number; status: 'ACTIVE' | 'DISABLED' }) =>
      updateCrmCustomFieldStatus(fieldId, status),
    onSuccess: (_data, vars) => {
      toast({
        message: vars.status === 'ACTIVE' ? '字段已启用' : '字段已停用',
        state: 'success',
      });
      invalidateAll();
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '变更字段状态失败'), state: 'error' });
    },
  });

  const deleteMutation = useMutation({
    mutationFn: (fieldId: number) => deleteCrmCustomField(fieldId),
    onSuccess: () => {
      toast({ message: '自定义字段已删除', state: 'success' });
      setDeleteTarget(null);
      invalidateAll();
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '删除自定义字段失败'), state: 'error' });
    },
  });

  const fields = fieldsQuery.data ?? [];
  const activeCount = React.useMemo(
    () => fields.filter((item) => item.status === 'ACTIVE').length,
    [fields],
  );
  const isEditing = form.fieldId !== undefined;
  const isSelectType = form.fieldType === 'SELECT' || form.fieldType === 'MULTI_SELECT';

  const openCreateDialog = () => {
    const nextSort = fields.length > 0 ? Math.max(...fields.map((f) => f.sortNo || 0)) + 10 : 10;
    setForm(createInitialFormState(nextSort));
    setFormOpen(true);
  };

  const openEditDialog = (field: CrmCustomFieldDefVO) => {
    setForm({
      fieldId: field.fieldId,
      fieldKey: field.fieldKey,
      fieldLabel: field.fieldLabel,
      fieldType: field.fieldType,
      groupName: field.groupName || '扩展信息',
      placeholder: field.placeholder || '',
      defaultValue: field.defaultValue || '',
      requiredFlag: field.requiredFlag,
      filterableFlag: field.filterableFlag,
      defaultVisibleFlag: field.defaultVisibleFlag,
      sortNo: field.sortNo ?? 0,
      status: field.status,
      options:
        field.options && field.options.length > 0
          ? field.options.map((opt) => ({
              value: opt.value,
              label: opt.label,
              color: opt.color || 'info',
            }))
          : [{ value: 'OPTION_1', label: '选项一', color: 'info' }],
    });
    setFormOpen(true);
  };

  const handleSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const key = form.fieldKey.trim();
    const label = form.fieldLabel.trim();
    if (!label) {
      toast({ message: '请输入字段显示名称', state: 'warning' });
      return;
    }
    if (!FIELD_KEY_REGEX.test(key)) {
      toast({
        message: '字段编码须以小写字母开头，仅含小写字母/数字/下划线且长度 2~32 位',
        state: 'warning',
      });
      return;
    }

    let cleanedOptions: CustomFieldOption[] | undefined;
    if (isSelectType) {
      cleanedOptions = form.options
        .map((opt) => ({
          value: opt.value.trim(),
          label: opt.label.trim(),
          color: opt.color || 'info',
        }))
        .filter((opt) => opt.value.length > 0 && opt.label.length > 0);
      if (cleanedOptions.length === 0) {
        toast({ message: '单选/多选字段至少需要配置 1 个有效选项', state: 'warning' });
        return;
      }
      const uniqueValues = new Set(cleanedOptions.map((opt) => opt.value));
      if (uniqueValues.size !== cleanedOptions.length) {
        toast({ message: '枚举选项编码存在重复，请核对后保存', state: 'warning' });
        return;
      }
    }

    saveMutation.mutate({
      fieldId: form.fieldId,
      objectType,
      fieldKey: key,
      fieldLabel: label,
      fieldType: form.fieldType,
      groupName: form.groupName.trim() || '扩展信息',
      options: cleanedOptions,
      defaultValue: form.defaultValue.trim() || undefined,
      placeholder: form.placeholder.trim(),
      requiredFlag: form.requiredFlag,
      filterableFlag: form.filterableFlag,
      defaultVisibleFlag: form.defaultVisibleFlag,
      sortNo: Number.isFinite(form.sortNo) ? form.sortNo : 0,
      status: form.status,
    });
  };

  return (
    <>
      <Sheet open={open} onOpenChange={onOpenChange}>
        <SheetContent side="right" size="lg" className="p-0">
          <SheetHeader className="pb-3">
            <div className="flex flex-wrap items-center justify-between gap-2 pr-6">
              <div className="flex items-center gap-2">
                <IconSettings className="size-4 text-primary" stroke={1.8} />
                <SheetTitle>CRM 对象自定义扩展字段</SheetTitle>
                <Badge tone={activeCount >= 45 ? 'warning' : 'info'}>
                  已启用 {activeCount} / {MAX_ACTIVE_FIELDS}
                </Badge>
              </div>
              {canManage ? (
                <Button
                  size="xs"
                  disabled={activeCount >= MAX_ACTIVE_FIELDS}
                  onClick={openCreateDialog}
                >
                  <IconPlus className="size-3.5" stroke={2} />
                  <span>新增字段</span>
                </Button>
              ) : null}
            </div>
            <SheetDescription>
              按业务对象在线扩展强类型字段，自动写入索引投影列以支持高性能视图筛选、动态看板与列表展示
            </SheetDescription>

            <Tabs
              value={objectType}
              onValueChange={(val) => setObjectType(val as CrmObjectType)}
              className="mt-2"
            >
              <TabsList variant="tray">
                {CRM_OBJECT_TYPE_OPTIONS.map((obj) => (
                  <TabsTrigger key={obj.value} value={obj.value}>
                    {obj.label}
                  </TabsTrigger>
                ))}
              </TabsList>
            </Tabs>
          </SheetHeader>

          <div className="min-h-0 flex-1 overflow-y-auto p-5">
            {fieldsQuery.isLoading ? (
              <div className="space-y-2.5">
                {Array.from({ length: 4 }).map((_, idx) => (
                  <Skeleton key={idx} className="h-20 rounded-[12px]" />
                ))}
              </div>
            ) : fields.length === 0 ? (
              <div className="rounded-[14px] border border-dashed border-border bg-card py-12">
                <Empty>
                  <EmptyIcon>
                    <IconSettings className="size-5" stroke={1.75} />
                  </EmptyIcon>
                  <EmptyTitle>当前对象尚未配置自定义字段</EmptyTitle>
                  <EmptyDescription>
                    可新增“年采购预算（金额）”“部署模式（单选）”等行业扩展字段，立即可用于筛选、表格列与看板分列。
                  </EmptyDescription>
                </Empty>
                {canManage ? (
                  <div className="mt-4 flex justify-center">
                    <Button size="sm" onClick={openCreateDialog}>
                      <IconPlus className="size-3.5" stroke={2} />
                      <span>立即新建首个扩展字段</span>
                    </Button>
                  </div>
                ) : null}
              </div>
            ) : (
              <div className="space-y-2.5">
                {fields.map((field) => {
                  const isActive = field.status === 'ACTIVE';
                  return (
                    <div
                      key={field.fieldId}
                      className="rounded-[14px] bg-[#F0F0F0] p-1 dark:bg-[#161618]"
                    >
                      <div className="flex flex-wrap items-center justify-between gap-3 rounded-[10px] border border-[#E5E5E5] bg-card px-4 py-3 dark:border-[#2A2A2E]">
                        <div className="min-w-0 flex-1 space-y-1">
                          <div className="flex flex-wrap items-center gap-1.5">
                            <span className="text-[13.5px] font-semibold text-foreground">
                              {field.fieldLabel}
                            </span>
                            <Badge tone="neutral" className="font-mono text-[10.5px]">
                              {field.fieldKey}
                            </Badge>
                            <Badge tone="info">{fieldTypeLabel(field.fieldType)}</Badge>
                            {field.requiredFlag ? <Badge tone="danger">必填</Badge> : null}
                            {field.filterableFlag ? <Badge tone="success">可筛选</Badge> : null}
                            {field.defaultVisibleFlag ? <Badge tone="purple">列表默认显</Badge> : null}
                            {!isActive ? <Badge tone="neutral">已停用</Badge> : null}
                          </div>
                          <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-[11.5px] text-muted-foreground">
                            <span>分组：{field.groupName || '扩展信息'}</span>
                            <span>排序：{field.sortNo ?? 0}</span>
                            {field.options && field.options.length > 0 ? (
                              <span className="truncate">
                                选项：{field.options.map((o) => o.label).join(' / ')}
                              </span>
                            ) : null}
                          </div>
                        </div>

                        {canManage ? (
                          <div className="flex shrink-0 items-center gap-2">
                            <div className="flex items-center gap-1.5 text-[11.5px] text-muted-foreground">
                              <span>{isActive ? '启用' : '停用'}</span>
                              <Switch
                                checked={isActive}
                                disabled={statusMutation.isPending}
                                onCheckedChange={(checked) =>
                                  statusMutation.mutate({
                                    fieldId: field.fieldId,
                                    status: checked ? 'ACTIVE' : 'DISABLED',
                                  })
                                }
                              />
                            </div>
                            <Button
                              variant="outline"
                              size="xs"
                              onClick={() => openEditDialog(field)}
                            >
                              <IconEdit className="size-3.5" stroke={1.75} />
                              <span>编辑</span>
                            </Button>
                            <Button
                              variant="ghost"
                              size="xs"
                              className="text-destructive hover:text-destructive"
                              onClick={() => setDeleteTarget(field)}
                            >
                              <IconTrash className="size-3.5" stroke={1.75} />
                            </Button>
                          </div>
                        ) : null}
                      </div>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </SheetContent>
      </Sheet>

      {/* 新增 / 编辑自定义字段弹窗 */}
      <Dialog open={formOpen} onOpenChange={setFormOpen}>
        <DialogContent className="w-[580px]">
          <DialogHeader>
            <DialogTitle>{isEditing ? '编辑自定义字段' : '新增自定义字段'}</DialogTitle>
            <DialogDescription>
              所属对象：{CRM_OBJECT_TYPE_OPTIONS.find((o) => o.value === objectType)?.label ?? objectType}
              （编码创建后不可变更，以保障历史索引数据一致）
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={handleSubmit} className="flex min-h-0 flex-1 flex-col">
            <div className="grid max-h-[65vh] grid-cols-2 gap-3 overflow-y-auto p-5 text-xs">
              <div className="space-y-1">
                <label className="font-medium text-foreground">显示名称 *</label>
                <Input
                  value={form.fieldLabel}
                  onChange={(e) => setForm((prev) => ({ ...prev, fieldLabel: e.target.value }))}
                  placeholder="例如：年采购预算 / 部署模式"
                />
              </div>

              <div className="space-y-1">
                <label className="font-medium text-foreground">字段编码 *</label>
                <Input
                  value={form.fieldKey}
                  disabled={isEditing}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, fieldKey: e.target.value.toLowerCase() }))
                  }
                  placeholder="如：annual_budget"
                  className="font-mono"
                />
                <p className="text-[10.5px] text-muted-foreground">
                  仅限小写字母开头，含小写字母/数字/下划线（2~32 位）
                </p>
              </div>

              <div className="space-y-1">
                <label className="font-medium text-foreground">数据类型 *</label>
                <Select
                  value={form.fieldType}
                  disabled={isEditing}
                  onValueChange={(val) => {
                    if (val) setForm((prev) => ({ ...prev, fieldType: val as CustomFieldType }));
                  }}
                >
                  <SelectTrigger>
                    <SelectValue>{fieldTypeLabel(form.fieldType)}</SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {CUSTOM_FIELD_TYPE_OPTIONS.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>

              <div className="space-y-1">
                <label className="font-medium text-foreground">字段分组</label>
                <Input
                  value={form.groupName}
                  onChange={(e) => setForm((prev) => ({ ...prev, groupName: e.target.value }))}
                  placeholder="默认：扩展信息"
                />
              </div>

              <div className="space-y-1">
                <label className="font-medium text-foreground">输入占位提示</label>
                <Input
                  value={form.placeholder}
                  onChange={(e) => setForm((prev) => ({ ...prev, placeholder: e.target.value }))}
                  placeholder="可选提示文案"
                />
              </div>

              <div className="space-y-1">
                <label className="font-medium text-foreground">显示排序号</label>
                <Input
                  type="number"
                  value={String(form.sortNo)}
                  onChange={(e) =>
                    setForm((prev) => ({ ...prev, sortNo: Number(e.target.value || 0) }))
                  }
                />
              </div>

              {isSelectType ? (
                <div className="col-span-2 space-y-2 rounded-[10px] border border-border bg-slate-50/70 p-3 dark:bg-muted/30">
                  <div className="flex items-center justify-between">
                    <span className="font-medium text-foreground">枚举选项配置 *</span>
                    <Button
                      type="button"
                      variant="outline"
                      size="xs"
                      onClick={() =>
                        setForm((prev) => ({
                          ...prev,
                          options: [
                            ...prev.options,
                            {
                              value: `OPTION_${prev.options.length + 1}`,
                              label: `选项 ${prev.options.length + 1}`,
                              color: 'info',
                            },
                          ],
                        }))
                      }
                    >
                      <IconPlus className="size-3" stroke={2} />
                      <span>添加选项</span>
                    </Button>
                  </div>
                  <div className="space-y-1.5">
                    {form.options.map((opt, idx) => (
                      <div key={idx} className="grid grid-cols-[1fr_1fr_104px_28px] items-center gap-1.5">
                        <Input
                          value={opt.value}
                          onChange={(e) =>
                            setForm((prev) => {
                              const next = [...prev.options];
                              next[idx] = { ...next[idx], value: e.target.value };
                              return { ...prev, options: next };
                            })
                          }
                          placeholder="选项编码（如 PRIVATE）"
                          className="font-mono text-xs"
                        />
                        <Input
                          value={opt.label}
                          onChange={(e) =>
                            setForm((prev) => {
                              const next = [...prev.options];
                              next[idx] = { ...next[idx], label: e.target.value };
                              return { ...prev, options: next };
                            })
                          }
                          placeholder="展示名称（如 私有化）"
                        />
                        <Select
                          value={opt.color || 'info'}
                          onValueChange={(val) => {
                            if (!val) return;
                            setForm((prev) => {
                              const next = [...prev.options];
                              next[idx] = { ...next[idx], color: val };
                              return { ...prev, options: next };
                            });
                          }}
                        >
                          <SelectTrigger>
                            <SelectValue>
                              {COLOR_TONE_OPTIONS.find((c) => c.value === opt.color)?.label ?? '科技蓝'}
                            </SelectValue>
                          </SelectTrigger>
                          <SelectContent>
                            {COLOR_TONE_OPTIONS.map((tone) => (
                              <SelectItem key={tone.value} value={tone.value}>
                                {tone.label}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                        <Button
                          type="button"
                          variant="ghost"
                          size="xs"
                          disabled={form.options.length <= 1}
                          onClick={() =>
                            setForm((prev) => ({
                              ...prev,
                              options: prev.options.filter((_, itemIdx) => itemIdx !== idx),
                            }))
                          }
                        >
                          <IconX className="size-3.5 text-muted-foreground" stroke={1.8} />
                        </Button>
                      </div>
                    ))}
                  </div>
                </div>
              ) : null}

              <div className="col-span-2 grid grid-cols-3 gap-2.5 rounded-[10px] border border-border bg-card p-3">
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <div className="font-medium text-foreground">是否必填</div>
                    <div className="text-[10.5px] text-muted-foreground">保存时强制校验</div>
                  </div>
                  <Switch
                    checked={form.requiredFlag}
                    onCheckedChange={(checked) =>
                      setForm((prev) => ({ ...prev, requiredFlag: checked }))
                    }
                  />
                </div>
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <div className="font-medium text-foreground">允许筛选</div>
                    <div className="text-[10.5px] text-muted-foreground">写入强类型索引</div>
                  </div>
                  <Switch
                    checked={form.filterableFlag}
                    onCheckedChange={(checked) =>
                      setForm((prev) => ({ ...prev, filterableFlag: checked }))
                    }
                  />
                </div>
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <div className="font-medium text-foreground">列表默认显</div>
                    <div className="text-[10.5px] text-muted-foreground">自动作为表格列</div>
                  </div>
                  <Switch
                    checked={form.defaultVisibleFlag}
                    onCheckedChange={(checked) =>
                      setForm((prev) => ({ ...prev, defaultVisibleFlag: checked }))
                    }
                  />
                </div>
              </div>
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setFormOpen(false)}>
                取消
              </Button>
              <Button type="submit" disabled={saveMutation.isPending}>
                {saveMutation.isPending ? '保存中…' : isEditing ? '保存修改' : '确认创建'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      {/* 删除确认弹窗 */}
      <Dialog open={deleteTarget !== null} onOpenChange={(next) => !next && setDeleteTarget(null)}>
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>确认删除自定义字段</DialogTitle>
            <DialogDescription>
              删除字段「{deleteTarget?.fieldLabel}」（{deleteTarget?.fieldKey}）后，该字段在列表、看板及筛选器中将不可用。
            </DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button type="button" variant="outline" onClick={() => setDeleteTarget(null)}>
              取消
            </Button>
            <Button
              type="button"
              variant="destructive"
              disabled={deleteMutation.isPending}
              onClick={() => {
                if (deleteTarget) deleteMutation.mutate(deleteTarget.fieldId);
              }}
            >
              {deleteMutation.isPending ? '删除中…' : '确认删除'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </>
  );
}

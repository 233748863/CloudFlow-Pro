import * as React from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  IconBookmark,
  IconBuilding,
  IconCategory,
  IconChevronDown,
  IconColumns,
  IconDeviceFloppy,
  IconFilter,
  IconLayoutGrid,
  IconLayoutKanban,
  IconList,
  IconLock,
  IconPin,
  IconPinned,
  IconPlus,
  IconTrash,
  IconUsersGroup,
  IconWorld,
  IconX,
} from '@tabler/icons-react';
import {
  FILTER_OPERATOR_LABELS,
  SHARE_SCOPE_LABELS,
  createCrmSavedView,
  deleteCrmSavedView,
  getAllowedOperatorsForFieldType,
  setDefaultCrmSavedView,
  updateCrmSavedView,
  type CrmCustomFieldDefVO,
  type CrmObjectType,
  type CrmSavedViewSavePayload,
  type CrmSavedViewVO,
  type CustomFieldFilterOperator,
  type SavedViewShareScope,
  type SavedViewType,
  type ViewColumnConfig,
  type ViewFilterCondition,
  type ViewFilterDsl,
  type ViewSortConfig,
} from '@/services/crm/metadataViews';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { getErrorMessage } from '@/utils/errorMessage';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Switch } from '@/components/ui/switch';
import { Checkbox } from '@/components/ui/checkbox';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import { MultiSelect, type MultiSelectOption } from '@/components/ui/multi-select';
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuLabel,
  DropdownMenuSeparator,
  DropdownMenuTrigger,
} from '@/components/ui/dropdown-menu';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import { toast } from '@/components/ui/toast';

export type WorkspaceDisplayMode = 'TABLE' | 'KANBAN' | 'GROUPED' | 'CARDS' | 'CONTEXT';

export interface GroupByOption {
  value: string;
  label: string;
}

export interface SavedViewsToolbarProps {
  objectType: CrmObjectType;
  views: CrmSavedViewVO[];
  fields: CrmCustomFieldDefVO[];
  activeViewId: number | null;
  displayMode: WorkspaceDisplayMode;
  groupByField: string;
  ownerScope: 'ALL' | 'MINE';
  visibleCustomFieldKeys: string[];
  filterDsl: ViewFilterDsl;
  sortConfig?: ViewSortConfig | null;
  canManageViews: boolean;
  canShareViews: boolean;
  standardGroupByOptions: GroupByOption[];
  matchedCustomCount?: number | null;
  onSelectView: (view: CrmSavedViewVO | null) => void;
  onDisplayModeChange: (mode: WorkspaceDisplayMode) => void;
  onGroupByFieldChange: (field: string) => void;
  onOwnerScopeChange: (scope: 'ALL' | 'MINE') => void;
  onVisibleCustomFieldKeysChange: (keys: string[]) => void;
  onFilterDslChange: (dsl: ViewFilterDsl) => void;
}

function scopeBadgeMeta(scope: SavedViewShareScope): { label: string; tone: BadgeTone } {
  if (scope === 'TENANT') return { label: '全员', tone: 'purple' };
  if (scope === 'DEPT') return { label: '部门', tone: 'info' };
  return { label: '个人', tone: 'neutral' };
}

function scopeIcon(scope: SavedViewShareScope): React.ReactNode {
  if (scope === 'TENANT') return <IconWorld className="size-3.5 text-purple-600" stroke={1.75} />;
  if (scope === 'DEPT') return <IconUsersGroup className="size-3.5 text-primary" stroke={1.75} />;
  return <IconLock className="size-3.5 text-muted-foreground" stroke={1.75} />;
}

function toSavedViewType(mode: WorkspaceDisplayMode): SavedViewType {
  if (mode === 'KANBAN' || mode === 'GROUPED') return mode;
  return 'TABLE';
}

export function SavedViewsToolbar({
  objectType,
  views,
  fields,
  activeViewId,
  displayMode,
  groupByField,
  ownerScope,
  visibleCustomFieldKeys,
  filterDsl,
  sortConfig,
  canManageViews,
  canShareViews,
  standardGroupByOptions,
  matchedCustomCount,
  onSelectView,
  onDisplayModeChange,
  onGroupByFieldChange,
  onOwnerScopeChange,
  onVisibleCustomFieldKeysChange,
  onFilterDslChange,
}: SavedViewsToolbarProps) {
  const queryClient = useQueryClient();
  const [filterDialogOpen, setFilterDialogOpen] = React.useState(false);
  const [draftDsl, setDraftDsl] = React.useState<ViewFilterDsl>(filterDsl);

  const [saveDialogOpen, setSaveDialogOpen] = React.useState(false);
  const [saveMode, setSaveMode] = React.useState<'CREATE' | 'UPDATE'>('CREATE');
  const [viewName, setViewName] = React.useState('');
  const [viewType, setViewType] = React.useState<SavedViewType>('TABLE');
  const [saveGroupBy, setSaveGroupBy] = React.useState(groupByField || 'levelCode');
  const [shareScope, setShareScope] = React.useState<SavedViewShareScope>('PRIVATE');
  const [isDefault, setIsDefault] = React.useState(false);

  const activeView = React.useMemo(
    () => views.find((v) => v.viewId === activeViewId) ?? null,
    [views, activeViewId],
  );

  const filterableFields = React.useMemo(
    () => fields.filter((f) => f.status === 'ACTIVE' && f.filterableFlag),
    [fields],
  );

  const allGroupByOptions = React.useMemo<GroupByOption[]>(() => {
    const customOptions: GroupByOption[] = fields
      .filter((f) => f.status === 'ACTIVE' && (f.fieldType === 'SELECT' || f.fieldType === 'BOOLEAN'))
      .map((f) => ({
        value: `cf.${f.fieldKey}`,
        label: `扩展：${f.fieldLabel}`,
      }));
    return [...standardGroupByOptions, ...customOptions];
  }, [fields, standardGroupByOptions]);

  const invalidateMetadata = React.useCallback(() => {
    void queryClient.invalidateQueries({ queryKey: ['crm-metadata-workspace', objectType] });
  }, [objectType, queryClient]);

  const saveViewMutation = useMutation({
    mutationFn: (payload: CrmSavedViewSavePayload) =>
      saveMode === 'UPDATE' && payload.viewId
        ? updateCrmSavedView(payload.viewId, payload)
        : createCrmSavedView(payload),
    onSuccess: (saved) => {
      toast({
        message: saveMode === 'UPDATE' ? `已更新视图「${saved.viewName}」` : `已保存视图「${saved.viewName}」`,
        state: 'success',
      });
      setSaveDialogOpen(false);
      invalidateMetadata();
      onSelectView(saved);
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '保存视图失败'), state: 'error' });
    },
  });

  const setDefaultMutation = useMutation({
    mutationFn: (viewId: number) => setDefaultCrmSavedView(viewId),
    onSuccess: (updated) => {
      toast({ message: `已将「${updated.viewName}」设为默认视图`, state: 'success' });
      invalidateMetadata();
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '设置默认视图失败'), state: 'error' });
    },
  });

  const deleteViewMutation = useMutation({
    mutationFn: (viewId: number) => deleteCrmSavedView(viewId),
    onSuccess: (_res, deletedId) => {
      toast({ message: '视图已删除', state: 'success' });
      if (activeViewId === deletedId) {
        onSelectView(null);
      }
      invalidateMetadata();
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '删除视图失败'), state: 'error' });
    },
  });

  const openFilterBuilder = () => {
    setDraftDsl({
      logic: filterDsl.logic || 'AND',
      conditions:
        filterDsl.conditions.length > 0
          ? filterDsl.conditions.map((c) => ({
              ...c,
              values: c.values ? [...c.values] : undefined,
            }))
          : filterableFields.length > 0
            ? [
                {
                  fieldKey: filterableFields[0].fieldKey,
                  source: 'CUSTOM',
                  operator: getAllowedOperatorsForFieldType(filterableFields[0].fieldType)[0],
                  value: '',
                },
              ]
            : [],
    });
    setFilterDialogOpen(true);
  };

  const openSaveDialog = (mode: 'CREATE' | 'UPDATE') => {
    setSaveMode(mode);
    if (mode === 'UPDATE' && activeView) {
      setViewName(activeView.viewName);
      setViewType(toSavedViewType(displayMode));
      setSaveGroupBy(groupByField || activeView.groupByField || allGroupByOptions[0]?.value || 'levelCode');
      setShareScope(activeView.shareScope);
      setIsDefault(activeView.isDefault);
    } else {
      setViewName(activeView ? `${activeView.viewName}（副本）` : '');
      setViewType(toSavedViewType(displayMode));
      setSaveGroupBy(groupByField || allGroupByOptions[0]?.value || 'levelCode');
      setShareScope('PRIVATE');
      setIsDefault(false);
    }
    setSaveDialogOpen(true);
  };

  const handleConfirmSaveView = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const trimmed = viewName.trim();
    if (!trimmed) {
      toast({ message: '请输入视图名称', state: 'warning' });
      return;
    }
    const visibleColumns: ViewColumnConfig[] = visibleCustomFieldKeys.map((key, idx) => ({
      columnKey: `cf.${key}`,
      visible: true,
      sortNo: idx,
    }));
    const cleanedDsl: ViewFilterDsl | null =
      filterDsl.conditions.length > 0
        ? {
            logic: filterDsl.logic,
            conditions: filterDsl.conditions,
          }
        : null;

    saveViewMutation.mutate({
      viewId: saveMode === 'UPDATE' && activeView ? activeView.viewId : undefined,
      objectType,
      viewName: trimmed,
      viewType,
      groupByField: viewType === 'KANBAN' || viewType === 'GROUPED' ? saveGroupBy : null,
      visibleColumns,
      filterDsl: cleanedDsl,
      sortConfig: sortConfig ?? null,
      shareScope,
      isDefault,
    });
  };

  const handleApplyFilters = () => {
    const validConditions: ViewFilterCondition[] = [];
    for (const cond of draftDsl.conditions) {
      const def = filterableFields.find((f) => f.fieldKey === cond.fieldKey);
      if (!def) continue;
      if (cond.operator === 'IS_EMPTY') {
        validConditions.push({
          fieldKey: def.fieldKey,
          source: 'CUSTOM',
          operator: 'IS_EMPTY',
        });
        continue;
      }
      if (cond.operator === 'IN') {
        const vals = (cond.values ?? []).filter((v) => v.trim().length > 0);
        if (vals.length === 0) {
          toast({ message: `请为「${def.fieldLabel}」选择至少一个筛选值`, state: 'warning' });
          return;
        }
        validConditions.push({
          fieldKey: def.fieldKey,
          source: 'CUSTOM',
          operator: 'IN',
          values: vals,
        });
        continue;
      }
      const scalar = (cond.value ?? '').trim();
      if (!scalar) {
        toast({ message: `请填写「${def.fieldLabel}」的筛选值`, state: 'warning' });
        return;
      }
      validConditions.push({
        fieldKey: def.fieldKey,
        source: 'CUSTOM',
        operator: cond.operator,
        value: scalar,
      });
    }
    onFilterDslChange({
      logic: draftDsl.logic,
      conditions: validConditions,
    });
    setFilterDialogOpen(false);
  };

  const activeFilterCount = filterDsl.conditions.length;
  const showGroupPicker = displayMode === 'KANBAN' || displayMode === 'GROUPED';

  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-[12px] border border-border bg-card px-3 py-2">
        {/* 左侧：视图切换器 + 非破坏性「全部 / 我负责的」快切胶囊 + 自定义筛选器 */}
        <div className="flex min-w-0 flex-wrap items-center gap-2">
          <DropdownMenu>
            <DropdownMenuTrigger
              render={
                <Button variant="outline" size="sm" className="max-w-[240px] gap-1.5 font-medium" />
              }
            >
              <IconBookmark className="size-3.5 shrink-0 text-primary" stroke={1.8} />
              <span className="truncate">{activeView ? activeView.viewName : '系统默认视图'}</span>
              {activeView ? (
                <Badge tone={scopeBadgeMeta(activeView.shareScope).tone}>
                  {scopeBadgeMeta(activeView.shareScope).label}
                </Badge>
              ) : null}
              <IconChevronDown className="size-3.5 shrink-0 text-muted-foreground" stroke={1.75} />
            </DropdownMenuTrigger>
            <DropdownMenuContent align="start" className="w-[300px]">
              <DropdownMenuLabel>切换已保存视图（默认视图自动置顶）</DropdownMenuLabel>
              <DropdownMenuItem
                onClick={() => onSelectView(null)}
                className="justify-between"
              >
                <div className="flex items-center gap-2">
                  <IconList className="size-3.5 text-muted-foreground" stroke={1.8} />
                  <span>系统默认视图（重置筛选）</span>
                </div>
                {activeViewId === null ? <Badge tone="info">当前</Badge> : null}
              </DropdownMenuItem>

              {views.length > 0 ? <DropdownMenuSeparator /> : null}

              {views.map((view) => {
                const isSelected = view.viewId === activeViewId;
                const meta = scopeBadgeMeta(view.shareScope);
                return (
                  <div
                    key={view.viewId}
                    className="flex items-center justify-between gap-1 rounded-[6px] px-1.5 py-1 hover:bg-muted"
                  >
                    <button
                      type="button"
                      onClick={() => onSelectView(view)}
                      className="flex min-w-0 flex-1 cursor-pointer items-center gap-1.5 text-left text-xs"
                    >
                      {scopeIcon(view.shareScope)}
                      <span className={isSelected ? 'truncate font-semibold text-primary' : 'truncate text-foreground'}>
                        {view.viewName}
                      </span>
                      {view.isDefault ? (
                        <IconPinned className="size-3 shrink-0 text-amber-500" stroke={2} />
                      ) : null}
                      <Badge tone={meta.tone}>{meta.label}</Badge>
                    </button>

                    {view.editable ? (
                      <div className="flex shrink-0 items-center gap-0.5">
                        {!view.isDefault ? (
                          <Button
                            type="button"
                            variant="ghost"
                            size="xs"
                            title="设为默认视图"
                            disabled={setDefaultMutation.isPending}
                            onClick={() => setDefaultMutation.mutate(view.viewId)}
                          >
                            <IconPin className="size-3 text-muted-foreground" stroke={1.8} />
                          </Button>
                        ) : null}
                        <Button
                          type="button"
                          variant="ghost"
                          size="xs"
                          title="删除视图"
                          disabled={deleteViewMutation.isPending}
                          onClick={() => deleteViewMutation.mutate(view.viewId)}
                        >
                          <IconTrash className="size-3 text-destructive" stroke={1.8} />
                        </Button>
                      </div>
                    ) : null}
                  </div>
                );
              })}

              {canManageViews ? (
                <>
                  <DropdownMenuSeparator />
                  {activeView && activeView.editable ? (
                    <DropdownMenuItem onClick={() => openSaveDialog('UPDATE')}>
                      <IconDeviceFloppy className="size-3.5 text-primary" stroke={1.8} />
                      <span>覆盖更新当前视图</span>
                    </DropdownMenuItem>
                  ) : null}
                  <DropdownMenuItem onClick={() => openSaveDialog('CREATE')}>
                    <IconPlus className="size-3.5 text-primary" stroke={2} />
                    <span>另存为新视图…</span>
                  </DropdownMenuItem>
                </>
              ) : null}
            </DropdownMenuContent>
          </DropdownMenu>

          {/* 非破坏性「全部 / 我负责的」快切胶囊（叠加负责人维度而不破坏当前视图筛选） */}
          <SegmentedControl<'ALL' | 'MINE'>
            size="sm"
            value={ownerScope}
            onChange={onOwnerScopeChange}
            options={[
              { value: 'ALL', label: '全部' },
              { value: 'MINE', label: '我负责的' },
            ]}
          />

          {/* 自定义字段筛选器 */}
          <Button
            type="button"
            variant={activeFilterCount > 0 ? 'secondary' : 'outline'}
            size="sm"
            className="gap-1.5"
            disabled={filterableFields.length === 0}
            onClick={openFilterBuilder}
          >
            <IconFilter className="size-3.5" stroke={1.8} />
            <span>扩展筛选</span>
            {activeFilterCount > 0 ? <Badge tone="info" count={activeFilterCount} /> : null}
          </Button>

          {activeFilterCount > 0 ? (
            <div className="flex items-center gap-1.5">
              {typeof matchedCustomCount === 'number' ? (
                <Badge tone="success" dot>
                  索引命中 {matchedCustomCount} 条
                </Badge>
              ) : null}
              <Button
                type="button"
                variant="ghost"
                size="xs"
                onClick={() => onFilterDslChange({ logic: 'AND', conditions: [] })}
              >
                <IconX className="size-3" stroke={2} />
                <span>清除扩展筛选</span>
              </Button>
            </div>
          ) : null}
        </div>

        {/* 右侧：分组依据 + 自定义列显隐 + 视图形态切换 + 另存为视图 */}
        <div className="flex flex-wrap items-center gap-2">
          {showGroupPicker ? (
            <div className="flex items-center gap-1.5">
              <span className="text-[11.5px] text-muted-foreground">分组字段</span>
              <div className="w-[152px]">
                <Select value={groupByField} onValueChange={(v) => v && onGroupByFieldChange(v)}>
                  <SelectTrigger>
                    <SelectValue>
                      {allGroupByOptions.find((o) => o.value === groupByField)?.label ?? '客户分层'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    {allGroupByOptions.map((opt) => (
                      <SelectItem key={opt.value} value={opt.value}>
                        {opt.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
              </div>
            </div>
          ) : null}

          {fields.length > 0 && displayMode === 'TABLE' ? (
            <Popover>
              <PopoverTrigger render={<Button variant="outline" size="sm" className="gap-1.5" />}>
                <IconColumns className="size-3.5" stroke={1.75} />
                <span>扩展列</span>
                {visibleCustomFieldKeys.length > 0 ? (
                  <Badge tone="neutral" count={visibleCustomFieldKeys.length} />
                ) : null}
              </PopoverTrigger>
              <PopoverContent align="end" className="w-60 space-y-2 p-3">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-semibold text-foreground">表格展示的扩展字段列</span>
                  <button
                    type="button"
                    onClick={() => onVisibleCustomFieldKeysChange(fields.map((f) => f.fieldKey))}
                    className="cursor-pointer text-[11px] text-primary hover:underline"
                  >
                    全选
                  </button>
                </div>
                <div className="max-h-56 space-y-1.5 overflow-y-auto pr-1">
                  {fields.map((field) => {
                    const checked = visibleCustomFieldKeys.includes(field.fieldKey);
                    return (
                      <label
                        key={field.fieldId}
                        className="flex cursor-pointer items-center justify-between gap-2 rounded-[6px] px-1.5 py-1 text-xs hover:bg-muted"
                      >
                        <div className="flex min-w-0 items-center gap-2">
                          <Checkbox
                            checked={checked}
                            onCheckedChange={(nextChecked) => {
                              if (nextChecked) {
                                onVisibleCustomFieldKeysChange([
                                  ...visibleCustomFieldKeys,
                                  field.fieldKey,
                                ]);
                              } else {
                                onVisibleCustomFieldKeysChange(
                                  visibleCustomFieldKeys.filter((k) => k !== field.fieldKey),
                                );
                              }
                            }}
                          />
                          <span className="truncate text-foreground">{field.fieldLabel}</span>
                        </div>
                        <span className="shrink-0 font-mono text-[10px] text-muted-foreground">
                          {field.fieldKey}
                        </span>
                      </label>
                    );
                  })}
                </div>
              </PopoverContent>
            </Popover>
          ) : null}

          <SegmentedControl<WorkspaceDisplayMode>
            size="sm"
            value={displayMode}
            onChange={onDisplayModeChange}
            options={[
              { value: 'TABLE', label: '表格', icon: <IconList className="size-3.5" stroke={1.8} /> },
              { value: 'KANBAN', label: '看板', icon: <IconLayoutKanban className="size-3.5" stroke={1.8} /> },
              { value: 'GROUPED', label: '分组', icon: <IconCategory className="size-3.5" stroke={1.8} /> },
              { value: 'CARDS', label: '卡片', icon: <IconLayoutGrid className="size-3.5" stroke={1.8} /> },
              { value: 'CONTEXT', label: '上下文', icon: <IconBuilding className="size-3.5" stroke={1.8} /> },
            ]}
          />

          {canManageViews ? (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="gap-1.5"
              onClick={() => openSaveDialog('CREATE')}
            >
              <IconDeviceFloppy className="size-3.5" stroke={1.8} />
              <span>另存视图</span>
            </Button>
          ) : null}
        </div>
      </div>

      {/* 自定义字段筛选条件构造弹窗 */}
      <Dialog open={filterDialogOpen} onOpenChange={setFilterDialogOpen}>
        <DialogContent className="w-[640px]">
          <DialogHeader>
            <DialogTitle>自定义扩展字段筛选器</DialogTitle>
            <DialogDescription>
              所有条件通过服务端强类型索引列执行参数化查询，支持与「全部 / 我负责的」快切无损叠加
            </DialogDescription>
          </DialogHeader>

          <div className="max-h-[62vh] space-y-3 overflow-y-auto p-5 text-xs">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2">
                <span className="text-muted-foreground">多条件组合逻辑</span>
                <SegmentedControl<'AND' | 'OR'>
                  size="sm"
                  value={draftDsl.logic}
                  onChange={(nextLogic) => setDraftDsl((prev) => ({ ...prev, logic: nextLogic }))}
                  options={[
                    { value: 'AND', label: '满足全部 (AND)' },
                    { value: 'OR', label: '满足任一 (OR)' },
                  ]}
                />
              </div>
              <Button
                type="button"
                variant="outline"
                size="xs"
                disabled={filterableFields.length === 0}
                onClick={() => {
                  const first = filterableFields[0];
                  if (!first) return;
                  setDraftDsl((prev) => ({
                    ...prev,
                    conditions: [
                      ...prev.conditions,
                      {
                        fieldKey: first.fieldKey,
                        source: 'CUSTOM',
                        operator: getAllowedOperatorsForFieldType(first.fieldType)[0],
                        value: '',
                      },
                    ],
                  }));
                }}
              >
                <IconPlus className="size-3" stroke={2} />
                <span>添加条件</span>
              </Button>
            </div>

            {draftDsl.conditions.length === 0 ? (
              <div className="rounded-[10px] border border-dashed border-border py-8 text-center text-muted-foreground">
                暂无筛选条件，点击右上角「添加条件」开始构造
              </div>
            ) : (
              <div className="space-y-2">
                {draftDsl.conditions.map((cond, idx) => {
                  const fieldDef =
                    filterableFields.find((f) => f.fieldKey === cond.fieldKey) ?? filterableFields[0];
                  const allowedOps = fieldDef
                    ? getAllowedOperatorsForFieldType(fieldDef.fieldType)
                    : (['EQ'] as CustomFieldFilterOperator[]);

                  const updateCond = (patch: Partial<ViewFilterCondition>) => {
                    setDraftDsl((prev) => {
                      const next = [...prev.conditions];
                      next[idx] = { ...next[idx], ...patch };
                      return { ...prev, conditions: next };
                    });
                  };

                  return (
                    <div
                      key={idx}
                      className="grid grid-cols-[150px_118px_1fr_28px] items-center gap-2 rounded-[8px] border border-border bg-slate-50/60 p-2 dark:bg-muted/25"
                    >
                      <Select
                        value={fieldDef?.fieldKey || ''}
                        onValueChange={(nextKey) => {
                          if (!nextKey) return;
                          const nextField = filterableFields.find((f) => f.fieldKey === nextKey);
                          if (!nextField) return;
                          const ops = getAllowedOperatorsForFieldType(nextField.fieldType);
                          updateCond({
                            fieldKey: nextKey,
                            operator: ops.includes(cond.operator) ? cond.operator : ops[0],
                            value: '',
                            values: [],
                          });
                        }}
                      >
                        <SelectTrigger>
                          <SelectValue>{fieldDef?.fieldLabel ?? '选择字段'}</SelectValue>
                        </SelectTrigger>
                        <SelectContent>
                          {filterableFields.map((f) => (
                            <SelectItem key={f.fieldKey} value={f.fieldKey}>
                              {f.fieldLabel}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>

                      <Select
                        value={cond.operator}
                        onValueChange={(nextOp) => {
                          if (nextOp) {
                            updateCond({ operator: nextOp as CustomFieldFilterOperator });
                          }
                        }}
                      >
                        <SelectTrigger>
                          <SelectValue>{FILTER_OPERATOR_LABELS[cond.operator]}</SelectValue>
                        </SelectTrigger>
                        <SelectContent>
                          {allowedOps.map((op) => (
                            <SelectItem key={op} value={op}>
                              {FILTER_OPERATOR_LABELS[op]}
                            </SelectItem>
                          ))}
                        </SelectContent>
                      </Select>

                      <div>
                        {cond.operator === 'IS_EMPTY' ? (
                          <span className="text-[11.5px] text-muted-foreground">无需输入值</span>
                        ) : cond.operator === 'IN' &&
                          fieldDef &&
                          (fieldDef.fieldType === 'SELECT' || fieldDef.fieldType === 'MULTI_SELECT') ? (
                          <MultiSelect
                            options={fieldDef.options.map<MultiSelectOption>((o) => ({
                              value: o.value,
                              label: o.label,
                            }))}
                            value={cond.values ?? []}
                            placeholder="选择多个枚举值…"
                            onChange={(vals) => updateCond({ values: vals })}
                          />
                        ) : cond.operator === 'IN' ? (
                          <Input
                            value={(cond.values ?? []).join(',')}
                            placeholder="多个值用英文逗号分隔"
                            onChange={(e) =>
                              updateCond({
                                values: e.target.value
                                  .split(',')
                                  .map((s) => s.trim())
                                  .filter(Boolean),
                              })
                            }
                          />
                        ) : fieldDef?.fieldType === 'SELECT' || fieldDef?.fieldType === 'MULTI_SELECT' ? (
                          <Select
                            value={cond.value || '__NONE__'}
                            onValueChange={(v) =>
                              updateCond({ value: !v || v === '__NONE__' ? '' : v })
                            }
                          >
                            <SelectTrigger>
                              <SelectValue>
                                {fieldDef.options.find((o) => o.value === cond.value)?.label || '请选择选项'}
                              </SelectValue>
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="__NONE__">请选择…</SelectItem>
                              {fieldDef.options.map((opt) => (
                                <SelectItem key={opt.value} value={opt.value}>
                                  {opt.label}
                                </SelectItem>
                              ))}
                            </SelectContent>
                          </Select>
                        ) : fieldDef?.fieldType === 'BOOLEAN' ? (
                          <Select
                            value={cond.value || '__NONE__'}
                            onValueChange={(v) =>
                              updateCond({ value: !v || v === '__NONE__' ? '' : v })
                            }
                          >
                            <SelectTrigger>
                              <SelectValue>
                                {cond.value === 'true' ? '是' : cond.value === 'false' ? '否' : '请选择'}
                              </SelectValue>
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="true">是</SelectItem>
                              <SelectItem value="false">否</SelectItem>
                            </SelectContent>
                          </Select>
                        ) : fieldDef?.fieldType === 'DATE' ? (
                          <Input
                            type="date"
                            value={cond.value || ''}
                            onChange={(e) => updateCond({ value: e.target.value })}
                          />
                        ) : fieldDef?.fieldType === 'NUMBER' || fieldDef?.fieldType === 'CURRENCY' ? (
                          <Input
                            type="number"
                            value={cond.value || ''}
                            placeholder="请输入数值"
                            className="tabular-nums"
                            onChange={(e) => updateCond({ value: e.target.value })}
                          />
                        ) : fieldDef?.fieldType === 'USER_REF' ? (
                          <UnifiedOrgPicker
                            mode="user"
                            value={cond.value ? Number(cond.value) : null}
                            placeholder="选择员工…"
                            onChange={(val) =>
                              updateCond({ value: typeof val === 'number' ? String(val) : '' })
                            }
                          />
                        ) : (
                          <Input
                            value={cond.value || ''}
                            placeholder="请输入匹配文本"
                            onChange={(e) => updateCond({ value: e.target.value })}
                          />
                        )}
                      </div>

                      <Button
                        type="button"
                        variant="ghost"
                        size="xs"
                        onClick={() =>
                          setDraftDsl((prev) => ({
                            ...prev,
                            conditions: prev.conditions.filter((_, itemIdx) => itemIdx !== idx),
                          }))
                        }
                      >
                        <IconX className="size-3.5 text-muted-foreground" stroke={1.8} />
                      </Button>
                    </div>
                  );
                })}
              </div>
            )}
          </div>

          <DialogFooter>
            <Button
              type="button"
              variant="ghost"
              onClick={() => {
                onFilterDslChange({ logic: 'AND', conditions: [] });
                setFilterDialogOpen(false);
              }}
            >
              清空筛选
            </Button>
            <Button type="button" variant="outline" onClick={() => setFilterDialogOpen(false)}>
              取消
            </Button>
            <Button type="button" onClick={handleApplyFilters}>
              应用索引筛选
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* 另存为视图 / 共享配置弹窗 */}
      <Dialog open={saveDialogOpen} onOpenChange={setSaveDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>{saveMode === 'UPDATE' ? '更新已保存视图' : '另存为新视图'}</DialogTitle>
            <DialogDescription>
              将当前展示形态、可见扩展列、分组依据及筛选条件持久化保存，并按范围共享给团队成员
            </DialogDescription>
          </DialogHeader>

          <form onSubmit={handleConfirmSaveView}>
            <div className="space-y-3 p-5 text-xs">
              <div className="space-y-1">
                <label className="font-medium text-foreground">视图名称 *</label>
                <Input
                  value={viewName}
                  onChange={(e) => setViewName(e.target.value)}
                  placeholder="例如：高预算私有化客户看板"
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="font-medium text-foreground">展示形态</label>
                  <Select
                    value={viewType}
                    onValueChange={(v) => v && setViewType(v as SavedViewType)}
                  >
                    <SelectTrigger>
                      <SelectValue>
                        {viewType === 'KANBAN'
                          ? '动态看板 (KANBAN)'
                          : viewType === 'GROUPED'
                            ? '分组视图 (GROUPED)'
                            : '高密表格 (TABLE)'}
                      </SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="TABLE">高密表格 (TABLE)</SelectItem>
                      <SelectItem value="KANBAN">动态看板 (KANBAN)</SelectItem>
                      <SelectItem value="GROUPED">分组视图 (GROUPED)</SelectItem>
                    </SelectContent>
                  </Select>
                </div>

                <div className="space-y-1">
                  <label className="font-medium text-foreground">共享范围</label>
                  <Select
                    value={shareScope}
                    onValueChange={(v) => v && setShareScope(v as SavedViewShareScope)}
                  >
                    <SelectTrigger>
                      <SelectValue>{SHARE_SCOPE_LABELS[shareScope]}</SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="PRIVATE">仅个人可见 (PRIVATE)</SelectItem>
                      <SelectItem value="DEPT" disabled={!canShareViews}>
                        部门共享 (DEPT){!canShareViews ? '（需共享权限）' : ''}
                      </SelectItem>
                      <SelectItem value="TENANT" disabled={!canShareViews}>
                        全员共享 (TENANT){!canShareViews ? '（需共享权限）' : ''}
                      </SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              </div>

              {viewType === 'KANBAN' || viewType === 'GROUPED' ? (
                <div className="space-y-1">
                  <label className="font-medium text-foreground">看板 / 分组依据字段 *</label>
                  <Select value={saveGroupBy} onValueChange={(v) => v && setSaveGroupBy(v)}>
                    <SelectTrigger>
                      <SelectValue>
                        {allGroupByOptions.find((o) => o.value === saveGroupBy)?.label ?? saveGroupBy}
                      </SelectValue>
                    </SelectTrigger>
                    <SelectContent>
                      {allGroupByOptions.map((opt) => (
                        <SelectItem key={opt.value} value={opt.value}>
                          {opt.label}
                        </SelectItem>
                      ))}
                    </SelectContent>
                  </Select>
                </div>
              ) : null}

              <div className="flex items-center justify-between rounded-[8px] border border-border bg-slate-50/70 px-3 py-2.5 dark:bg-muted/30">
                <div>
                  <div className="font-medium text-foreground">设为默认置顶视图</div>
                  <div className="text-[11px] text-muted-foreground">
                    进入工作台时自动置顶展示（按所属共享范围生效）
                  </div>
                </div>
                <Switch checked={isDefault} onCheckedChange={setIsDefault} />
              </div>

              <div className="rounded-[8px] border border-border bg-card px-3 py-2 text-[11px] text-muted-foreground">
                本次将保存：{visibleCustomFieldKeys.length} 个扩展显示列 ·{' '}
                {filterDsl.conditions.length} 条自定义字段筛选条件
              </div>
            </div>

            <DialogFooter>
              <Button type="button" variant="outline" onClick={() => setSaveDialogOpen(false)}>
                取消
              </Button>
              <Button type="submit" disabled={saveViewMutation.isPending}>
                {saveViewMutation.isPending ? '保存中…' : '确认保存视图'}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </>
  );
}

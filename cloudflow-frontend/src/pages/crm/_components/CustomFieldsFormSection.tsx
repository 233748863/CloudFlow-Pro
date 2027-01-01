import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconDeviceFloppy, IconSettings, IconSparkles } from '@tabler/icons-react';
import {
  getCrmRecordCustomFieldValues,
  saveCrmRecordCustomFieldValues,
  type CrmCustomFieldDefVO,
  type CrmObjectType,
  type CustomFieldValueItem,
} from '@/services/crm/metadataViews';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { getErrorMessage } from '@/utils/errorMessage';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Switch } from '@/components/ui/switch';
import { Badge } from '@/components/ui/badge';
import { MultiSelect, type MultiSelectOption } from '@/components/ui/multi-select';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { Skeleton } from '@/components/ui/skeleton';
import { toast } from '@/components/ui/toast';

interface DraftFieldValue {
  textValue: string;
  boolValue: boolean;
  hasBoolValue: boolean;
  multiValues: string[];
  userRefId: number | null;
  userRefName: string;
}

function buildInitialDraft(
  fields: CrmCustomFieldDefVO[],
  items: CustomFieldValueItem[],
): Record<string, DraftFieldValue> {
  const itemByKey = new Map<string, CustomFieldValueItem>();
  for (const item of items) {
    itemByKey.set(item.fieldKey, item);
  }
  const draft: Record<string, DraftFieldValue> = {};
  for (const field of fields) {
    const val = itemByKey.get(field.fieldKey);
    const defaultStr = field.defaultValue ?? '';
    if (field.fieldType === 'BOOLEAN') {
      const hasVal = val?.boolValue !== undefined && val?.boolValue !== null;
      draft[field.fieldKey] = {
        textValue: '',
        boolValue: hasVal ? Boolean(val?.boolValue) : defaultStr.toLowerCase() === 'true',
        hasBoolValue: hasVal || defaultStr !== '',
        multiValues: [],
        userRefId: null,
        userRefName: '',
      };
    } else if (field.fieldType === 'MULTI_SELECT') {
      draft[field.fieldKey] = {
        textValue: '',
        boolValue: false,
        hasBoolValue: false,
        multiValues: val?.multiValues ? [...val.multiValues] : [],
        userRefId: null,
        userRefName: '',
      };
    } else if (field.fieldType === 'USER_REF') {
      draft[field.fieldKey] = {
        textValue: val?.userRefId ? String(val.userRefId) : '',
        boolValue: false,
        hasBoolValue: false,
        multiValues: [],
        userRefId: val?.userRefId ?? null,
        userRefName: val?.userRefName || '',
      };
    } else if (field.fieldType === 'NUMBER' || field.fieldType === 'CURRENCY') {
      const numStr =
        val?.numberValue !== undefined && val?.numberValue !== null
          ? String(val.numberValue)
          : val?.textValue ?? defaultStr;
      draft[field.fieldKey] = {
        textValue: numStr,
        boolValue: false,
        hasBoolValue: false,
        multiValues: [],
        userRefId: null,
        userRefName: '',
      };
    } else {
      draft[field.fieldKey] = {
        textValue: val?.textValue ?? defaultStr,
        boolValue: false,
        hasBoolValue: false,
        multiValues: [],
        userRefId: null,
        userRefName: '',
      };
    }
  }
  return draft;
}

export interface CustomFieldsFormSectionProps {
  objectType: CrmObjectType;
  recordId: number;
  fields: CrmCustomFieldDefVO[];
  canManageFields?: boolean;
  onOpenFieldManager?: () => void;
  onSaved?: () => void;
}

export function CustomFieldsFormSection({
  objectType,
  recordId,
  fields,
  canManageFields = false,
  onOpenFieldManager,
  onSaved,
}: CustomFieldsFormSectionProps) {
  const queryClient = useQueryClient();
  const [draft, setDraft] = React.useState<Record<string, DraftFieldValue>>({});
  const [dirty, setDirty] = React.useState(false);

  const valuesQuery = useQuery({
    queryKey: ['crm-record-custom-values', objectType, recordId],
    queryFn: () => getCrmRecordCustomFieldValues(objectType, recordId),
    enabled: recordId > 0 && fields.length > 0,
  });

  React.useEffect(() => {
    if (fields.length === 0) return;
    const items = valuesQuery.data?.items ?? [];
    setDraft(buildInitialDraft(fields, items));
    setDirty(false);
  }, [fields, valuesQuery.data, recordId]);

  const saveMutation = useMutation({
    mutationFn: () => {
      const payloadValues = fields.map((field) => {
        const entry = draft[field.fieldKey];
        if (!entry) {
          return { fieldKey: field.fieldKey };
        }
        if (field.fieldType === 'BOOLEAN') {
          return {
            fieldKey: field.fieldKey,
            boolValue: entry.hasBoolValue ? entry.boolValue : null,
          };
        }
        if (field.fieldType === 'MULTI_SELECT') {
          return {
            fieldKey: field.fieldKey,
            multiValues: entry.multiValues,
          };
        }
        if (field.fieldType === 'USER_REF') {
          return {
            fieldKey: field.fieldKey,
            userRefId: entry.userRefId,
            userRefName: entry.userRefName || null,
          };
        }
        if (field.fieldType === 'NUMBER' || field.fieldType === 'CURRENCY') {
          const trimmed = entry.textValue.trim();
          return {
            fieldKey: field.fieldKey,
            numberValue: trimmed === '' ? null : Number(trimmed),
            textValue: trimmed === '' ? null : trimmed,
          };
        }
        return {
          fieldKey: field.fieldKey,
          textValue: entry.textValue.trim() || null,
        };
      });
      return saveCrmRecordCustomFieldValues(objectType, {
        recordId,
        values: payloadValues,
        partialUpdate: false,
      });
    },
    onSuccess: () => {
      toast({ message: '扩展字段已保存', state: 'success' });
      setDirty(false);
      void queryClient.invalidateQueries({
        queryKey: ['crm-record-custom-values', objectType, recordId],
      });
      void queryClient.invalidateQueries({ queryKey: ['crm-custom-field-matrix'] });
      onSaved?.();
    },
    onError: (err) => {
      toast({ message: getErrorMessage(err, '保存扩展字段失败'), state: 'error' });
    },
  });

  const groupedFields = React.useMemo(() => {
    const groups = new Map<string, CrmCustomFieldDefVO[]>();
    for (const field of fields) {
      const name = field.groupName?.trim() || '扩展信息';
      const bucket = groups.get(name);
      if (bucket) {
        bucket.push(field);
      } else {
        groups.set(name, [field]);
      }
    }
    return Array.from(groups.entries());
  }, [fields]);

  const handleSave = () => {
    for (const field of fields) {
      const entry = draft[field.fieldKey];
      if (!field.requiredFlag) continue;
      const isEmpty =
        !entry ||
        (field.fieldType === 'MULTI_SELECT'
          ? entry.multiValues.length === 0
          : field.fieldType === 'USER_REF'
            ? !entry.userRefId
            : field.fieldType === 'BOOLEAN'
              ? !entry.hasBoolValue
              : entry.textValue.trim() === '');
      if (isEmpty) {
        toast({ message: `请填写必填扩展字段：${field.fieldLabel}`, state: 'warning' });
        return;
      }
    }
    saveMutation.mutate();
  };

  if (fields.length === 0) {
    return (
      <div className="rounded-[10px] border border-dashed border-border bg-slate-50/40 p-4 text-xs dark:bg-muted/20">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-1.5 text-muted-foreground">
            <IconSparkles className="size-3.5 text-primary" stroke={1.8} />
            <span>暂未配置客户扩展字段（支持金额、单选、多选、日期、员工引用等 9 种类型）</span>
          </div>
          {canManageFields && onOpenFieldManager ? (
            <Button size="xs" variant="outline" onClick={onOpenFieldManager}>
              <IconSettings className="size-3.5" stroke={1.75} />
              <span>去配置</span>
            </Button>
          ) : null}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-3 rounded-[10px] border border-border bg-card p-4 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-border pb-2.5">
        <div className="flex items-center gap-2">
          <IconSparkles className="size-4 text-primary" stroke={1.8} />
          <span className="text-[13px] font-semibold text-foreground">扩展属性字段</span>
          <Badge tone="neutral">{fields.length} 项</Badge>
          {dirty ? <Badge tone="warning">有未保存修改</Badge> : null}
        </div>
        <div className="flex items-center gap-1.5">
          {canManageFields && onOpenFieldManager ? (
            <Button type="button" variant="ghost" size="xs" onClick={onOpenFieldManager}>
              <IconSettings className="size-3.5" stroke={1.75} />
              <span>字段配置</span>
            </Button>
          ) : null}
          <Button
            type="button"
            size="xs"
            disabled={!dirty || saveMutation.isPending}
            onClick={handleSave}
          >
            <IconDeviceFloppy className="size-3.5" stroke={1.8} />
            <span>{saveMutation.isPending ? '保存中…' : '保存扩展字段'}</span>
          </Button>
        </div>
      </div>

      {valuesQuery.isLoading ? (
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          {Array.from({ length: Math.min(fields.length, 4) }).map((_, idx) => (
            <Skeleton key={idx} className="h-12 rounded-[6px]" />
          ))}
        </div>
      ) : (
        <div className="space-y-4">
          {groupedFields.map(([groupName, groupFields]) => (
            <div key={groupName} className="space-y-2.5">
              {groupedFields.length > 1 ? (
                <div className="text-[11px] font-semibold tracking-wide text-muted-foreground">
                  {groupName}
                </div>
              ) : null}
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                {groupFields.map((field) => {
                  const entry = draft[field.fieldKey] ?? {
                    textValue: '',
                    boolValue: false,
                    hasBoolValue: false,
                    multiValues: [],
                    userRefId: null,
                    userRefName: '',
                  };

                  const updateEntry = (patch: Partial<DraftFieldValue>) => {
                    setDraft((prev) => ({
                      ...prev,
                      [field.fieldKey]: {
                        ...entry,
                        ...patch,
                      },
                    }));
                    setDirty(true);
                  };

                  const isFullSpan = field.fieldType === 'TEXTAREA';

                  return (
                    <div
                      key={field.fieldId}
                      className={isFullSpan ? 'space-y-1 sm:col-span-2' : 'space-y-1'}
                    >
                      <label className="flex items-center gap-1 font-medium text-foreground">
                        <span>{field.fieldLabel}</span>
                        {field.requiredFlag ? <span className="text-destructive">*</span> : null}
                      </label>

                      {field.fieldType === 'TEXT' ? (
                        <Input
                          value={entry.textValue}
                          placeholder={field.placeholder || `请输入${field.fieldLabel}`}
                          onChange={(e) => updateEntry({ textValue: e.target.value })}
                        />
                      ) : field.fieldType === 'TEXTAREA' ? (
                        <Textarea
                          value={entry.textValue}
                          placeholder={field.placeholder || `请输入${field.fieldLabel}`}
                          className="min-h-16"
                          onChange={(e) => updateEntry({ textValue: e.target.value })}
                        />
                      ) : field.fieldType === 'NUMBER' ? (
                        <Input
                          type="number"
                          value={entry.textValue}
                          placeholder={field.placeholder || '请输入数字'}
                          className="tabular-nums"
                          onChange={(e) => updateEntry({ textValue: e.target.value })}
                        />
                      ) : field.fieldType === 'CURRENCY' ? (
                        <div className="relative">
                          <span className="pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-xs text-muted-foreground">
                            ¥
                          </span>
                          <Input
                            type="number"
                            step="0.01"
                            value={entry.textValue}
                            placeholder={field.placeholder || '0.00'}
                            className="pl-6 tabular-nums"
                            onChange={(e) => updateEntry({ textValue: e.target.value })}
                          />
                        </div>
                      ) : field.fieldType === 'DATE' ? (
                        <Input
                          type="date"
                          value={entry.textValue ? entry.textValue.slice(0, 10) : ''}
                          onChange={(e) => updateEntry({ textValue: e.target.value })}
                        />
                      ) : field.fieldType === 'SELECT' ? (
                        <Select
                          value={entry.textValue || '__EMPTY__'}
                          onValueChange={(val) =>
                            updateEntry({ textValue: !val || val === '__EMPTY__' ? '' : val })
                          }
                        >
                          <SelectTrigger>
                            <SelectValue>
                              {field.options.find((opt) => opt.value === entry.textValue)?.label ||
                                field.placeholder ||
                                '请选择…'}
                            </SelectValue>
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="__EMPTY__">未选择</SelectItem>
                            {field.options.map((opt) => (
                              <SelectItem key={opt.value} value={opt.value}>
                                {opt.label}
                              </SelectItem>
                            ))}
                          </SelectContent>
                        </Select>
                      ) : field.fieldType === 'MULTI_SELECT' ? (
                        <MultiSelect
                          options={field.options.map<MultiSelectOption>((opt) => ({
                            value: opt.value,
                            label: opt.label,
                          }))}
                          value={entry.multiValues}
                          placeholder={field.placeholder || '选择多项…'}
                          onChange={(vals) => updateEntry({ multiValues: vals })}
                        />
                      ) : field.fieldType === 'BOOLEAN' ? (
                        <div className="flex h-8 items-center justify-between rounded-[6px] border border-input bg-card px-2.5">
                          <span className="text-muted-foreground">
                            {!entry.hasBoolValue ? '未设置' : entry.boolValue ? '是' : '否'}
                          </span>
                          <Switch
                            checked={entry.boolValue}
                            onCheckedChange={(checked) =>
                              updateEntry({ boolValue: checked, hasBoolValue: true })
                            }
                          />
                        </div>
                      ) : (
                        <UnifiedOrgPicker
                          mode="user"
                          value={entry.userRefId}
                          selectedLabel={entry.userRefName || undefined}
                          placeholder={field.placeholder || '选择内部员工…'}
                          onChange={(val, items) => {
                            const nextId = typeof val === 'number' ? val : null;
                            const pickedName = items[0]?.name ?? '';
                            updateEntry({
                              userRefId: nextId,
                              userRefName: pickedName,
                              textValue: nextId ? String(nextId) : '',
                            });
                          }}
                        />
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}

import * as React from 'react';
import { IconChevronDown, IconChevronRight } from '@tabler/icons-react';
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs';
import { Separator } from '@/components/ui/separator';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { cn } from '@/lib/utils';
import { resolveFormLinkage } from '@/services/workflow';
import type { FieldPermissionVO, FormItemDef, FormSchemaDsl } from '@/services/workflow/types';
import { FieldControlSwitch } from './FieldControlSwitch';
import {
  applySchemaFormulas,
  evaluateConditionExpr,
  flattenFormItems,
  validateCrossFields,
} from './FormulaEngine';

export interface FormValidationResult {
  valid: boolean;
  fieldErrors: Record<string, string>;
  crossErrors: string[];
}

export function validateFormValues(
  schema: FormSchemaDsl | null | undefined,
  values: Record<string, unknown>,
  fieldPermissions?: Record<string, FieldPermissionVO>,
): FormValidationResult {
  const fieldErrors: Record<string, string> = {};
  if (!schema) return { valid: true, fieldErrors, crossErrors: [] };

  const flat = flattenFormItems(schema.items);
  for (const field of flat) {
    const perm = fieldPermissions?.[field.id];
    const visible = (perm ? perm.visible : !field.hidden) && evaluateConditionExpr(field.visibleExpr, values);
    if (!visible) continue;
    const required = perm ? perm.required : Boolean(field.required);
    const val = values[field.id];

    if (required) {
      const empty =
        val === undefined ||
        val === null ||
        val === '' ||
        (Array.isArray(val) && val.length === 0) ||
        (typeof val === 'object' &&
          !Array.isArray(val) &&
          !Object.values(val as Record<string, unknown>).some((x) => x !== undefined && x !== null && x !== ''));
      if (empty) {
        fieldErrors[field.id] = `请填写「${field.label}」`;
        continue;
      }
    }

    if (val !== undefined && val !== null && val !== '') {
      if (
        (field.type === 'number' || field.type === 'currency' || field.type === 'money') &&
        Number.isFinite(Number(val))
      ) {
        const n = Number(val);
        if (field.min !== undefined && n < field.min) {
          fieldErrors[field.id] = `${field.label}不能小于 ${field.min}`;
        } else if (field.max !== undefined && n > field.max) {
          fieldErrors[field.id] = `${field.label}不能大于 ${field.max}`;
        }
      }
      if (typeof val === 'string') {
        if (field.minLength && val.length < field.minLength) {
          fieldErrors[field.id] = `${field.label}长度不能少于 ${field.minLength} 字`;
        } else if (field.maxLength && val.length > field.maxLength) {
          fieldErrors[field.id] = `${field.label}长度不能超过 ${field.maxLength} 字`;
        }
      }
    }
  }

  const crossRaw = validateCrossFields(schema.crossFieldValidations, values);
  const crossErrors = crossRaw.map((e) => e.message);
  for (const err of crossRaw) {
    for (const fid of err.targetFieldIds) {
      if (!fieldErrors[fid]) fieldErrors[fid] = err.message;
    }
  }

  return {
    valid: Object.keys(fieldErrors).length === 0 && crossErrors.length === 0,
    fieldErrors,
    crossErrors,
  };
}

export interface FormSchemaRendererProps {
  schema?: FormSchemaDsl | null;
  formId?: string;
  definitionId?: string;
  instanceId?: string;
  values: Record<string, unknown>;
  onChange?: (next: Record<string, unknown>) => void;
  fieldPermissions?: Record<string, FieldPermissionVO>;
  readOnly?: boolean;
  fieldErrors?: Record<string, string>;
  crossErrors?: string[];
  onOpenLinkedInstance?: (instanceId: string) => void;
  className?: string;
}

const SPAN_CLASS: Record<number, string> = {
  6: 'col-span-12 md:col-span-3',
  8: 'col-span-12 md:col-span-4',
  12: 'col-span-12 md:col-span-6',
  16: 'col-span-12 md:col-span-8',
  18: 'col-span-12 md:col-span-9',
  24: 'col-span-12',
};

function getColSpanClass(span?: number): string {
  if (!span || span >= 24) return 'col-span-12';
  return SPAN_CLASS[span] ?? (span <= 8 ? 'col-span-12 md:col-span-4' : span <= 12 ? 'col-span-12 md:col-span-6' : 'col-span-12');
}

export function FormSchemaRenderer({
  schema,
  formId,
  definitionId,
  instanceId,
  values,
  onChange,
  fieldPermissions,
  readOnly = false,
  fieldErrors = {},
  crossErrors = [],
  onOpenLinkedInstance,
  className,
}: FormSchemaRendererProps) {
  const [collapsedSections, setCollapsedSections] = React.useState<Record<string, boolean>>({});
  const effectiveValues = React.useMemo(() => applySchemaFormulas(schema, values), [schema, values]);

  const handleFieldChange = React.useCallback(
    async (field: FormItemDef, nextVal: unknown) => {
      if (!onChange) return;
      let merged: Record<string, unknown> = { ...values, [field.id]: nextVal };
      merged = applySchemaFormulas(schema, merged);
      onChange(merged);

      // 数据联动自动回填
      if (field.dataLinkage && field.dataLinkage.length > 0 && nextVal !== undefined && nextVal !== null && nextVal !== '') {
        const sourceType =
          field.type === 'user-picker'
            ? 'USER'
            : field.type === 'dept-picker'
              ? 'DEPT'
              : field.type === 'linked-process'
                ? 'LINKED_PROCESS'
                : 'DICT';
        try {
          const res = await resolveFormLinkage({
            sourceType,
            sourceValue: String(nextVal),
            requestedProps: field.dataLinkage.map((l) => l.sourceProp),
          });
          if (res?.resolvedValues) {
            const linkedNext: Record<string, unknown> = { ...merged };
            let updated = false;
            for (const rule of field.dataLinkage) {
              if (rule.sourceProp in res.resolvedValues) {
                linkedNext[rule.targetFieldId] = res.resolvedValues[rule.sourceProp];
                updated = true;
              }
            }
            if (updated) {
              onChange(applySchemaFormulas(schema, linkedNext));
            }
          }
        } catch {
          // linkage fallback silently ignored
        }
      }
    },
    [onChange, schema, values],
  );

  if (!schema || !Array.isArray(schema.items) || schema.items.length === 0) {
    return (
      <div className={cn('rounded-[10px] border border-dashed border-border py-8 text-center text-xs text-muted-foreground', className)}>
        该流程未配置扩展表单字段
      </div>
    );
  }

  const renderItem = (item: FormItemDef): React.ReactNode => {
    if (!evaluateConditionExpr(item.visibleExpr, effectiveValues)) return null;

    if (item.type === 'divider') {
      return (
        <div key={item.id} className="col-span-12 py-1">
          <div className="flex items-center gap-2">
            {item.label ? <span className="shrink-0 text-xs font-medium text-muted-foreground">{item.label}</span> : null}
            <Separator className="flex-1" />
          </div>
          {item.helpText ? <p className="mt-1 text-xs text-muted-foreground">{item.helpText}</p> : null}
        </div>
      );
    }

    if (item.type === 'section' || item.type === 'collapse') {
      const isCollapsed = Boolean(collapsedSections[item.id]);
      const canCollapse = item.type === 'collapse' || Boolean(item.collapsible);
      return (
        <div key={item.id} className="col-span-12 rounded-[12px] border border-border bg-card">
          <div
            role={canCollapse ? 'button' : undefined}
            tabIndex={canCollapse ? 0 : undefined}
            onClick={() => canCollapse && setCollapsedSections((p) => ({ ...p, [item.id]: !p[item.id] }))}
            onKeyDown={(e) => {
              if (canCollapse && (e.key === 'Enter' || e.key === ' ')) {
                e.preventDefault();
                setCollapsedSections((p) => ({ ...p, [item.id]: !p[item.id] }));
              }
            }}
            className={cn(
              'flex items-center justify-between border-b border-border/70 px-4 py-2.5',
              canCollapse && 'cursor-pointer hover:bg-muted/35',
            )}
          >
            <div>
              <div className="text-[13px] font-semibold text-foreground">{item.label || '分组区域'}</div>
              {item.helpText ? <div className="text-[11px] text-muted-foreground">{item.helpText}</div> : null}
            </div>
            {canCollapse ? (
              isCollapsed ? (
                <IconChevronRight className="size-4 text-muted-foreground" />
              ) : (
                <IconChevronDown className="size-4 text-muted-foreground" />
              )
            ) : null}
          </div>
          {!isCollapsed ? (
            <div className="grid grid-cols-12 gap-3.5 p-4">
              {(item.children ?? []).map((child) => renderItem(child))}
            </div>
          ) : null}
        </div>
      );
    }

    if (item.type === 'tabs') {
      const panes = item.panes ?? [];
      if (panes.length === 0) return null;
      return (
        <div key={item.id} className="col-span-12 rounded-[12px] border border-border bg-card p-3.5">
          <Tabs defaultValue={panes[0].id}>
            <TabsList variant="tray" className="mb-3">
              {panes.map((pane) => (
                <TabsTrigger key={pane.id} value={pane.id} className="text-xs">
                  {pane.title}
                </TabsTrigger>
              ))}
            </TabsList>
            {panes.map((pane) => (
              <TabsContent key={pane.id} value={pane.id}>
                <div className="grid grid-cols-12 gap-3.5">
                  {(pane.children ?? []).map((child) => renderItem(child))}
                </div>
              </TabsContent>
            ))}
          </Tabs>
        </div>
      );
    }

    const perm = fieldPermissions?.[item.id];
    const visible = perm ? perm.visible : !item.hidden;
    if (!visible) return null;

    const editable = !readOnly && (perm ? perm.editable : !item.readonly);
    const required = perm ? perm.required : Boolean(item.required);
    const isDisabled = !editable || Boolean(item.disabled) || (item.disabledExpr ? evaluateConditionExpr(item.disabledExpr, effectiveValues) : false);
    const errMsg = fieldErrors[item.id];

    return (
      <div key={item.id} className={cn(getColSpanClass(item.span), 'space-y-1.5')}>
        <label className="flex items-center gap-1 text-xs font-medium text-foreground">
          <span>{item.label}</span>
          {required && editable ? <span className="text-destructive">*</span> : null}
        </label>
        <FieldControlSwitch
          field={item}
          formId={formId}
          definitionId={definitionId}
          instanceId={instanceId}
          value={effectiveValues[item.id] ?? item.defaultValue}
          allValues={effectiveValues}
          disabled={isDisabled}
          readOnly={!editable}
          onOpenLinkedInstance={onOpenLinkedInstance}
          onChange={(nextVal) => void handleFieldChange(item, nextVal)}
        />
        {errMsg ? (
          <p className="text-[11px] text-destructive">{errMsg}</p>
        ) : item.helpText ? (
          <p className="text-[11px] text-muted-foreground">{item.helpText}</p>
        ) : null}
      </div>
    );
  };

  return (
    <div className={cn('space-y-3', className)}>
      {crossErrors.length > 0 ? (
        <Alert variant="error">
          <AlertDescription>{crossErrors.join('；')}</AlertDescription>
        </Alert>
      ) : null}
      <div className="grid grid-cols-12 gap-3.5">{schema.items.map((item) => renderItem(item))}</div>
    </div>
  );
}

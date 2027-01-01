import * as React from 'react';
import DOMPurify from 'dompurify';
import { useQuery } from '@tanstack/react-query';
import {
  IconCalendarStats,
  IconLink,
  IconLock,
  IconMapPin,
  IconQrcode,
  IconSignature,
} from '@tabler/icons-react';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { MultiSelect } from '@/components/ui/multi-select';
import { RadioGroup } from '@/components/ui/radio-group';
import { Checkbox } from '@/components/ui/checkbox';
import { Switch } from '@/components/ui/switch';
import { RatingClean } from '@/components/ui/rating-clean';
import { Slider } from '@/components/ui/slider';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { MagneticDropzone } from '@/components/ui/magnetic-dropzone';
import { AttachmentList, type AttachmentItem } from '@/components/ui/attachment';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import { BusinessEntityPicker, type BusinessEntityType } from '@/components/patterns/entity-picker/BusinessEntityPicker';
import { toast } from '@/components/ui/toast';
import {
  calcFormDuration,
  getFormFileDownloadUrl,
  getFormReferences,
  uploadFormFile,
} from '@/services/workflow';
import type { FormItemDef, FormOptionItem, ReferenceOptionVO } from '@/services/workflow/types';
import { numberToChineseCurrency } from './workflowFormatters';
import { SubTableField } from './SubTableField';
import { SignaturePadModal } from './SignaturePadModal';

export interface FieldControlSwitchProps {
  field: FormItemDef;
  formId?: string;
  definitionId?: string;
  instanceId?: string;
  value: unknown;
  allValues: Record<string, unknown>;
  onChange: (next: unknown) => void;
  disabled?: boolean;
  readOnly?: boolean;
  onOpenLinkedInstance?: (instanceId: string) => void;
}

const VALID_ENTITY_TYPES = new Set<BusinessEntityType>([
  'customer', 'contact', 'contract', 'project', 'budget', 'payment', 'trip', 'invoice', 'supplier', 'product',
]);

function normalizeEntityType(raw?: string): BusinessEntityType {
  const lower = (raw ?? 'customer').toLowerCase() as BusinessEntityType;
  return VALID_ENTITY_TYPES.has(lower) ? lower : 'customer';
}

function normalizeAttachments(value: unknown): AttachmentItem[] {
  if (!Array.isArray(value)) return [];
  return value
    .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
    .map((item, idx) => {
      const id = String(item.fileId ?? item.id ?? idx);
      const url = typeof item.url === 'string' ? item.url : getFormFileDownloadUrl(id);
      return {
        id,
        fileName: String(item.fileName ?? item.name ?? `附件_${idx + 1}`),
        size: typeof item.size === 'number' ? item.size : undefined,
        extension: typeof item.extension === 'string' ? item.extension : undefined,
        previewUrl: url,
        downloadUrl: url,
      };
    });
}

export function FieldControlSwitch({
  field,
  formId,
  definitionId,
  instanceId,
  value,
  allValues,
  onChange,
  disabled = false,
  readOnly = false,
  onOpenLinkedInstance,
}: FieldControlSwitchProps) {
  const isLocked = disabled || readOnly || Boolean(field.readonly) || Boolean(field.disabled);
  const [sigOpen, setSigOpen] = React.useState(false);
  const [uploading, setUploading] = React.useState(false);

  const needDict = field.dataSource?.mode === 'DICT' && Boolean(field.dataSource.dictType);
  const needRegion = field.type === 'region-cascader';
  const needPost = field.type === 'post-picker';
  const needLinked = field.type === 'linked-process';

  const refType = needRegion
    ? 'REGION'
    : needPost
      ? 'POST'
      : needLinked
        ? 'LINKED_PROCESS'
        : needDict
          ? 'DICT'
          : '';

  const refQuery = useQuery({
    queryKey: [
      'workflow',
      'form-ref',
      refType,
      field.dataSource?.dictType,
      (field.targetProcessKeys ?? []).join(','),
    ],
    queryFn: () =>
      getFormReferences(refType, {
        dictType: field.dataSource?.dictType,
        processKeys: field.targetProcessKeys?.join(','),
      }),
    enabled: Boolean(refType),
    staleTime: 60_000,
  });

  const resolvedOptions = React.useMemo<FormOptionItem[]>(() => {
    const base: FormOptionItem[] =
      refType && refQuery.data
        ? refQuery.data.map((r: ReferenceOptionVO) => ({
            value: r.value,
            label: r.label,
            children: r.children?.map((c) => ({
              value: c.value,
              label: c.label,
              children: c.children?.map((g) => ({ value: g.value, label: g.label })),
            })),
          }))
        : (field.options ?? []);

    if (field.parentFieldId) {
      const parentVal = String(allValues[field.parentFieldId] ?? '');
      if (!parentVal) return base;
      const filtered = base.filter((o) => !o.parentValue || o.parentValue === parentVal);
      return filtered.length > 0 ? filtered : base;
    }
    return base;
  }, [allValues, field.options, field.parentFieldId, refQuery.data, refType]);

  switch (field.type) {
    case 'textarea':
      return (
        <Textarea
          rows={3}
          value={String(value ?? '')}
          disabled={isLocked}
          placeholder={field.placeholder || `请输入${field.label}`}
          onChange={(e) => onChange(e.target.value)}
        />
      );

    case 'richtext':
      if (isLocked) {
        const safeHtml = DOMPurify.sanitize(String(value ?? ''));
        return (
          <div
            className="min-h-[72px] rounded-[8px] border border-border bg-muted/25 px-3 py-2 text-[13px] leading-relaxed"
            dangerouslySetInnerHTML={{ __html: safeHtml || '<span class="text-muted-foreground">-</span>' }}
          />
        );
      }
      return (
        <Textarea
          rows={4}
          value={String(value ?? '')}
          placeholder={field.placeholder || `请输入${field.label}（支持基础 HTML 富文本，渲染自动安全过滤）`}
          onChange={(e) => onChange(e.target.value)}
        />
      );

    case 'number':
      return (
        <Input
          type="number"
          min={field.min}
          max={field.max}
          value={value === undefined || value === null ? '' : String(value)}
          disabled={isLocked}
          placeholder={field.placeholder || `请输入${field.label}`}
          className="font-mono"
          onChange={(e) => onChange(e.target.value === '' ? undefined : Number(e.target.value))}
        />
      );

    case 'money':
    case 'currency': {
      const upper = field.showChineseUpper !== false ? numberToChineseCurrency(value as number | string) : '';
      return (
        <div className="space-y-1">
          <div className="relative">
            <span className="pointer-events-none absolute left-3 top-2 font-mono text-xs text-muted-foreground">¥</span>
            <Input
              type="number"
              step="0.01"
              min={field.min}
              max={field.max}
              value={value === undefined || value === null ? '' : String(value)}
              disabled={isLocked}
              placeholder={field.placeholder || '0.00'}
              className="pl-7 font-mono"
              onChange={(e) => onChange(e.target.value === '' ? undefined : Number(e.target.value))}
            />
          </div>
          {upper ? <div className="text-[11px] text-muted-foreground">大写：{upper}</div> : null}
        </div>
      );
    }

    case 'phone':
    case 'email':
    case 'url':
    case 'password':
      return (
        <Input
          type={field.type === 'phone' ? 'tel' : field.type}
          value={String(value ?? '')}
          disabled={isLocked}
          placeholder={field.placeholder || `请输入${field.label}`}
          onChange={(e) => onChange(e.target.value)}
        />
      );

    case 'serial-no':
      return (
        <div className="flex h-8 items-center justify-between rounded-[8px] border border-dashed border-border bg-muted/35 px-3 font-mono text-xs text-muted-foreground">
          <span>{value ? String(value) : `${field.serialRule?.prefix ?? 'WF-'}提交时自动原子生成`}</span>
          <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
            自动流水号
          </Badge>
        </div>
      );

    case 'select':
    case 'post-picker':
      return (
        <Select
          value={String(value ?? '')}
          disabled={isLocked}
          onValueChange={(v) => onChange(v)}
        >
          <SelectTrigger>
            <SelectValue placeholder={field.placeholder || `请选择${field.label}`} />
          </SelectTrigger>
          <SelectContent>
            {resolvedOptions.map((opt) => (
              <SelectItem key={opt.value} value={opt.value}>
                {opt.label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      );

    case 'multi-select':
      return (
        <MultiSelect
          options={resolvedOptions.map((o) => ({ value: o.value, label: o.label }))}
          value={Array.isArray(value) ? value.map(String) : []}
          disabled={isLocked}
          placeholder={field.placeholder || `请选择${field.label}`}
          onChange={(vals) => onChange(vals)}
        />
      );

    case 'radio':
      return (
        <RadioGroup
          options={resolvedOptions.map((o) => ({ value: o.value, label: o.label }))}
          value={String(value ?? '')}
          disabled={isLocked}
          onChange={(v) => onChange(v)}
        />
      );

    case 'checkbox': {
      const selected = new Set(Array.isArray(value) ? value.map(String) : []);
      return (
        <div className="flex flex-wrap items-center gap-3 py-1">
          {resolvedOptions.map((opt) => {
            const checked = selected.has(opt.value);
            return (
              <label key={opt.value} className="inline-flex cursor-pointer items-center gap-1.5 text-[13px]">
                <Checkbox
                  checked={checked}
                  disabled={isLocked}
                  onCheckedChange={(c) => {
                    const next = new Set(selected);
                    if (c) next.add(opt.value);
                    else next.delete(opt.value);
                    onChange(Array.from(next));
                  }}
                />
                <span>{opt.label}</span>
              </label>
            );
          })}
        </div>
      );
    }

    case 'switch':
      return (
        <div className="flex items-center gap-2 py-1">
          <Switch checked={Boolean(value)} disabled={isLocked} onCheckedChange={(c) => onChange(c)} />
          <span className="text-xs text-muted-foreground">{value ? '已开启' : '未开启'}</span>
        </div>
      );

    case 'date':
    case 'datetime':
    case 'time':
      return (
        <Input
          type={field.type === 'datetime' ? 'datetime-local' : field.type}
          value={String(value ?? '')}
          disabled={isLocked}
          onChange={(e) => onChange(e.target.value)}
        />
      );

    case 'date-range': {
      const range = (value && typeof value === 'object' ? value : {}) as { start?: string; end?: string };
      return (
        <div className="grid grid-cols-2 gap-2">
          <Input
            type="date"
            value={range.start ?? ''}
            disabled={isLocked}
            onChange={(e) => onChange({ ...range, start: e.target.value })}
          />
          <Input
            type="date"
            value={range.end ?? ''}
            disabled={isLocked}
            onChange={(e) => onChange({ ...range, end: e.target.value })}
          />
        </div>
      );
    }

    case 'date-range-duration':
      return (
        <DateRangeDurationControl
          field={field}
          value={value}
          disabled={isLocked}
          onChange={onChange}
        />
      );

    case 'region-cascader':
    case 'cascader':
      return (
        <CascaderControl
          options={resolvedOptions}
          value={Array.isArray(value) ? value.map(String) : []}
          disabled={isLocked}
          onChange={(vals) => onChange(vals)}
        />
      );

    case 'rating':
      return (
        <RatingClean
          value={Number(value ?? 0)}
          max={field.max ?? 5}
          disabled={isLocked}
          onChange={(v) => onChange(v)}
        />
      );

    case 'slider':
      return (
        <Slider
          value={Number(value ?? field.min ?? 0)}
          min={field.min ?? 0}
          max={field.max ?? 100}
          disabled={isLocked}
          onChange={(v) => onChange(v)}
        />
      );

    case 'user':
    case 'user-picker':
      return (
        <UnifiedOrgPicker
          mode="user"
          multiple={false}
          value={typeof value === 'number' ? value : value ? Number(value) : undefined}
          disabled={isLocked}
          placeholder={field.placeholder || '选择人员…'}
          onChange={(v) => onChange(v)}
        />
      );

    case 'user-multi-picker':
      return (
        <UnifiedOrgPicker
          mode="user"
          multiple
          value={Array.isArray(value) ? value.map(Number).filter(Number.isFinite) : []}
          disabled={isLocked}
          placeholder={field.placeholder || '选择多名人员…'}
          onChange={(v) => onChange(v ?? [])}
        />
      );

    case 'dept':
    case 'dept-picker':
      return (
        <UnifiedOrgPicker
          mode="dept"
          multiple={false}
          value={typeof value === 'number' ? value : value ? Number(value) : undefined}
          disabled={isLocked}
          placeholder={field.placeholder || '选择部门…'}
          onChange={(v) => onChange(v)}
        />
      );

    case 'dept-multi-picker':
      return (
        <UnifiedOrgPicker
          mode="dept"
          multiple
          value={Array.isArray(value) ? value.map(Number).filter(Number.isFinite) : []}
          disabled={isLocked}
          placeholder={field.placeholder || '选择多个部门…'}
          onChange={(v) => onChange(v ?? [])}
        />
      );

    case 'entity-picker':
      return (
        <BusinessEntityPicker
          entityType={normalizeEntityType(field.dataSource?.entityType)}
          value={typeof value === 'number' ? value : value ? Number(value) : undefined}
          disabled={isLocked}
          placeholder={field.placeholder}
          onChange={(id) => onChange(id)}
        />
      );

    case 'linked-process': {
      const options = refQuery.data ?? [];
      const currentVal = String(value ?? '');
      const selectedOpt = options.find((o) => o.value === currentVal);
      return (
        <div className="space-y-2">
          <Select value={currentVal} disabled={isLocked} onValueChange={(v) => onChange(v)}>
            <SelectTrigger>
              <SelectValue placeholder={field.placeholder || '选择关联的已通过审批单…'} />
            </SelectTrigger>
            <SelectContent>
              {options.length === 0 ? (
                <SelectItem value="__NONE__" disabled>
                  暂无可关联审批单
                </SelectItem>
              ) : (
                options.map((opt) => (
                  <SelectItem
                    key={opt.value}
                    value={opt.value}
                    disabled={Boolean(field.exclusiveLock && opt.exclusiveLocked && opt.value !== currentVal)}
                  >
                    <span className="flex items-center gap-1.5">
                      <span>{opt.label}</span>
                      {opt.exclusiveLocked ? <span className="text-[11px] text-amber-600">(已被独占关联)</span> : null}
                    </span>
                  </SelectItem>
                ))
              )}
            </SelectContent>
          </Select>
          {currentVal ? (
            <div className="flex items-center justify-between gap-2 rounded-[8px] border border-border bg-muted/25 px-3 py-2 text-xs">
              <div className="flex min-w-0 items-center gap-2">
                <IconLink className="size-3.5 shrink-0 text-primary" />
                <span className="truncate font-medium text-foreground">
                  {selectedOpt?.label ?? `关联实例 ${currentVal}`}
                </span>
                {field.exclusiveLock ? (
                  <Badge tone="neutral" className="h-4 gap-0.5 px-1.5 text-[10px]">
                    <IconLock className="size-2.5" />
                    独占防重
                  </Badge>
                ) : null}
              </div>
              {onOpenLinkedInstance ? (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  className="h-6 px-2 text-[11px] text-primary"
                  onClick={() => onOpenLinkedInstance(currentVal)}
                >
                  查看原单
                </Button>
              ) : null}
            </div>
          ) : null}
        </div>
      );
    }

    case 'upload-file':
    case 'upload-image':
    case 'file-upload':
    case 'image-upload': {
      const isImageUpload = field.type === 'image-upload' || field.type === 'upload-image';
      const files = normalizeAttachments(value);
      const accept = isImageUpload
        ? 'image/*'
        : field.acceptExts?.length
          ? field.acceptExts.map((e) => (e.startsWith('.') ? e : `.${e}`)).join(',')
          : undefined;
      return (
        <div className="space-y-2.5">
          {!isLocked ? (
            <MagneticDropzone
              accept={accept}
              maxSizeMb={field.maxSizeMb ?? 20}
              loading={uploading}
              title={isImageUpload ? '拖拽或点击上传图片' : '拖拽或点击上传附件'}
              onFilesSelected={async (selectedFiles) => {
                const maxCount = field.maxCount ?? 10;
                if (files.length + selectedFiles.length > maxCount) {
                  toast.warning(`最多上传 ${maxCount} 个文件`);
                  return;
                }
                setUploading(true);
                try {
                  const uploaded = [];
                  for (const file of selectedFiles) {
                    const meta = await uploadFormFile(file, {
                      definitionId,
                      instanceId,
                      fieldPath: field.id,
                    });
                    uploaded.push(meta);
                  }
                  const rawExisting = Array.isArray(value) ? value : [];
                  onChange([...rawExisting, ...uploaded]);
                  toast.success(`已上传 ${uploaded.length} 个文件`);
                } catch {
                  toast.error('文件上传失败');
                } finally {
                  setUploading(false);
                }
              }}
            />
          ) : null}
          {files.length > 0 ? (
            <AttachmentList
              items={files}
              readOnly={isLocked}
              onRemove={(item) => {
                const rawExisting = Array.isArray(value) ? (value as Array<Record<string, unknown>>) : [];
                onChange(rawExisting.filter((f) => String(f.fileId ?? f.id) !== item.id));
              }}
            />
          ) : null}
        </div>
      );
    }

    case 'signature': {
      const sigFileId = typeof value === 'string' ? value : '';
      return (
        <div className="flex flex-wrap items-center gap-3">
          {sigFileId ? (
            <div className="flex items-center gap-2 rounded-[8px] border border-border bg-white px-3 py-1.5">
              <img
                src={getFormFileDownloadUrl(sigFileId)}
                alt="电子签名"
                className="h-9 max-w-[160px] object-contain"
              />
            </div>
          ) : null}
          {!isLocked ? (
            <Button type="button" variant="outline" size="sm" onClick={() => setSigOpen(true)}>
              <IconSignature className="mr-1.5 size-3.5" />
              {sigFileId ? '重新签名' : '点击手写签名'}
            </Button>
          ) : !sigFileId ? (
            <span className="text-xs text-muted-foreground">尚未签署</span>
          ) : null}
          <SignaturePadModal
            open={sigOpen}
            onOpenChange={setSigOpen}
            allowReuseLast={field.allowReuseLast !== false}
            onConfirm={(sig) => onChange(sig.fileId)}
          />
        </div>
      );
    }

    case 'location':
      return (
        <div className="flex items-center gap-2">
          <Input
            value={String(value ?? '')}
            disabled={isLocked}
            placeholder={field.placeholder || '输入或获取当前位置坐标…'}
            onChange={(e) => onChange(e.target.value)}
          />
          {!isLocked ? (
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="shrink-0"
              onClick={() => {
                if (!navigator.geolocation) {
                  toast.warning('当前浏览器不支持地理定位，请手动填写地址');
                  return;
                }
                navigator.geolocation.getCurrentPosition(
                  (pos) => {
                    onChange(`${pos.coords.latitude.toFixed(6)}, ${pos.coords.longitude.toFixed(6)}`);
                    toast.success('已获取当前位置坐标');
                  },
                  () => toast.warning('定位权限被拒绝，请手动填写地址'),
                );
              }}
            >
              <IconMapPin className="mr-1 size-3.5" />
              定位
            </Button>
          ) : null}
        </div>
      );

    case 'scan-code':
      return (
        <div className="flex items-center gap-2">
          <Input
            value={String(value ?? '')}
            disabled={isLocked}
            placeholder={field.placeholder || '扫描或输入资产码 / 发票码…'}
            className="font-mono"
            onChange={(e) => onChange(e.target.value)}
          />
          <Badge tone="neutral" className="h-8 shrink-0 gap-1 px-2 text-xs">
            <IconQrcode className="size-3.5" />
            扫码录入
          </Badge>
        </div>
      );

    case 'sub-table':
      return (
        <SubTableField
          field={field}
          formId={formId}
          value={Array.isArray(value) ? (value as Array<Record<string, unknown>>) : []}
          onChange={(rows) => onChange(rows)}
          disabled={disabled}
          readOnly={isLocked}
        />
      );

    case 'formula': {
      const numericFormulaVal =
        value !== undefined && value !== null && value !== '' ? Number(value) : 0;
      const upper =
        field.showChineseUpper && Number.isFinite(numericFormulaVal) && numericFormulaVal > 0
          ? numberToChineseCurrency(numericFormulaVal)
          : '';
      return (
        <div className="space-y-1">
          <div className="flex h-8 items-center justify-between rounded-[8px] border border-border bg-muted/35 px-3 font-mono text-[13px] font-semibold text-foreground">
            <span>
              {Number.isFinite(numericFormulaVal)
                ? numericFormulaVal.toLocaleString('zh-CN', { maximumFractionDigits: field.precision ?? 2 })
                : '0'}
            </span>
            <span className="text-[10px] font-normal text-muted-foreground">公式自动计算</span>
          </div>
          {upper ? (
            <div className="text-[11px] text-muted-foreground">大写：{upper}</div>
          ) : null}
        </div>
      );
    }

    default:
      return (
        <Input
          value={String(value ?? '')}
          disabled={isLocked}
          placeholder={field.placeholder || `请输入${field.label}`}
          onChange={(e) => onChange(e.target.value)}
        />
      );
  }
}

function DateRangeDurationControl({
  field,
  value,
  disabled,
  onChange,
}: {
  field: FormItemDef;
  value: unknown;
  disabled: boolean;
  onChange: (next: unknown) => void;
}) {
  const obj = (value && typeof value === 'object' ? value : {}) as {
    start?: string;
    end?: string;
    days?: number;
    hours?: number;
    holidaySkippedCount?: number;
  };
  const [calculating, setCalculating] = React.useState(false);

  const updateBoundary = async (nextStart: string, nextEnd: string) => {
    const base = { ...obj, start: nextStart, end: nextEnd };
    onChange(base);
    if (!nextStart || !nextEnd) return;
    setCalculating(true);
    try {
      const res = await calcFormDuration({
        startTime: nextStart,
        endTime: nextEnd,
        granularity: field.granularity ?? 'HALF_DAY',
        useHolidayCalendar: field.useHolidayCalendar !== false,
      });
      onChange({
        ...base,
        days: res.days,
        hours: res.hours,
        holidaySkippedCount: res.holidaySkippedCount,
      });
    } catch {
      // keep raw range
    } finally {
      setCalculating(false);
    }
  };

  return (
    <div className="space-y-2 rounded-[10px] border border-border bg-muted/20 p-2.5">
      <div className="grid grid-cols-2 gap-2">
        <Input
          type={field.granularity === 'HOUR' ? 'datetime-local' : 'date'}
          value={obj.start ?? ''}
          disabled={disabled}
          onChange={(e) => void updateBoundary(e.target.value, obj.end ?? '')}
        />
        <Input
          type={field.granularity === 'HOUR' ? 'datetime-local' : 'date'}
          value={obj.end ?? ''}
          disabled={disabled}
          onChange={(e) => void updateBoundary(obj.start ?? '', e.target.value)}
        />
      </div>
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
        <span className="inline-flex items-center gap-1.5 text-muted-foreground">
          <IconCalendarStats className="size-3.5 text-primary" />
          {calculating
            ? '正在按企业工作日历核算时长…'
            : obj.days !== undefined
              ? `有效时长：${obj.days} 天（${obj.hours ?? 0} 小时）`
              : '选择起止时间自动扣除周末与法定节假日'}
        </span>
        {obj.holidaySkippedCount && obj.holidaySkippedCount > 0 ? (
          <Badge tone="neutral" className="h-5 px-1.5 text-[10px]">
            已自动跳过 {obj.holidaySkippedCount} 天节假日
          </Badge>
        ) : null}
      </div>
    </div>
  );
}

function CascaderControl({
  options,
  value,
  disabled,
  onChange,
}: {
  options: FormOptionItem[];
  value: string[];
  disabled: boolean;
  onChange: (next: string[]) => void;
}) {
  const l1 = value[0] ?? '';
  const l2 = value[1] ?? '';
  const l3 = value[2] ?? '';

  const node1 = options.find((o) => o.value === l1);
  const children1 = node1?.children ?? [];
  const node2 = children1.find((o) => o.value === l2);
  const children2 = node2?.children ?? [];

  return (
    <div className="grid gap-2 sm:grid-cols-3">
      <Select
        value={l1}
        disabled={disabled}
        onValueChange={(v) => onChange([v])}
      >
        <SelectTrigger>
          <SelectValue placeholder="一级选择" />
        </SelectTrigger>
        <SelectContent>
          {options.map((o) => (
            <SelectItem key={o.value} value={o.value}>
              {o.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>

      <Select
        value={l2}
        disabled={disabled || children1.length === 0}
        onValueChange={(v) => onChange([l1, v])}
      >
        <SelectTrigger>
          <SelectValue placeholder="二级选择" />
        </SelectTrigger>
        <SelectContent>
          {children1.map((o) => (
            <SelectItem key={o.value} value={o.value}>
              {o.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>

      <Select
        value={l3}
        disabled={disabled || children2.length === 0}
        onValueChange={(v) => onChange([l1, l2, v])}
      >
        <SelectTrigger>
          <SelectValue placeholder="三级选择" />
        </SelectTrigger>
        <SelectContent>
          {children2.map((o) => (
            <SelectItem key={o.value} value={o.value}>
              {o.label}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
    </div>
  );
}

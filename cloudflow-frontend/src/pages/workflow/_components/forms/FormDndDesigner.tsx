import * as React from 'react';
import {
  DndContext,
  PointerSensor,
  useDraggable,
  useDroppable,
  useSensor,
  useSensors,
  type DragEndEvent,
} from '@dnd-kit/core';
import {
  SortableContext,
  arrayMove,
  rectSortingStrategy,
  useSortable,
} from '@dnd-kit/sortable';
import { CSS } from '@dnd-kit/utilities';
import {
  IconArrowBackUp,
  IconArrowForwardUp,
  IconArrowLeft,
  IconCheck,
  IconCode,
  IconCopy,
  IconDeviceDesktop,
  IconDeviceFloppy,
  IconDeviceMobile,
  IconGripVertical,
  IconLoader2,
  IconPlus,
  IconShieldCheck,
  IconTrash,
} from '@tabler/icons-react';
import { Menubar, MenubarButton, MenubarGroup, MenubarSeparator } from '@/components/ui/menubar';
import { ResizableSplit } from '@/components/ui/resizable';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from '@/components/ui/accordion';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { Switch } from '@/components/ui/switch';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Dialog, DialogContent, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { CodeBlockClean } from '@/components/ui/code-block-clean';
import { toast } from '@/components/ui/toast';
import {
  FormSchemaRenderer,
  flattenFormItems,
  validateFormValues,
} from '@/components/patterns/workflow';
import type {
  CrossFieldValidation,
  FormFieldType,
  FormItemDef,
  FormSchemaDsl,
  MaskRule,
} from '@/services/workflow/types';
import { cn } from '@/lib/utils';
import {
  FORM_PALETTE_42,
  PALETTE_GROUPS,
  createFormItem,
  deleteItemInTree,
  findItemInTree,
  insertItemIntoContainer,
  updateItemInTree,
} from './formPalette';

type CanvasView = 'DESIGN' | 'DESKTOP_PREVIEW' | 'MOBILE_PREVIEW' | 'JSON';

export interface FormDndDesignerProps {
  formId?: string;
  formName: string;
  formKey: string;
  schema: FormSchemaDsl;
  saving?: boolean;
  onBack: () => void;
  onSave: (payload: { formName: string; formKey: string; schema: FormSchemaDsl; changeLog: string }) => void;
}

const SPAN_CLASS_DESIGN: Record<number, string> = {
  6: 'col-span-3',
  8: 'col-span-4',
  12: 'col-span-6',
  24: 'col-span-12',
};

function PaletteDraggableItem({
  type,
  label,
  onClickAdd,
}: {
  type: FormFieldType;
  label: string;
  onClickAdd: (t: FormFieldType) => void;
}) {
  const { attributes, listeners, setNodeRef, isDragging } = useDraggable({
    id: `palette::${type}`,
    data: { fromPalette: true, type },
  });
  return (
    <button
      ref={setNodeRef}
      type="button"
      onClick={() => onClickAdd(type)}
      {...listeners}
      {...attributes}
      className={cn(
        'flex items-center gap-1.5 rounded-[8px] border border-border bg-card px-2 py-1.5 text-left text-[11.5px] font-medium text-foreground transition-colors hover:border-primary/40 hover:bg-muted/40',
        isDragging && 'opacity-50',
      )}
    >
      <IconGripVertical className="size-3 shrink-0 text-muted-foreground/60" />
      <span className="truncate">{label}</span>
    </button>
  );
}

function DroppableContainerZone({
  dropId,
  label,
  children,
}: {
  dropId: string;
  label: string;
  children: React.ReactNode;
}) {
  const { isOver, setNodeRef } = useDroppable({ id: dropId });
  return (
    <div
      ref={setNodeRef}
      className={cn(
        'min-h-[76px] rounded-[10px] border border-dashed p-3 transition-colors',
        isOver ? 'border-primary bg-primary/5' : 'border-border/80 bg-muted/15',
      )}
    >
      <div className="mb-2 text-[10px] font-medium text-muted-foreground">{label}</div>
      <div className="grid grid-cols-12 gap-2.5">{children}</div>
    </div>
  );
}

function SortableDesignCard({
  item,
  selectedId,
  onSelect,
  onDuplicate,
  onDelete,
  onSpanChange,
  renderChildren,
}: {
  item: FormItemDef;
  selectedId: string | null;
  onSelect: (id: string) => void;
  onDuplicate: (item: FormItemDef) => void;
  onDelete: (id: string) => void;
  onSpanChange: (id: string, span: number) => void;
  renderChildren: (items: FormItemDef[], dropId: string, label: string) => React.ReactNode;
}) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({ id: item.id });
  const style: React.CSSProperties = {
    transform: CSS.Transform.toString(transform),
    transition,
  };
  const selected = selectedId === item.id;
  const spanCls = SPAN_CLASS_DESIGN[item.span ?? 12] ?? 'col-span-12';

  return (
    <div
      ref={setNodeRef}
      style={style}
      onClick={(e) => {
        e.stopPropagation();
        onSelect(item.id);
      }}
      className={cn(
        spanCls,
        'group relative rounded-[10px] border bg-card p-3 transition-all',
        selected ? 'border-primary ring-2 ring-primary/20' : 'border-border hover:border-border/80',
        isDragging && 'opacity-50',
      )}
    >
      <div className="mb-1.5 flex items-center gap-1.5 pr-1">
        <div className="flex min-w-0 flex-1 items-center gap-1.5">
          <span
            {...attributes}
            {...listeners}
            className="cursor-grab text-muted-foreground/70 hover:text-foreground"
            title="拖拽排序"
          >
            <IconGripVertical className="size-3.5" />
          </span>
          <span className="truncate text-xs font-semibold text-foreground">
            {item.label}
            {item.required ? <span className="ml-0.5 text-destructive">*</span> : null}
          </span>
          <Badge tone="neutral" className="h-4 shrink-0 px-1 font-mono text-[9px]">
            {item.type}
          </Badge>
        </div>

        <div className="pointer-events-none absolute right-2 top-2 z-10 flex items-center gap-0.5 rounded-[6px] border border-border bg-card/95 px-1 py-0.5 opacity-0 shadow-xs transition-opacity group-hover:pointer-events-auto group-hover:opacity-100">
          {[6, 8, 12, 24].map((sp) => (
            <button
              key={sp}
              type="button"
              onClick={(e) => {
                e.stopPropagation();
                onSpanChange(item.id, sp);
              }}
              className={cn(
                'rounded px-1 py-0.5 font-mono text-[9px]',
                (item.span ?? 12) === sp ? 'bg-primary text-primary-foreground' : 'bg-muted text-muted-foreground hover:bg-muted/80',
              )}
            >
              {sp === 6 ? '1/4' : sp === 8 ? '1/3' : sp === 12 ? '1/2' : '整行'}
            </button>
          ))}
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="size-6"
            onClick={(e) => {
              e.stopPropagation();
              onDuplicate(item);
            }}
          >
            <IconCopy className="size-3" />
          </Button>
          <Button
            type="button"
            variant="ghost"
            size="icon"
            className="size-6 text-muted-foreground hover:text-destructive"
            onClick={(e) => {
              e.stopPropagation();
              onDelete(item.id);
            }}
          >
            <IconTrash className="size-3" />
          </Button>
        </div>
      </div>

      {item.type === 'section' || item.type === 'collapse' ? (
        renderChildren(item.children ?? [], item.id, `拖入控件至「${item.label}」容器内`)
      ) : item.type === 'tabs' ? (
        <div className="space-y-2">
          {(item.panes ?? []).map((pane) => (
            <div key={pane.id}>
              {renderChildren(pane.children, `${item.id}::${pane.id}`, `页签「${pane.title}」可拖入子控件`)}
            </div>
          ))}
        </div>
      ) : (
        <div className="rounded-[7px] border border-dashed border-border/70 bg-muted/25 px-2.5 py-2 text-[11px] text-muted-foreground">
          {item.placeholder || `${item.label} (${item.id})`}
        </div>
      )}
    </div>
  );
}

export function FormDndDesigner({
  formId,
  formName: initName,
  formKey: initKey,
  schema: initSchema,
  saving = false,
  onBack,
  onSave,
}: FormDndDesignerProps) {
  const [formName, setFormName] = React.useState(initName);
  const [formKey, setFormKey] = React.useState(initKey);
  const [schema, setSchema] = React.useState<FormSchemaDsl>(initSchema);
  const [history, setHistory] = React.useState<FormSchemaDsl[]>([]);
  const [future, setFuture] = React.useState<FormSchemaDsl[]>([]);
  const [selectedId, setSelectedId] = React.useState<string | null>(null);
  const [view, setView] = React.useState<CanvasView>('DESIGN');
  const [previewValues, setPreviewValues] = React.useState<Record<string, unknown>>({});
  const [previewFieldErrors, setPreviewFieldErrors] = React.useState<Record<string, string>>({});
  const [previewCrossErrors, setPreviewCrossErrors] = React.useState<string[]>([]);
  const [crossModalOpen, setCrossModalOpen] = React.useState(false);
  const [changeLog, setChangeLog] = React.useState('');

  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 6 } }));

  const commitSchema = React.useCallback((next: FormSchemaDsl) => {
    setHistory((h) => [...h.slice(-24), schema]);
    setFuture([]);
    setSchema(next);
  }, [schema]);

  const undo = () => {
    if (history.length === 0) return;
    const prev = history[history.length - 1];
    setHistory((h) => h.slice(0, -1));
    setFuture((f) => [schema, ...f]);
    setSchema(prev);
  };

  const redo = () => {
    if (future.length === 0) return;
    const next = future[0];
    setFuture((f) => f.slice(1));
    setHistory((h) => [...h, schema]);
    setSchema(next);
  };

  const selectedItem = selectedId ? findItemInTree(schema.items, selectedId) : null;
  const flatFields = React.useMemo(() => flattenFormItems(schema.items), [schema.items]);

  const handleAddControl = (type: FormFieldType, containerKey = 'ROOT') => {
    const created = createFormItem(type);
    commitSchema({
      ...schema,
      items: insertItemIntoContainer(schema.items, containerKey, created),
    });
    setSelectedId(created.id);
  };

  const handleDragEnd = (event: DragEndEvent) => {
    const { active, over } = event;
    if (!over) return;
    const activeId = String(active.id);
    const overId = String(over.id);

    if (activeId.startsWith('palette::')) {
      const type = activeId.replace('palette::', '') as FormFieldType;
      const targetContainer = overId === 'ROOT' || overId.includes('::') || findItemInTree(schema.items, overId)?.type === 'section' || findItemInTree(schema.items, overId)?.type === 'collapse'
        ? overId
        : 'ROOT';
      handleAddControl(type, targetContainer);
      return;
    }

    if (activeId !== overId) {
      const oldIdx = schema.items.findIndex((i) => i.id === activeId);
      const newIdx = schema.items.findIndex((i) => i.id === overId);
      if (oldIdx !== -1 && newIdx !== -1) {
        commitSchema({ ...schema, items: arrayMove(schema.items, oldIdx, newIdx) });
      }
    }
  };

  const patchSelected = (patch: Partial<FormItemDef>) => {
    if (!selectedId) return;
    commitSchema({
      ...schema,
      items: updateItemInTree(schema.items, selectedId, (cur) => ({ ...cur, ...patch })),
    });
  };

  const renderZone = (items: FormItemDef[], dropId: string, label: string) => (
    <DroppableContainerZone dropId={dropId} label={label}>
      <SortableContext items={items.map((i) => i.id)} strategy={rectSortingStrategy}>
        {items.length === 0 ? (
          <div className="col-span-12 py-6 text-center text-xs text-muted-foreground">
            从左侧拖拽或点击 42 类控件添加到此区域
          </div>
        ) : (
          items.map((item) => (
            <SortableDesignCard
              key={item.id}
              item={item}
              selectedId={selectedId}
              onSelect={setSelectedId}
              onDuplicate={(src) => {
                const clone: FormItemDef = {
                  ...JSON.parse(JSON.stringify(src)),
                  id: `${src.type.replace(/-/g, '_')}_${Math.random().toString(36).slice(2, 6)}`,
                  label: `${src.label}(副本)`,
                };
                commitSchema({ ...schema, items: [...schema.items, clone] });
                setSelectedId(clone.id);
              }}
              onDelete={(id) => {
                commitSchema({ ...schema, items: deleteItemInTree(schema.items, id) });
                if (selectedId === id) setSelectedId(null);
              }}
              onSpanChange={(id, span) =>
                commitSchema({ ...schema, items: updateItemInTree(schema.items, id, (cur) => ({ ...cur, span })) })
              }
              renderChildren={renderZone}
            />
          ))
        )}
      </SortableContext>
    </DroppableContainerZone>
  );

  return (
    <div className="flex h-[calc(100vh-88px)] min-h-[620px] flex-col overflow-hidden rounded-[12px] border border-border bg-card">
      <Menubar>
        <MenubarGroup>
          <Button type="button" variant="ghost" size="icon" className="size-8" onClick={onBack}>
            <IconArrowLeft className="size-4" />
          </Button>
          <Input
            value={formName}
            onChange={(e) => setFormName(e.target.value)}
            className="h-8 w-44 text-xs font-semibold"
            placeholder="表单名称"
          />
          <Input
            value={formKey}
            onChange={(e) => setFormKey(e.target.value)}
            className="h-8 w-40 font-mono text-xs"
            placeholder="formKey"
          />
        </MenubarGroup>

        <SegmentedControl
          value={view}
          onChange={(v) => setView(v as CanvasView)}
          options={[
            { value: 'DESIGN', label: '拖拽设计' },
            { value: 'DESKTOP_PREVIEW', label: '桌面试填' },
            { value: 'MOBILE_PREVIEW', label: '移动端预览' },
            { value: 'JSON', label: 'Schema JSON' },
          ]}
        />

        <MenubarGroup>
          <MenubarButton disabled={history.length === 0} onClick={undo} title="撤销">
            <IconArrowBackUp className="size-4" />
          </MenubarButton>
          <MenubarButton disabled={future.length === 0} onClick={redo} title="重做">
            <IconArrowForwardUp className="size-4" />
          </MenubarButton>
          <MenubarSeparator />
          <MenubarButton onClick={() => setCrossModalOpen(true)}>
            <IconShieldCheck className="size-3.5" />
            <span>跨字段校验 ({schema.crossFieldValidations.length})</span>
          </MenubarButton>
          <Button
            type="button"
            size="sm"
            className="h-8 px-3 text-xs"
            disabled={saving}
            onClick={() => onSave({ formName: formName.trim() || '未命名表单', formKey: formKey.trim(), schema, changeLog })}
          >
            {saving ? <IconLoader2 className="mr-1.5 size-3.5 animate-spin" /> : <IconDeviceFloppy className="mr-1.5 size-3.5" />}
            保存版本
          </Button>
        </MenubarGroup>
      </Menubar>

      {view === 'JSON' ? (
        <div className="flex-1 overflow-auto p-5">
          <CodeBlockClean
            title="FormSchemaDSL v2 JSON"
            language="json"
            editable
            maxHeight={560}
            code={JSON.stringify(schema, null, 2)}
            onChange={(raw) => {
              try {
                const parsed = JSON.parse(raw) as FormSchemaDsl;
                if (Array.isArray(parsed.items)) setSchema(parsed);
              } catch {
                // 等待完整 JSON 输入
              }
            }}
          />
        </div>
      ) : view === 'DESKTOP_PREVIEW' || view === 'MOBILE_PREVIEW' ? (
        <div className="flex flex-1 flex-col items-center overflow-auto bg-muted/20 p-6">
          <div
            className={cn(
              'w-full rounded-[14px] border border-border bg-card p-6 shadow-xs',
              view === 'MOBILE_PREVIEW' ? 'max-w-[390px]' : 'max-w-3xl',
            )}
          >
            <div className="mb-4 flex items-center justify-between border-b border-border pb-3">
              <div className="flex items-center gap-2 text-sm font-semibold text-foreground">
                {view === 'MOBILE_PREVIEW' ? <IconDeviceMobile className="size-4" /> : <IconDeviceDesktop className="size-4" />}
                <span>{formName}（试填校验预览）</span>
              </div>
              <Button
                type="button"
                size="sm"
                className="h-7 text-xs"
                onClick={() => {
                  const res = validateFormValues(schema, previewValues);
                  setPreviewFieldErrors(res.fieldErrors);
                  setPreviewCrossErrors(res.crossErrors);
                  if (res.valid) toast.success('模拟提交全部字段与跨字段校验通过');
                  else toast.error('存在未通过的字段或跨字段校验规则');
                }}
              >
                <IconCheck className="mr-1 size-3.5" />
                模拟提交校验
              </Button>
            </div>
            <FormSchemaRenderer
              schema={schema}
              formId={formId}
              values={previewValues}
              fieldErrors={previewFieldErrors}
              crossErrors={previewCrossErrors}
              onChange={setPreviewValues}
            />
          </div>
        </div>
      ) : (
        <DndContext sensors={sensors} onDragEnd={handleDragEnd}>
          <ResizableSplit
            defaultLeftWidth={256}
            defaultRightWidth={330}
            left={
              <div className="flex h-full flex-col overflow-y-auto p-3">
                <div className="mb-2 text-[11px] font-semibold uppercase tracking-wider text-muted-foreground">
                  42 类标准控件库（拖拽或点击）
                </div>
                <Accordion type="multiple" defaultValue={['BASIC', 'CHOICE', 'ORG_BIZ', 'COMPOSITE', 'LAYOUT']}>
                  {PALETTE_GROUPS.map((grp) => (
                    <AccordionItem key={grp.key} value={grp.key}>
                      <AccordionTrigger className="px-2.5 py-2 text-xs">{grp.label}</AccordionTrigger>
                      <AccordionContent className="p-2">
                        <div className="grid grid-cols-2 gap-1.5">
                          {FORM_PALETTE_42.filter((c) => c.group === grp.key).map((ctrl) => (
                            <PaletteDraggableItem
                              key={ctrl.type}
                              type={ctrl.type}
                              label={ctrl.label}
                              onClickAdd={(t) => handleAddControl(t)}
                            />
                          ))}
                        </div>
                      </AccordionContent>
                    </AccordionItem>
                  ))}
                </Accordion>
              </div>
            }
            center={
              <div
                onClick={() => setSelectedId(null)}
                className="flex-1 overflow-auto bg-muted/20 p-5"
              >
                <div className="mx-auto max-w-4xl">
                  {renderZone(schema.items, 'ROOT', '表单主画布（24 栅格 · 支持布局容器嵌套拖入）')}
                </div>
              </div>
            }
            right={
              <div className="flex h-full flex-col overflow-y-auto p-3.5">
                {!selectedItem ? (
                  <div className="space-y-3">
                    <div className="border-b border-border pb-2 text-xs font-semibold">表单全局属性</div>
                    <div className="space-y-1">
                      <label className="text-xs font-medium">本次变更说明</label>
                      <Input
                        value={changeLog}
                        onChange={(e) => setChangeLog(e.target.value)}
                        placeholder="保存新版本时记录的变更日志…"
                      />
                    </div>
                    <div className="rounded-[10px] border border-border bg-muted/20 p-3 text-xs text-muted-foreground">
                      共配置 {flatFields.length} 个数据字段，{schema.crossFieldValidations.length} 条跨字段校验规则。
                      点击画布中任意控件即可配置数据源、父子联动、自动赋值与公式。
                    </div>
                  </div>
                ) : (
                  <Accordion type="multiple" defaultValue={['basic', 'datasource', 'advanced']}>
                    <AccordionItem value="basic">
                      <AccordionTrigger>基础与校验属性</AccordionTrigger>
                      <AccordionContent className="space-y-2.5">
                        <div className="space-y-1">
                          <label className="text-xs">字段 ID（唯一键）</label>
                          <Input
                            value={selectedItem.id}
                            onChange={(e) => patchSelected({ id: e.target.value.trim() || selectedItem.id })}
                            className="font-mono text-xs"
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="text-xs">字段标题</label>
                          <Input value={selectedItem.label} onChange={(e) => patchSelected({ label: e.target.value })} />
                        </div>
                        <div className="space-y-1">
                          <label className="text-xs">占位提示</label>
                          <Input
                            value={selectedItem.placeholder ?? ''}
                            onChange={(e) => patchSelected({ placeholder: e.target.value })}
                          />
                        </div>
                        <div className="flex items-center justify-between text-xs">
                          <span>必填校验</span>
                          <Switch
                            checked={Boolean(selectedItem.required)}
                            onCheckedChange={(c) => patchSelected({ required: c })}
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="text-xs">默认脱敏规则</label>
                          <Select
                            value={selectedItem.defaultMaskRule ?? 'NONE'}
                            onValueChange={(v) => patchSelected({ defaultMaskRule: v as MaskRule })}
                          >
                            <SelectTrigger className="h-8 text-xs">
                              <SelectValue />
                            </SelectTrigger>
                            <SelectContent>
                              <SelectItem value="NONE">不脱敏</SelectItem>
                              <SelectItem value="PHONE">手机号脱敏</SelectItem>
                              <SelectItem value="ID_CARD">身份证脱敏</SelectItem>
                              <SelectItem value="BANK_CARD">银行卡脱敏</SelectItem>
                              <SelectItem value="AMOUNT">金额遮罩</SelectItem>
                            </SelectContent>
                          </Select>
                        </div>
                      </AccordionContent>
                    </AccordionItem>

                    <AccordionItem value="datasource">
                      <AccordionTrigger>数据源、联动与专项配置</AccordionTrigger>
                      <AccordionContent className="space-y-2.5">
                        {['select', 'multi-select', 'radio', 'checkbox'].includes(selectedItem.type) ? (
                          <>
                            <div className="space-y-1">
                              <label className="text-xs">选项来源</label>
                              <Select
                                value={selectedItem.dataSource?.mode ?? 'STATIC'}
                                onValueChange={(v) =>
                                  patchSelected({
                                    dataSource: { ...(selectedItem.dataSource ?? {}), mode: v as 'STATIC' | 'DICT' | 'ENTITY' },
                                  })
                                }
                              >
                                <SelectTrigger className="h-8 text-xs">
                                  <SelectValue />
                                </SelectTrigger>
                                <SelectContent>
                                  <SelectItem value="STATIC">静态选项</SelectItem>
                                  <SelectItem value="DICT">系统数据字典</SelectItem>
                                </SelectContent>
                              </Select>
                            </div>
                            {selectedItem.dataSource?.mode === 'DICT' ? (
                              <Input
                                value={selectedItem.dataSource.dictType ?? ''}
                                onChange={(e) =>
                                  patchSelected({
                                    dataSource: { mode: 'DICT', dictType: e.target.value },
                                  })
                                }
                                placeholder="输入字典类型（如 sys_currency）"
                                className="font-mono text-xs"
                              />
                            ) : (
                              <div className="space-y-1.5">
                                <div className="flex items-center justify-between text-xs">
                                  <span>静态选项列表</span>
                                  <Button
                                    type="button"
                                    variant="ghost"
                                    size="sm"
                                    className="h-6 px-1.5 text-[11px]"
                                    onClick={() =>
                                      patchSelected({
                                        options: [
                                          ...(selectedItem.options ?? []),
                                          { label: `选项${(selectedItem.options?.length ?? 0) + 1}`, value: `OPT_${(selectedItem.options?.length ?? 0) + 1}` },
                                        ],
                                      })
                                    }
                                  >
                                    <IconPlus className="mr-0.5 size-3" /> 添加
                                  </Button>
                                </div>
                                {(selectedItem.options ?? []).map((opt, idx) => (
                                  <div key={idx} className="flex items-center gap-1">
                                    <Input
                                      value={opt.label}
                                      onChange={(e) =>
                                        patchSelected({
                                          options: (selectedItem.options ?? []).map((o, i) =>
                                            i === idx ? { ...o, label: e.target.value } : o,
                                          ),
                                        })
                                      }
                                      className="h-7 text-xs"
                                      placeholder="展示名"
                                    />
                                    <Input
                                      value={opt.value}
                                      onChange={(e) =>
                                        patchSelected({
                                          options: (selectedItem.options ?? []).map((o, i) =>
                                            i === idx ? { ...o, value: e.target.value } : o,
                                          ),
                                        })
                                      }
                                      className="h-7 w-24 font-mono text-xs"
                                      placeholder="值"
                                    />
                                  </div>
                                ))}
                              </div>
                            )}
                            <div className="space-y-1">
                              <label className="text-xs">父级联动过滤字段 (parentFieldId)</label>
                              <Input
                                value={selectedItem.parentFieldId ?? ''}
                                onChange={(e) => patchSelected({ parentFieldId: e.target.value || undefined })}
                                placeholder="留空不联动"
                                className="h-8 font-mono text-xs"
                              />
                            </div>
                          </>
                        ) : null}

                        {selectedItem.type === 'serial-no' ? (
                          <div className="grid grid-cols-2 gap-2">
                            <Input
                              value={selectedItem.serialRule?.prefix ?? 'WF-'}
                              onChange={(e) =>
                                patchSelected({
                                  serialRule: {
                                    datePattern: 'YYYYMMDD',
                                    digits: 4,
                                    resetCycle: 'DAILY',
                                    ...(selectedItem.serialRule ?? {}),
                                    prefix: e.target.value,
                                  },
                                })
                              }
                              placeholder="前缀如 BX-"
                            />
                            <Input
                              type="number"
                              min={2}
                              max={8}
                              value={selectedItem.serialRule?.digits ?? 4}
                              onChange={(e) =>
                                patchSelected({
                                  serialRule: {
                                    prefix: 'WF-',
                                    datePattern: 'YYYYMMDD',
                                    resetCycle: 'DAILY',
                                    ...(selectedItem.serialRule ?? {}),
                                    digits: Number(e.target.value) || 4,
                                  },
                                })
                              }
                              placeholder="流水位数"
                            />
                          </div>
                        ) : null}

                        {selectedItem.type === 'linked-process' ? (
                          <div className="space-y-2">
                            <Input
                              value={(selectedItem.targetProcessKeys ?? []).join(',')}
                              onChange={(e) =>
                                patchSelected({
                                  targetProcessKeys: e.target.value
                                    .split(',')
                                    .map((s) => s.trim())
                                    .filter(Boolean),
                                })
                              }
                              placeholder="可关联流程 Key（逗号分隔）"
                              className="font-mono text-xs"
                            />
                            <div className="flex items-center justify-between text-xs">
                              <span>开启独占防重锁（禁止重复关联报销）</span>
                              <Switch
                                checked={Boolean(selectedItem.exclusiveLock)}
                                onCheckedChange={(c) => patchSelected({ exclusiveLock: c })}
                              />
                            </div>
                          </div>
                        ) : null}

                        {selectedItem.type === 'formula' ? (
                          <div className="space-y-1">
                            <label className="text-xs">计算公式表达式</label>
                            <Input
                              value={selectedItem.formulaExpr ?? ''}
                              onChange={(e) => patchSelected({ formulaExpr: e.target.value })}
                              placeholder="例如：SUM(items.amount) * 1.06"
                              className="font-mono text-xs"
                            />
                          </div>
                        ) : null}

                        {selectedItem.type === 'entity-picker' ? (
                          <div className="space-y-1">
                            <label className="text-xs">业务实体类型</label>
                            <Select
                              value={selectedItem.dataSource?.entityType ?? 'customer'}
                              onValueChange={(v) =>
                                patchSelected({ dataSource: { mode: 'ENTITY', entityType: v } })
                              }
                            >
                              <SelectTrigger className="h-8 text-xs">
                                <SelectValue />
                              </SelectTrigger>
                              <SelectContent>
                                <SelectItem value="customer">客户</SelectItem>
                                <SelectItem value="contract">合同</SelectItem>
                                <SelectItem value="project">项目</SelectItem>
                                <SelectItem value="budget">预算</SelectItem>
                                <SelectItem value="supplier">供应商</SelectItem>
                                <SelectItem value="product">产品</SelectItem>
                              </SelectContent>
                            </Select>
                          </div>
                        ) : null}
                      </AccordionContent>
                    </AccordionItem>

                    <AccordionItem value="advanced">
                      <AccordionTrigger>显隐表达式与数据联动赋值</AccordionTrigger>
                      <AccordionContent className="space-y-2.5">
                        <div className="space-y-1">
                          <label className="text-xs">条件显示表达式 (visibleExpr)</label>
                          <Input
                            value={selectedItem.visibleExpr ?? ''}
                            onChange={(e) => patchSelected({ visibleExpr: e.target.value || undefined })}
                            placeholder="例如：amount > 5000"
                            className="font-mono text-xs"
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="text-xs">条件禁用表达式 (disabledExpr)</label>
                          <Input
                            value={selectedItem.disabledExpr ?? ''}
                            onChange={(e) => patchSelected({ disabledExpr: e.target.value || undefined })}
                            placeholder="例如：locked == true"
                            className="font-mono text-xs"
                          />
                        </div>
                      </AccordionContent>
                    </AccordionItem>
                  </Accordion>
                )}
              </div>
            }
          />
        </DndContext>
      )}

      {/* 表单级跨字段提交校验弹窗 */}
      <Dialog open={crossModalOpen} onOpenChange={setCrossModalOpen}>
        <DialogContent className="max-w-lg">
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <IconCode className="size-4 text-primary" />
              跨字段提交校验规则
            </DialogTitle>
          </DialogHeader>
          <div className="space-y-2.5">
            {schema.crossFieldValidations.map((rule: CrossFieldValidation, idx: number) => (
              <div key={rule.id} className="space-y-1.5 rounded-[10px] border border-border bg-muted/20 p-3">
                <div className="flex items-center gap-2">
                  <Input
                    value={rule.expr}
                    onChange={(e) =>
                      commitSchema({
                        ...schema,
                        crossFieldValidations: schema.crossFieldValidations.map((r, i) =>
                          i === idx ? { ...r, expr: e.target.value } : r,
                        ),
                      })
                    }
                    placeholder="合法条件表达式，如：endDate >= startDate"
                    className="h-8 flex-1 font-mono text-xs"
                  />
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon"
                    className="size-7 text-muted-foreground hover:text-destructive"
                    onClick={() =>
                      commitSchema({
                        ...schema,
                        crossFieldValidations: schema.crossFieldValidations.filter((_, i) => i !== idx),
                      })
                    }
                  >
                    <IconTrash className="size-3.5" />
                  </Button>
                </div>
                <Input
                  value={rule.message}
                  onChange={(e) =>
                    commitSchema({
                      ...schema,
                      crossFieldValidations: schema.crossFieldValidations.map((r, i) =>
                        i === idx ? { ...r, message: e.target.value } : r,
                      ),
                    })
                  }
                  placeholder="校验失败提示文案"
                  className="h-8 text-xs"
                />
              </div>
            ))}
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="w-full"
              onClick={() =>
                commitSchema({
                  ...schema,
                  crossFieldValidations: [
                    ...schema.crossFieldValidations,
                    {
                      id: `cfv_${Date.now().toString(36)}`,
                      expr: '',
                      message: '不满足跨字段校验约束',
                      targetFieldIds: [],
                    },
                  ],
                })
              }
            >
              <IconPlus className="mr-1 size-3.5" />
              新增跨字段校验规则
            </Button>
          </div>
          <DialogFooter>
            <Button type="button" size="sm" onClick={() => setCrossModalOpen(false)}>
              完成
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

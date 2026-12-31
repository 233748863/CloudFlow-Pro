import * as React from 'react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { flattenFormItems } from '@/components/patterns/workflow';
import type {
  FormSchemaDsl,
  MaskRule,
  NodeFieldPermissionItem,
  WorkflowNodeDef,
} from '@/services/workflow/types';

export interface FieldPermissionMatrixProps {
  formSchema?: FormSchemaDsl | null;
  nodes: WorkflowNodeDef[];
  permissions: NodeFieldPermissionItem[];
  onChange: (next: NodeFieldPermissionItem[]) => void;
}

type PermMode = 'HIDDEN' | 'READONLY' | 'EDITABLE' | 'REQUIRED';

function toPermMode(item?: NodeFieldPermissionItem): PermMode {
  if (!item) return 'READONLY';
  if (!item.visible) return 'HIDDEN';
  if (item.editable && item.required) return 'REQUIRED';
  if (item.editable) return 'EDITABLE';
  return 'READONLY';
}

function fromPermMode(nodeKey: string, fieldId: string, mode: PermMode, maskRule: string): NodeFieldPermissionItem {
  return {
    nodeKey,
    fieldId,
    visible: mode !== 'HIDDEN',
    editable: mode === 'EDITABLE' || mode === 'REQUIRED',
    required: mode === 'REQUIRED',
    maskRule,
  };
}

export function FieldPermissionMatrix({
  formSchema,
  nodes,
  permissions,
  onChange,
}: FieldPermissionMatrixProps) {
  const fields = React.useMemo(() => {
    const flat = flattenFormItems(formSchema?.items);
    const expanded: Array<{ id: string; label: string; isSubCol?: boolean }> = [];
    for (const f of flat) {
      expanded.push({ id: f.id, label: f.label });
      if (f.type === 'sub-table' && f.columns) {
        for (const col of f.columns) {
          expanded.push({ id: `${f.id}.${col.id}`, label: `${f.label} / ${col.label}`, isSubCol: true });
        }
      }
    }
    return expanded;
  }, [formSchema]);

  const targetNodes = React.useMemo(() => {
    const humanNodes = nodes.filter(
      (n) => n.type === 'APPROVAL' || n.type === 'HANDLING' || n.type === 'CC',
    );
    return [{ id: '__START__', title: '发起阶段' }, ...humanNodes.map((n) => ({ id: n.id, title: n.title }))];
  }, [nodes]);

  const permMap = React.useMemo(() => {
    const map = new Map<string, NodeFieldPermissionItem>();
    for (const p of permissions) {
      map.set(`${p.nodeKey}::${p.fieldId}`, p);
    }
    return map;
  }, [permissions]);

  const updateCell = (nodeKey: string, fieldId: string, mode: PermMode, maskRule?: MaskRule) => {
    const key = `${nodeKey}::${fieldId}`;
    const existing = permMap.get(key);
    const nextItem = fromPermMode(nodeKey, fieldId, mode, maskRule ?? existing?.maskRule ?? 'NONE');
    const filtered = permissions.filter((p) => !(p.nodeKey === nodeKey && p.fieldId === fieldId));
    onChange([...filtered, nextItem]);
  };

  const applyColumnBatch = (nodeKey: string, mode: PermMode) => {
    const filtered = permissions.filter((p) => p.nodeKey !== nodeKey);
    const added = fields.map((f) => {
      const existing = permMap.get(`${nodeKey}::${f.id}`);
      return fromPermMode(nodeKey, f.id, mode, existing?.maskRule ?? 'NONE');
    });
    onChange([...filtered, ...added]);
  };

  if (fields.length === 0) {
    return (
      <div className="flex flex-1 items-center justify-center p-10 text-xs text-muted-foreground">
        请先在右侧「全局流程属性」中绑定低代码表单，再配置各节点字段权限与脱敏规则
      </div>
    );
  }

  return (
    <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-auto p-4">
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted-foreground">
        <span>配置每个审批/经办节点可见、可编辑、必填字段及敏感数据脱敏规则</span>
        <Badge tone="neutral" className="font-mono text-[11px]">
          {fields.length} 个字段 × {targetNodes.length} 个节点
        </Badge>
      </div>

      <div className="overflow-x-auto rounded-[12px] border border-border bg-card">
        <Table>
          <TableHeader>
            <TableRow className="bg-muted/40 hover:bg-muted/40">
              <TableHead className="min-w-[180px] text-xs">表单字段</TableHead>
              {targetNodes.map((n) => (
                <TableHead key={n.id} className="min-w-[190px] text-xs">
                  <div className="flex flex-col gap-1 py-1">
                    <span className="font-semibold text-foreground">{n.title}</span>
                    <div className="flex items-center gap-1">
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-5 px-1.5 text-[10px]"
                        onClick={() => applyColumnBatch(n.id, 'READONLY')}
                      >
                        全只读
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-5 px-1.5 text-[10px]"
                        onClick={() => applyColumnBatch(n.id, 'EDITABLE')}
                      >
                        全可编
                      </Button>
                      <Button
                        type="button"
                        variant="ghost"
                        size="sm"
                        className="h-5 px-1.5 text-[10px]"
                        onClick={() => applyColumnBatch(n.id, 'HIDDEN')}
                      >
                        全隐藏
                      </Button>
                    </div>
                  </div>
                </TableHead>
              ))}
            </TableRow>
          </TableHeader>
          <TableBody>
            {fields.map((field) => (
              <TableRow key={field.id}>
                <TableCell className="text-xs">
                  <div className={field.isSubCol ? 'pl-3 text-muted-foreground' : 'font-medium text-foreground'}>
                    {field.label}
                  </div>
                  <div className="font-mono text-[10px] text-muted-foreground">{field.id}</div>
                </TableCell>
                {targetNodes.map((n) => {
                  const item = permMap.get(`${n.id}::${field.id}`);
                  const mode = toPermMode(item);
                  const mask = (item?.maskRule ?? 'NONE') as MaskRule;
                  return (
                    <TableCell key={n.id} className="p-2">
                      <div className="flex items-center gap-1.5">
                        <Select value={mode} onValueChange={(v) => updateCell(n.id, field.id, v as PermMode)}>
                          <SelectTrigger className="h-7 w-[92px] text-[11px]">
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="HIDDEN">隐藏</SelectItem>
                            <SelectItem value="READONLY">只读</SelectItem>
                            <SelectItem value="EDITABLE">可编辑</SelectItem>
                            <SelectItem value="REQUIRED">必填</SelectItem>
                          </SelectContent>
                        </Select>
                        <Select value={mask} onValueChange={(v) => updateCell(n.id, field.id, mode, v as MaskRule)}>
                          <SelectTrigger className="h-7 w-[86px] text-[11px]">
                            <SelectValue />
                          </SelectTrigger>
                          <SelectContent>
                            <SelectItem value="NONE">不脱敏</SelectItem>
                            <SelectItem value="PHONE">手机号</SelectItem>
                            <SelectItem value="ID_CARD">身份证</SelectItem>
                            <SelectItem value="BANK_CARD">银行卡</SelectItem>
                            <SelectItem value="AMOUNT">金额遮罩</SelectItem>
                          </SelectContent>
                        </Select>
                      </div>
                    </TableCell>
                  );
                })}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </div>
    </div>
  );
}

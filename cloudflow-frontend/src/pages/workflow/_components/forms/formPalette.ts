import type { FormFieldType, FormItemDef, FormSchemaDsl } from '@/services/workflow/types';

export interface PaletteControlDef {
  type: FormFieldType;
  label: string;
  group: 'BASIC' | 'CHOICE' | 'ORG_BIZ' | 'COMPOSITE' | 'LAYOUT';
}

export const PALETTE_GROUPS: Array<{ key: PaletteControlDef['group']; label: string }> = [
  { key: 'BASIC', label: '基础输入 (10)' },
  { key: 'CHOICE', label: '选择与日期 (14)' },
  { key: 'ORG_BIZ', label: '组织与业务引用 (7)' },
  { key: 'COMPOSITE', label: '附件签章与复合 (7)' },
  { key: 'LAYOUT', label: '布局容器 (4)' },
];

export const FORM_PALETTE_42: PaletteControlDef[] = [
  // 基础输入 (10)
  { type: 'text', label: '单行文本', group: 'BASIC' },
  { type: 'textarea', label: '多行文本', group: 'BASIC' },
  { type: 'richtext', label: '富文本', group: 'BASIC' },
  { type: 'number', label: '数字', group: 'BASIC' },
  { type: 'currency', label: '金额(大写)', group: 'BASIC' },
  { type: 'phone', label: '手机号', group: 'BASIC' },
  { type: 'email', label: '电子邮箱', group: 'BASIC' },
  { type: 'url', label: '链接地址', group: 'BASIC' },
  { type: 'password', label: '密码输入', group: 'BASIC' },
  { type: 'serial-no', label: '自动流水号', group: 'BASIC' },
  // 选择与日期 (14)
  { type: 'select', label: '下拉单选', group: 'CHOICE' },
  { type: 'multi-select', label: '下拉多选', group: 'CHOICE' },
  { type: 'radio', label: '单选框组', group: 'CHOICE' },
  { type: 'checkbox', label: '多选框组', group: 'CHOICE' },
  { type: 'switch', label: '开关', group: 'CHOICE' },
  { type: 'date', label: '日期', group: 'CHOICE' },
  { type: 'datetime', label: '日期时间', group: 'CHOICE' },
  { type: 'time', label: '时间', group: 'CHOICE' },
  { type: 'date-range', label: '日期区间', group: 'CHOICE' },
  { type: 'date-range-duration', label: '工作日历时长', group: 'CHOICE' },
  { type: 'region-cascader', label: '省市区级联', group: 'CHOICE' },
  { type: 'cascader', label: '多级级联', group: 'CHOICE' },
  { type: 'rating', label: '星级评分', group: 'CHOICE' },
  { type: 'slider', label: '数值滑块', group: 'CHOICE' },
  // 组织与业务引用 (7)
  { type: 'user-picker', label: '人员单选', group: 'ORG_BIZ' },
  { type: 'user-multi-picker', label: '人员多选', group: 'ORG_BIZ' },
  { type: 'dept-picker', label: '部门单选', group: 'ORG_BIZ' },
  { type: 'dept-multi-picker', label: '部门多选', group: 'ORG_BIZ' },
  { type: 'post-picker', label: '岗位选择', group: 'ORG_BIZ' },
  { type: 'entity-picker', label: '业务实体选择', group: 'ORG_BIZ' },
  { type: 'linked-process', label: '关联审批单', group: 'ORG_BIZ' },
  // 附件签章与复合 (7)
  { type: 'file-upload', label: '文件上传', group: 'COMPOSITE' },
  { type: 'image-upload', label: '图片上传', group: 'COMPOSITE' },
  { type: 'signature', label: '手写电子签名', group: 'COMPOSITE' },
  { type: 'location', label: '地理位置定位', group: 'COMPOSITE' },
  { type: 'scan-code', label: '扫码录入', group: 'COMPOSITE' },
  { type: 'sub-table', label: '明细子表', group: 'COMPOSITE' },
  { type: 'formula', label: '公式计算', group: 'COMPOSITE' },
  // 布局容器 (4)
  { type: 'section', label: '分组卡片', group: 'LAYOUT' },
  { type: 'tabs', label: '多页签容器', group: 'LAYOUT' },
  { type: 'collapse', label: '折叠面板', group: 'LAYOUT' },
  { type: 'divider', label: '说明分割线', group: 'LAYOUT' },
];

export function createEmptyFormSchema(): FormSchemaDsl {
  return {
    schemaVersion: 2,
    layout: { columns: 24, labelPosition: 'TOP', gutter: 16 },
    items: [],
    crossFieldValidations: [],
  };
}

export function createFormItem(type: FormFieldType): FormItemDef {
  const def = FORM_PALETTE_42.find((c) => c.type === type);
  const id = `${type.replace(/-/g, '_')}_${Math.random().toString(36).slice(2, 6)}`;
  const item: FormItemDef = {
    id,
    type,
    label: def?.label ?? type,
    span: ['textarea', 'richtext', 'sub-table', 'section', 'tabs', 'collapse', 'divider', 'file-upload', 'image-upload'].includes(type)
      ? 24
      : 12,
    required: false,
    defaultMaskRule: 'NONE',
  };

  if (type === 'currency') {
    item.showChineseUpper = true;
    item.precision = 2;
  } else if (type === 'serial-no') {
    item.serialRule = { prefix: 'WF-', datePattern: 'YYYYMMDD', digits: 4, resetCycle: 'DAILY' };
  } else if (['select', 'multi-select', 'radio', 'checkbox'].includes(type)) {
    item.dataSource = { mode: 'STATIC' };
    item.options = [
      { label: '选项一', value: 'OPT_1' },
      { label: '选项二', value: 'OPT_2' },
    ];
  } else if (type === 'date-range-duration') {
    item.granularity = 'HALF_DAY';
    item.useHolidayCalendar = true;
    item.span = 24;
  } else if (type === 'entity-picker') {
    item.dataSource = { mode: 'ENTITY', entityType: 'customer' };
  } else if (type === 'linked-process') {
    item.targetProcessKeys = [];
    item.allowedStatuses = ['PASSED', 'AUTO_PASSED'];
    item.exclusiveLock = false;
  } else if (type === 'signature') {
    item.allowReuseLast = true;
  } else if (type === 'sub-table') {
    item.allowAdd = true;
    item.allowDelete = true;
    item.allowCopyRow = true;
    item.allowExcelImport = true;
    item.allowClipboardPaste = true;
    item.maxRows = 200;
    item.columns = [
      { id: 'itemName', type: 'text', label: '项目名称', required: true, width: 160 },
      { id: 'amount', type: 'currency', label: '金额', required: true, width: 130, precision: 2 },
      { id: 'remark', type: 'text', label: '备注', required: false, width: 160 },
    ];
    item.summaryColumns = [{ columnId: 'amount', aggregation: 'SUM', label: '合计' }];
  } else if (type === 'section' || type === 'collapse') {
    item.collapsible = type === 'collapse';
    item.children = [];
  } else if (type === 'tabs') {
    item.panes = [
      { id: 'tab_1', title: '基础信息', children: [] },
      { id: 'tab_2', title: '补充说明', children: [] },
    ];
  }
  return item;
}

export function findItemInTree(items: FormItemDef[], targetId: string): FormItemDef | null {
  for (const item of items) {
    if (item.id === targetId) return item;
    if (item.children) {
      const hit = findItemInTree(item.children, targetId);
      if (hit) return hit;
    }
    if (item.panes) {
      for (const pane of item.panes) {
        const hit = findItemInTree(pane.children, targetId);
        if (hit) return hit;
      }
    }
  }
  return null;
}

export function updateItemInTree(
  items: FormItemDef[],
  targetId: string,
  updater: (item: FormItemDef) => FormItemDef,
): FormItemDef[] {
  return items.map((item) => {
    if (item.id === targetId) return updater(item);
    let next = item;
    if (item.children) {
      next = { ...next, children: updateItemInTree(item.children, targetId, updater) };
    }
    if (item.panes) {
      next = {
        ...next,
        panes: item.panes.map((p) => ({ ...p, children: updateItemInTree(p.children, targetId, updater) })),
      };
    }
    return next;
  });
}

export function deleteItemInTree(items: FormItemDef[], targetId: string): FormItemDef[] {
  return items
    .filter((i) => i.id !== targetId)
    .map((item) => {
      let next = item;
      if (item.children) {
        next = { ...next, children: deleteItemInTree(item.children, targetId) };
      }
      if (item.panes) {
        next = {
          ...next,
          panes: item.panes.map((p) => ({ ...p, children: deleteItemInTree(p.children, targetId) })),
        };
      }
      return next;
    });
}

export function insertItemIntoContainer(
  items: FormItemDef[],
  containerKey: string,
  newItem: FormItemDef,
): FormItemDef[] {
  if (containerKey === 'ROOT') return [...items, newItem];
  if (containerKey.includes('::')) {
    const [tabId, paneId] = containerKey.split('::');
    return updateItemInTree(items, tabId, (tab) => ({
      ...tab,
      panes: (tab.panes ?? []).map((p) =>
        p.id === paneId ? { ...p, children: [...p.children, newItem] } : p,
      ),
    }));
  }
  return updateItemInTree(items, containerKey, (container) => ({
    ...container,
    children: [...(container.children ?? []), newItem],
  }));
}

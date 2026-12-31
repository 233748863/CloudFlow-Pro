import Decimal from 'decimal.js';
import type { CrossFieldValidation, FormItemDef, FormSchemaDsl } from '@/services/workflow/types';

export function flattenFormItems(items: FormItemDef[] | undefined): FormItemDef[] {
  if (!Array.isArray(items)) return [];
  const result: FormItemDef[] = [];
  for (const item of items) {
    if (item.type === 'section' || item.type === 'collapse') {
      result.push(...flattenFormItems(item.children));
    } else if (item.type === 'tabs') {
      for (const pane of item.panes ?? []) {
        result.push(...flattenFormItems(pane.children));
      }
    } else if (item.type !== 'divider') {
      result.push(item);
    }
  }
  return result;
}

export function computeAggregation(
  rows: Array<Record<string, unknown>>,
  columnId: string,
  aggregation: 'SUM' | 'AVG' | 'COUNT' | 'MIN' | 'MAX',
): number {
  if (!Array.isArray(rows) || rows.length === 0) return 0;
  if (aggregation === 'COUNT') return rows.length;
  const nums: Decimal[] = [];
  for (const row of rows) {
    const raw = row[columnId];
    if (raw === null || raw === undefined || raw === '') continue;
    const n = Number(raw);
    if (Number.isFinite(n)) nums.push(new Decimal(n));
  }
  if (nums.length === 0) return 0;
  switch (aggregation) {
    case 'SUM':
      return nums.reduce((acc, cur) => acc.plus(cur), new Decimal(0)).toNumber();
    case 'AVG':
      return nums
        .reduce((acc, cur) => acc.plus(cur), new Decimal(0))
        .div(nums.length)
        .toDecimalPlaces(2)
        .toNumber();
    case 'MIN':
      return Decimal.min(...nums).toNumber();
    case 'MAX':
      return Decimal.max(...nums).toNumber();
    default:
      return 0;
  }
}

function resolveNumericToken(token: string, values: Record<string, unknown>, rowValues?: Record<string, unknown>): Decimal {
  const trimmed = token.trim();
  if (/^-?\d+(\.\d+)?$/.test(trimmed)) {
    return new Decimal(trimmed);
  }
  if (rowValues && trimmed in rowValues) {
    const v = Number(rowValues[trimmed]);
    return Number.isFinite(v) ? new Decimal(v) : new Decimal(0);
  }
  const aggMatch = /^(SUM|AVG|COUNT|MIN|MAX)\(\s*([A-Za-z0-9_]+)\.([A-Za-z0-9_]+)\s*\)$/i.exec(trimmed);
  if (aggMatch) {
    const fn = aggMatch[1].toUpperCase() as 'SUM' | 'AVG' | 'COUNT' | 'MIN' | 'MAX';
    const subRows = values[aggMatch[2]];
    if (Array.isArray(subRows)) {
      return new Decimal(computeAggregation(subRows as Array<Record<string, unknown>>, aggMatch[3], fn));
    }
    return new Decimal(0);
  }
  const dotMatch = /^([A-Za-z0-9_]+)\.([A-Za-z0-9_]+)$/.exec(trimmed);
  if (dotMatch) {
    const parent = values[dotMatch[1]];
    if (parent && typeof parent === 'object' && !Array.isArray(parent)) {
      const v = Number((parent as Record<string, unknown>)[dotMatch[2]]);
      return Number.isFinite(v) ? new Decimal(v) : new Decimal(0);
    }
  }
  const direct = values[trimmed];
  const v = Number(direct);
  return Number.isFinite(v) ? new Decimal(v) : new Decimal(0);
}

/**
 * 基于递归下降的安全四则公式求值器（使用 decimal.js 消除浮点误差，绝不使用 eval / new Function）。
 */
export function evaluateFormula(
  expr: string | undefined,
  values: Record<string, unknown>,
  rowValues?: Record<string, unknown>,
  precision = 2,
): number | null {
  if (!expr || !expr.trim()) return null;
  try {
    const tokens = tokenizeFormula(expr);
    let pos = 0;

    const parseExpr = (): Decimal => {
      let left = parseTerm();
      while (pos < tokens.length && (tokens[pos] === '+' || tokens[pos] === '-')) {
        const op = tokens[pos++];
        const right = parseTerm();
        left = op === '+' ? left.plus(right) : left.minus(right);
      }
      return left;
    };

    const parseTerm = (): Decimal => {
      let left = parseFactor();
      while (pos < tokens.length && (tokens[pos] === '*' || tokens[pos] === '/')) {
        const op = tokens[pos++];
        const right = parseFactor();
        if (op === '*') left = left.times(right);
        else left = right.isZero() ? new Decimal(0) : left.div(right);
      }
      return left;
    };

    const parseFactor = (): Decimal => {
      if (tokens[pos] === '(') {
        pos++;
        const inner = parseExpr();
        if (tokens[pos] === ')') pos++;
        return inner;
      }
      if (tokens[pos] === '-') {
        pos++;
        return parseFactor().neg();
      }
      const tok = tokens[pos++] ?? '0';
      return resolveNumericToken(tok, values, rowValues);
    };

    const result = parseExpr();
    return result.toDecimalPlaces(precision).toNumber();
  } catch {
    return null;
  }
}

function tokenizeFormula(expr: string): string[] {
  const result: string[] = [];
  let i = 0;
  while (i < expr.length) {
    const ch = expr[i];
    if (/\s/.test(ch)) {
      i++;
      continue;
    }
    if ('+-*/()'.includes(ch)) {
      result.push(ch);
      i++;
      continue;
    }
    const rest = expr.slice(i);
    const fnMatch = /^(SUM|AVG|COUNT|MIN|MAX)\(\s*[A-Za-z0-9_]+\.[A-Za-z0-9_]+\s*\)/i.exec(rest);
    if (fnMatch) {
      result.push(fnMatch[0]);
      i += fnMatch[0].length;
      continue;
    }
    const atomMatch = /^[A-Za-z0-9_.]+/.exec(rest);
    if (atomMatch) {
      result.push(atomMatch[0]);
      i += atomMatch[0].length;
      continue;
    }
    i++;
  }
  return result;
}

function resolveFieldValue(path: string, values: Record<string, unknown>): unknown {
  const clean = path.trim();
  if (/^['"].*['"]$/.test(clean)) return clean.slice(1, -1);
  if (/^-?\d+(\.\d+)?$/.test(clean)) return Number(clean);
  if (clean === 'true') return true;
  if (clean === 'false') return false;
  if (clean.includes('.')) {
    const [head, tail] = clean.split('.');
    const parent = values[head];
    if (parent && typeof parent === 'object' && !Array.isArray(parent)) {
      return (parent as Record<string, unknown>)[tail];
    }
  }
  return values[clean];
}

/**
 * 轻量条件表达式求值器（支持 && / || 与 ==, !=, >=, <=, >, <, contains），用于显隐/禁用与跨字段校验。
 */
export function evaluateConditionExpr(expr: string | undefined, values: Record<string, unknown>): boolean {
  if (!expr || !expr.trim()) return true;
  const orParts = expr.split('||').map((s) => s.trim()).filter(Boolean);
  return orParts.some((orBranch) => {
    const andParts = orBranch.split('&&').map((s) => s.trim()).filter(Boolean);
    return andParts.every((clause) => evaluateSimpleClause(clause, values));
  });
}

function evaluateSimpleClause(clause: string, values: Record<string, unknown>): boolean {
  const match = /^(.+?)\s*(==|!=|>=|<=|>|<|contains)\s*(.+)$/.exec(clause.trim());
  if (!match) {
    const v = resolveFieldValue(clause, values);
    return Boolean(v);
  }
  const left = resolveFieldValue(match[1], values);
  const op = match[2];
  const right = resolveFieldValue(match[3], values);

  const lNum = Number(left);
  const rNum = Number(right);
  const bothNum =
    left !== '' &&
    right !== '' &&
    left !== null &&
    right !== null &&
    left !== undefined &&
    right !== undefined &&
    Number.isFinite(lNum) &&
    Number.isFinite(rNum);

  switch (op) {
    case '==':
      return bothNum ? lNum === rNum : String(left ?? '') === String(right ?? '');
    case '!=':
      return bothNum ? lNum !== rNum : String(left ?? '') !== String(right ?? '');
    case '>':
      return bothNum ? lNum > rNum : String(left ?? '') > String(right ?? '');
    case '>=':
      return bothNum ? lNum >= rNum : String(left ?? '') >= String(right ?? '');
    case '<':
      return bothNum ? lNum < rNum : String(left ?? '') < String(right ?? '');
    case '<=':
      return bothNum ? lNum <= rNum : String(left ?? '') <= String(right ?? '');
    case 'contains':
      return String(left ?? '').includes(String(right ?? ''));
    default:
      return true;
  }
}

export function validateCrossFields(
  validations: CrossFieldValidation[] | undefined,
  values: Record<string, unknown>,
): Array<{ id: string; message: string; targetFieldIds: string[] }> {
  if (!Array.isArray(validations) || validations.length === 0) return [];
  const errors: Array<{ id: string; message: string; targetFieldIds: string[] }> = [];
  for (const rule of validations) {
    if (!rule.expr?.trim()) continue;
    if (!evaluateConditionExpr(rule.expr, values)) {
      errors.push({
        id: rule.id,
        message: rule.message || '跨字段校验未通过',
        targetFieldIds: rule.targetFieldIds ?? [],
      });
    }
  }
  return errors;
}

export function applySchemaFormulas(
  schema: FormSchemaDsl | null | undefined,
  values: Record<string, unknown>,
): Record<string, unknown> {
  if (!schema) return values;
  const fields = flattenFormItems(schema.items);
  let changed = false;
  const next: Record<string, unknown> = { ...values };

  for (const field of fields) {
    if (field.type === 'sub-table' && Array.isArray(next[field.id]) && field.columns) {
      const formulaCols = field.columns.filter((c) => c.type === 'formula' && c.formulaExpr);
      if (formulaCols.length > 0) {
        const rows = (next[field.id] as Array<Record<string, unknown>>).map((row) => {
          const updatedRow = { ...row };
          for (const fc of formulaCols) {
            const val = evaluateFormula(fc.formulaExpr, next, updatedRow, fc.precision ?? 2);
            if (val !== null && updatedRow[fc.id] !== val) {
              updatedRow[fc.id] = val;
              changed = true;
            }
          }
          return updatedRow;
        });
        next[field.id] = rows;
      }
    }
  }

  for (const field of fields) {
    if (field.type === 'formula' && field.formulaExpr) {
      const val = evaluateFormula(field.formulaExpr, next, undefined, field.precision ?? 2);
      if (val !== null && next[field.id] !== val) {
        next[field.id] = val;
        changed = true;
      }
    }
  }

  return changed ? next : values;
}

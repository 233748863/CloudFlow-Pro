/**
 * 安全的富文本/HTML 转纯文本与段落拆分工具。
 * 避免站内消息、模板预览直接暴露原始 HTML 标签（如 <p>...</p>），
 * 同时不使用 dangerouslySetInnerHTML，彻底杜绝 XSS 风险。
 */

const ENTITY_MAP: Record<string, string> = {
  '&nbsp;': ' ',
  '&amp;': '&',
  '&lt;': '<',
  '&gt;': '>',
  '&quot;': '"',
  '&#39;': "'",
  '&#x27;': "'",
};

function decodeHtmlEntities(input: string): string {
  return input.replace(/&(nbsp|amp|lt|gt|quot|#39|#x27);/gi, (match) => {
    const key = match.toLowerCase();
    return ENTITY_MAP[key] ?? match;
  });
}

/**
 * 将包含 HTML 标签的正文转为单行可读摘要（用于列表、表格、消息抽屉预览）。
 */
export function stripHtmlToText(raw?: string | null): string {
  if (!raw) return '';
  const withSpaces = raw
    .replace(/<\s*br\s*\/?>/gi, ' ')
    .replace(/<\/\s*(p|div|li|tr|h[1-6]|blockquote)\s*>/gi, ' ')
    .replace(/<[^>]+>/g, '');
  return decodeHtmlEntities(withSpaces).replace(/\s+/g, ' ').trim();
}

/**
 * 将包含 HTML 段落标签或换行的正文拆分为干净的段落数组（用于正文阅读区）。
 */
export function splitRichTextParagraphs(raw?: string | null): string[] {
  if (!raw) return [];
  const normalized = raw
    .replace(/\r\n/g, '\n')
    .replace(/<\s*br\s*\/?>/gi, '\n')
    .replace(/<\/\s*(p|div|li|tr|h[1-6]|blockquote)\s*>/gi, '\n')
    .replace(/<\s*(p|div|li|tr|h[1-6]|blockquote)(\s[^>]*)?>/gi, '\n')
    .replace(/<[^>]+>/g, '');
  return decodeHtmlEntities(normalized)
    .split('\n')
    .map((line) => line.replace(/[ \t]+/g, ' ').trim())
    .filter((line) => line.length > 0);
}

import * as React from 'react';
import DOMPurify from 'dompurify';
import { EditorContent, useEditor, type Editor, type JSONContent } from '@tiptap/react';
import StarterKit from '@tiptap/starter-kit';
import Placeholder from '@tiptap/extension-placeholder';
import TaskList from '@tiptap/extension-task-list';
import TaskItem from '@tiptap/extension-task-item';
import {
  IconAlertCircle,
  IconAlertTriangle,
  IconBold,
  IconChecklist,
  IconCode,
  IconCodeDots,
  IconH1,
  IconH2,
  IconH3,
  IconItalic,
  IconLink,
  IconList,
  IconListNumbers,
  IconMessageCircle,
  IconQuote,
  IconSearch,
  IconSeparator,
  IconSlash,
  IconStrikethrough,
  IconX,
} from '@tabler/icons-react';
import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { cn } from '@/lib/utils';
import {
  oaKbSpaceApi,
  type KbPageLinkTargetDTO,
  type KbPageSearchItemVO,
} from '@/services/oa/kbSpace';

export interface TiptapBlockChangePayload {
  contentJson: string;
  contentHtml: string;
  contentPlain: string;
  linkTargets: KbPageLinkTargetDTO[];
}

export interface TiptapBlockEditorProps {
  pageId?: number;
  spaceId?: number;
  contentJson?: string;
  contentHtml?: string;
  readOnly: boolean;
  canComment?: boolean;
  onChange?: (payload: TiptapBlockChangePayload) => void;
  onNavigatePage?: (targetPageId: number) => void;
  onRequestComment?: (quoteText: string) => void;
  className?: string;
}

interface SlashCommandItem {
  id: string;
  label: string;
  description: string;
  keywords: string;
  icon: React.ReactNode;
  run: (editor: Editor) => void;
}

const WIKI_TOKEN_REGEX = /\[\[(\d+)(?::([^\]]+))?\]\]/g;

function extractWikiTargets(text: string, html: string, currentPageId?: number): KbPageLinkTargetDTO[] {
  const seen = new Map<number, string>();
  const scan = (source: string) => {
    WIKI_TOKEN_REGEX.lastIndex = 0;
    let match = WIKI_TOKEN_REGEX.exec(source);
    while (match !== null) {
      const targetId = Number(match[1]);
      if (Number.isFinite(targetId) && targetId > 0 && targetId !== currentPageId) {
        const label = (match[2] ?? '').trim();
        if (!seen.has(targetId) || (!seen.get(targetId) && label)) {
          seen.set(targetId, label);
        }
      }
      match = WIKI_TOKEN_REGEX.exec(source);
    }
  };
  scan(text);
  scan(html);

  const dataIdRegex = /data-kb-page-id="(\d+)"/g;
  let dataMatch = dataIdRegex.exec(html);
  while (dataMatch !== null) {
    const targetId = Number(dataMatch[1]);
    if (Number.isFinite(targetId) && targetId > 0 && targetId !== currentPageId && !seen.has(targetId)) {
      seen.set(targetId, '');
    }
    dataMatch = dataIdRegex.exec(html);
  }

  return Array.from(seen.entries()).map(([targetPageId, linkLabel]) => ({
    targetPageId,
    linkLabel: linkLabel || undefined,
  }));
}

function parseInitialContent(contentJson?: string, contentHtml?: string): JSONContent | string {
  if (contentJson && contentJson.trim().startsWith('{')) {
    try {
      const parsed: unknown = JSON.parse(contentJson);
      if (parsed && typeof parsed === 'object' && 'type' in parsed) {
        return parsed as JSONContent;
      }
    } catch {
      // fall back to HTML
    }
  }
  return contentHtml?.trim() ? contentHtml : '<p></p>';
}

function enhanceWikiTokensInHtml(rawHtml: string): string {
  if (!rawHtml) return '';
  return rawHtml.replace(WIKI_TOKEN_REGEX, (_full, idStr: string, label?: string) => {
    const safeId = Number(idStr);
    if (!Number.isFinite(safeId) || safeId <= 0) return _full;
    const text = (label && label.trim()) ? label.trim() : `文档 #${safeId}`;
    return `<a href="#kb-page-${safeId}" data-kb-page-id="${safeId}" class="inline-flex items-center gap-1 rounded px-1.5 py-0.5 text-xs font-medium bg-primary/10 text-primary hover:underline no-underline">${text}</a>`;
  });
}

function sanitizeReadOnlyHtml(rawHtml: string): string {
  const transformed = enhanceWikiTokensInHtml(rawHtml);
  return DOMPurify.sanitize(transformed, {
    ALLOWED_TAGS: [
      'p', 'br', 'hr', 'div', 'span',
      'h1', 'h2', 'h3', 'h4',
      'strong', 'b', 'em', 'i', 'u', 's', 'del', 'mark',
      'ul', 'ol', 'li', 'label', 'input',
      'blockquote', 'pre', 'code',
      'a',
    ],
    ALLOWED_ATTR: [
      'href', 'title', 'target', 'rel', 'class',
      'data-kb-page-id', 'data-type', 'data-checked', 'data-callout',
      'type', 'checked', 'disabled',
    ],
    ALLOW_DATA_ATTR: true,
    FORBID_TAGS: ['script', 'style', 'iframe', 'object', 'embed', 'form'],
  });
}

export function TiptapBlockEditor({
  pageId,
  spaceId,
  contentJson,
  contentHtml,
  readOnly,
  canComment = false,
  onChange,
  onNavigatePage,
  onRequestComment,
  className,
}: TiptapBlockEditorProps) {
  const [slashOpen, setSlashOpen] = React.useState(false);
  const [slashFilter, setSlashFilter] = React.useState('');
  const [slashIndex, setSlashIndex] = React.useState(0);

  const [wikiOpen, setWikiOpen] = React.useState(false);
  const [wikiQuery, setWikiQuery] = React.useState('');
  const [wikiCandidates, setWikiCandidates] = React.useState<KbPageSearchItemVO[]>([]);
  const [wikiLoading, setWikiLoading] = React.useState(false);

  const [selectedQuote, setSelectedQuote] = React.useState('');
  const readContainerRef = React.useRef<HTMLDivElement>(null);
  const lastSyncKeyRef = React.useRef<string>('');

  const editor = useEditor({
    editable: !readOnly,
    extensions: [
      StarterKit.configure({
        heading: { levels: [1, 2, 3] },
      }),
      Placeholder.configure({
        placeholder: '输入正文内容，键入 / 唤起块级快捷命令，键入 [[ 插入双向文档链接…',
      }),
      TaskList,
      TaskItem.configure({
        nested: true,
      }),
    ],
    content: parseInitialContent(contentJson, contentHtml),
    editorProps: {
      attributes: {
        class: cn(
          'min-h-[380px] outline-none text-[14px] leading-7 text-foreground',
          '[&_h1]:mt-5 [&_h1]:mb-2.5 [&_h1]:text-2xl [&_h1]:font-bold [&_h1]:tracking-tight',
          '[&_h2]:mt-4 [&_h2]:mb-2 [&_h2]:text-xl [&_h2]:font-semibold',
          '[&_h3]:mt-3 [&_h3]:mb-1.5 [&_h3]:text-base [&_h3]:font-semibold',
          '[&_p]:my-2',
          '[&_ul]:my-2 [&_ul]:list-disc [&_ul]:pl-5',
          '[&_ol]:my-2 [&_ol]:list-decimal [&_ol]:pl-5',
          '[&_ul[data-type="taskList"]]:list-none [&_ul[data-type="taskList"]]:pl-0',
          '[&_li[data-type="taskItem"]]:flex [&_li[data-type="taskItem"]]:items-start [&_li[data-type="taskItem"]]:gap-2',
          '[&_blockquote]:my-3 [&_blockquote]:rounded-r-[8px] [&_blockquote]:border-l-4 [&_blockquote]:border-primary/60 [&_blockquote]:bg-muted/40 [&_blockquote]:px-3.5 [&_blockquote]:py-2 [&_blockquote]:text-foreground/90',
          '[&_pre]:my-3 [&_pre]:overflow-x-auto [&_pre]:rounded-[8px] [&_pre]:border [&_pre]:border-border [&_pre]:bg-muted/60 [&_pre]:p-3 [&_pre]:font-mono [&_pre]:text-xs',
          '[&_code]:rounded [&_code]:bg-muted [&_code]:px-1.5 [&_code]:py-0.5 [&_code]:font-mono [&_code]:text-xs',
          '[&_hr]:my-4 [&_hr]:border-border',
        ),
      },
    },
    onUpdate: ({ editor: currentEditor }) => {
      if (readOnly) return;
      const html = currentEditor.getHTML();
      const plain = currentEditor.getText();
      const json = JSON.stringify(currentEditor.getJSON());
      onChange?.({
        contentJson: json,
        contentHtml: html,
        contentPlain: plain,
        linkTargets: extractWikiTargets(plain, html, pageId),
      });

      // 检测光标前是否刚刚键入 "/" 或 "[["
      const { from } = currentEditor.state.selection;
      const beforeText = currentEditor.state.doc.textBetween(Math.max(0, from - 24), from, '\n', ' ');
      const wikiMatch = /\[\[([^\[\]\n]{0,20})$/.exec(beforeText);
      if (wikiMatch) {
        setSlashOpen(false);
        setWikiOpen(true);
        setWikiQuery(wikiMatch[1] ?? '');
        return;
      }
      const slashMatch = /(?:^|\s)\/([a-zA-Z0-9\u4e00-\u9fa5]{0,12})$/.exec(beforeText);
      if (slashMatch) {
        setWikiOpen(false);
        setSlashOpen(true);
        setSlashFilter(slashMatch[1] ?? '');
        setSlashIndex(0);
      } else {
        setSlashOpen(false);
      }
    },
  });

  // 同步只读切换
  React.useEffect(() => {
    if (editor && editor.isEditable === readOnly) {
      editor.setEditable(!readOnly);
    }
  }, [editor, readOnly]);

  // 切换页面时重载编辑器内容
  React.useEffect(() => {
    if (!editor) return;
    const syncKey = `${pageId ?? 'new'}::${readOnly ? 'ro' : 'ed'}::${contentJson ?? ''}::${contentHtml ?? ''}`;
    if (lastSyncKeyRef.current === syncKey) return;
    // 仅在切换页面或由只读切入编辑时刷新，避免打断用户输入光标
    const pagePrefix = `${pageId ?? 'new'}::${readOnly ? 'ro' : 'ed'}`;
    const prevPrefix = lastSyncKeyRef.current.split('::').slice(0, 2).join('::');
    if (prevPrefix !== pagePrefix) {
      editor.commands.setContent(parseInitialContent(contentJson, contentHtml), false);
      setSlashOpen(false);
      setWikiOpen(false);
    }
    lastSyncKeyRef.current = syncKey;
  }, [editor, pageId, readOnly, contentJson, contentHtml]);

  // 查询 [[ 双向链接候选文档
  React.useEffect(() => {
    if (!wikiOpen) return;
    let cancelled = false;
    const timer = window.setTimeout(() => {
      setWikiLoading(true);
      void oaKbSpaceApi
        .searchPages({ keyword: wikiQuery.trim() || undefined, limit: 12 })
        .then((items) => {
          if (!cancelled) {
            setWikiCandidates((items ?? []).filter((item) => item.pageId !== pageId));
          }
        })
        .catch(() => {
          if (!cancelled) setWikiCandidates([]);
        })
        .finally(() => {
          if (!cancelled) setWikiLoading(false);
        });
    }, 180);
    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
  }, [wikiOpen, wikiQuery, pageId, spaceId]);

  const removeTriggerChars = React.useCallback((currentEditor: Editor, triggerRegex: RegExp) => {
    const { from } = currentEditor.state.selection;
    const lookback = Math.max(0, from - 32);
    const slice = currentEditor.state.doc.textBetween(lookback, from, '\n', ' ');
    const match = triggerRegex.exec(slice);
    if (match && match[1] !== undefined) {
      const removeLen = match[1].length;
      currentEditor.chain().focus().deleteRange({ from: from - removeLen, to: from }).run();
    }
  }, []);

  const insertWikiLink = React.useCallback(
    (target: KbPageSearchItemVO) => {
      if (!editor) return;
      removeTriggerChars(editor, /(\[\[[^\[\]\n]{0,20})$/);
      const token = `[[${target.pageId}:${target.title}]] `;
      editor.chain().focus().insertContent(token).run();
      setWikiOpen(false);
      setWikiQuery('');
    },
    [editor, removeTriggerChars],
  );

  const slashCommands = React.useMemo<SlashCommandItem[]>(
    () => [
      {
        id: 'h1',
        label: '一级标题',
        description: '大章节标题（H1）',
        keywords: 'h1 heading title 标题 一级',
        icon: <IconH1 className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleHeading({ level: 1 }).run(),
      },
      {
        id: 'h2',
        label: '二级标题',
        description: '中节标题（H2）',
        keywords: 'h2 heading subtitle 标题 二级',
        icon: <IconH2 className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleHeading({ level: 2 }).run(),
      },
      {
        id: 'h3',
        label: '三级标题',
        description: '小节标题（H3）',
        keywords: 'h3 heading 标题 三级',
        icon: <IconH3 className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleHeading({ level: 3 }).run(),
      },
      {
        id: 'task',
        label: '任务勾选清单',
        description: '可交互待办复选框列表',
        keywords: 'task todo checklist 清单 待办 任务',
        icon: <IconChecklist className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleTaskList().run(),
      },
      {
        id: 'bullet',
        label: '无序列表',
        description: '要点圆点列表',
        keywords: 'ul bullet list 列表 无序',
        icon: <IconList className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleBulletList().run(),
      },
      {
        id: 'ordered',
        label: '有序列表',
        description: '编号步骤列表',
        keywords: 'ol ordered number 列表 有序 步骤',
        icon: <IconListNumbers className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleOrderedList().run(),
      },
      {
        id: 'quote',
        label: '引用块',
        description: '摘录政策条款或关键说明',
        keywords: 'quote blockquote 引用',
        icon: <IconQuote className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleBlockquote().run(),
      },
      {
        id: 'callout-info',
        label: '高亮提示块（信息）',
        description: '插入带提示标记的高亮说明块',
        keywords: 'callout info tip 提示 高亮',
        icon: <IconAlertCircle className="size-4 text-blue-600" stroke={1.75} />,
        run: (ed) =>
          ed
            .chain()
            .focus()
            .insertContent('<blockquote><p><strong>💡 提示：</strong>在此填写关键业务说明…</p></blockquote>')
            .run(),
      },
      {
        id: 'callout-warn',
        label: '高亮提示块（警示）',
        description: '插入风险与合规注意事项块',
        keywords: 'callout warn danger 警告 风险 提示',
        icon: <IconAlertTriangle className="size-4 text-amber-600" stroke={1.75} />,
        run: (ed) =>
          ed
            .chain()
            .focus()
            .insertContent('<blockquote><p><strong>⚠️ 注意事项：</strong>在此填写合规红线或操作警示…</p></blockquote>')
            .run(),
      },
      {
        id: 'code',
        label: '代码块',
        description: '等宽代码或配置片段块',
        keywords: 'code block 代码',
        icon: <IconCodeDots className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().toggleCodeBlock().run(),
      },
      {
        id: 'hr',
        label: '分割线',
        description: '划分文档章节',
        keywords: 'hr divider line 分割线',
        icon: <IconSeparator className="size-4" stroke={1.75} />,
        run: (ed) => ed.chain().focus().setHorizontalRule().run(),
      },
      {
        id: 'wikilink',
        label: '双向文档链接 [[',
        description: '检索并引用本租户可读知识文档',
        keywords: 'link wiki backlink 链接 引用 双向',
        icon: <IconLink className="size-4 text-primary" stroke={1.75} />,
        run: () => {
          setWikiOpen(true);
          setWikiQuery('');
        },
      },
    ],
    [],
  );

  const filteredSlashCommands = React.useMemo(() => {
    const q = slashFilter.trim().toLowerCase();
    if (!q) return slashCommands;
    return slashCommands.filter(
      (cmd) =>
        cmd.label.toLowerCase().includes(q) ||
        cmd.description.toLowerCase().includes(q) ||
        cmd.keywords.toLowerCase().includes(q),
    );
  }, [slashCommands, slashFilter]);

  const executeSlashCommand = React.useCallback(
    (cmd: SlashCommandItem) => {
      if (!editor) return;
      removeTriggerChars(editor, /(?:^|\s)(\/[a-zA-Z0-9\u4e00-\u9fa5]{0,12})$/);
      setSlashOpen(false);
      setSlashFilter('');
      cmd.run(editor);
    },
    [editor, removeTriggerChars],
  );

  const handleEditorKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if (slashOpen && filteredSlashCommands.length > 0) {
      if (e.key === 'ArrowDown') {
        e.preventDefault();
        setSlashIndex((prev) => (prev + 1) % filteredSlashCommands.length);
        return;
      }
      if (e.key === 'ArrowUp') {
        e.preventDefault();
        setSlashIndex((prev) => (prev - 1 + filteredSlashCommands.length) % filteredSlashCommands.length);
        return;
      }
      if (e.key === 'Enter') {
        e.preventDefault();
        const chosen = filteredSlashCommands[slashIndex] ?? filteredSlashCommands[0];
        if (chosen) executeSlashCommand(chosen);
        return;
      }
      if (e.key === 'Escape') {
        e.preventDefault();
        setSlashOpen(false);
      }
    } else if (wikiOpen && e.key === 'Escape') {
      e.preventDefault();
      setWikiOpen(false);
    }
  };

  // 只读态：DOMPurify 净化 HTML + 点击双向链接跳转 + 划词批注捕获
  const sanitizedReadHtml = React.useMemo(
    () => sanitizeReadOnlyHtml(contentHtml || ''),
    [contentHtml],
  );

  const handleReadClick = (e: React.MouseEvent<HTMLDivElement>) => {
    const target = e.target as HTMLElement | null;
    const anchor = target?.closest('a[data-kb-page-id], a[href^="#kb-page-"]') as HTMLAnchorElement | null;
    if (!anchor) return;
    e.preventDefault();
    const attrId = anchor.getAttribute('data-kb-page-id');
    const hrefMatch = /#kb-page-(\d+)/.exec(anchor.getAttribute('href') || '');
    const targetId = Number(attrId || hrefMatch?.[1] || 0);
    if (Number.isFinite(targetId) && targetId > 0) {
      onNavigatePage?.(targetId);
    }
  };

  const handleReadMouseUp = () => {
    if (!canComment) return;
    const sel = window.getSelection();
    const text = sel ? sel.toString().trim() : '';
    if (text.length >= 2 && readContainerRef.current && sel?.anchorNode) {
      if (readContainerRef.current.contains(sel.anchorNode)) {
        setSelectedQuote(text.slice(0, 300));
        return;
      }
    }
    setSelectedQuote('');
  };

  if (readOnly) {
    return (
      <div className={cn('relative flex flex-col gap-3', className)}>
        {canComment && selectedQuote ? (
          <div className="sticky top-2 z-20 flex items-center justify-between gap-2 rounded-[8px] border border-primary/30 bg-primary/5 px-3 py-2 text-xs shadow-sm backdrop-blur">
            <div className="min-w-0 flex-1 truncate text-foreground">
              <span className="font-medium text-primary">已选中片段：</span>
              <span className="italic text-muted-foreground">“{selectedQuote}”</span>
            </div>
            <div className="flex shrink-0 items-center gap-1.5">
              <Button
                size="xs"
                onClick={() => {
                  onRequestComment?.(selectedQuote);
                  setSelectedQuote('');
                }}
              >
                <IconMessageCircle className="size-3.5" stroke={1.75} />
                发起划词批注
              </Button>
              <Button size="xs" variant="ghost" onClick={() => setSelectedQuote('')}>
                <IconX className="size-3.5" stroke={1.75} />
              </Button>
            </div>
          </div>
        ) : null}

        {sanitizedReadHtml.trim() ? (
          <div
            ref={readContainerRef}
            onClick={handleReadClick}
            onMouseUp={handleReadMouseUp}
            className={cn(
              'min-h-[260px] text-[14px] leading-7 text-foreground',
              '[&_h1]:mt-5 [&_h1]:mb-2.5 [&_h1]:text-2xl [&_h1]:font-bold [&_h1]:tracking-tight',
              '[&_h2]:mt-4 [&_h2]:mb-2 [&_h2]:text-xl [&_h2]:font-semibold',
              '[&_h3]:mt-3 [&_h3]:mb-1.5 [&_h3]:text-base [&_h3]:font-semibold',
              '[&_p]:my-2',
              '[&_ul]:my-2 [&_ul]:list-disc [&_ul]:pl-5',
              '[&_ol]:my-2 [&_ol]:list-decimal [&_ol]:pl-5',
              '[&_ul[data-type="taskList"]]:list-none [&_ul[data-type="taskList"]]:pl-0',
              '[&_li[data-type="taskItem"]]:flex [&_li[data-type="taskItem"]]:items-start [&_li[data-type="taskItem"]]:gap-2',
              '[&_blockquote]:my-3 [&_blockquote]:rounded-r-[8px] [&_blockquote]:border-l-4 [&_blockquote]:border-primary/60 [&_blockquote]:bg-muted/40 [&_blockquote]:px-3.5 [&_blockquote]:py-2 [&_blockquote]:text-foreground/90',
              '[&_pre]:my-3 [&_pre]:overflow-x-auto [&_pre]:rounded-[8px] [&_pre]:border [&_pre]:border-border [&_pre]:bg-muted/60 [&_pre]:p-3 [&_pre]:font-mono [&_pre]:text-xs',
              '[&_code]:rounded [&_code]:bg-muted [&_code]:px-1.5 [&_code]:py-0.5 [&_code]:font-mono [&_code]:text-xs',
              '[&_hr]:my-4 [&_hr]:border-border',
            )}
            dangerouslySetInnerHTML={{ __html: sanitizedReadHtml }}
          />
        ) : (
          <div className="rounded-[8px] border border-dashed border-border py-16 text-center text-xs text-muted-foreground">
            当前页面暂无正文内容，点击右上角「编辑」即可使用块级编辑器撰写
          </div>
        )}
      </div>
    );
  }

  return (
    <div
      className={cn('relative flex flex-col rounded-[10px] border border-border bg-card', className)}
      onKeyDown={handleEditorKeyDown}
    >
      {/* 块级编辑工具栏 */}
      <div className="flex flex-wrap items-center gap-1 border-b border-border bg-muted/30 px-2.5 py-1.5">
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('heading', { level: 1 }) ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleHeading({ level: 1 }).run()}
          title="一级标题"
        >
          <IconH1 className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('heading', { level: 2 }) ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleHeading({ level: 2 }).run()}
          title="二级标题"
        >
          <IconH2 className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('heading', { level: 3 }) ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleHeading({ level: 3 }).run()}
          title="三级标题"
        >
          <IconH3 className="size-3.5" stroke={1.75} />
        </Button>

        <div className="mx-1 h-4 w-px bg-border" />

        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('bold') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleBold().run()}
          title="加粗"
        >
          <IconBold className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('italic') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleItalic().run()}
          title="斜体"
        >
          <IconItalic className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('strike') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleStrike().run()}
          title="删除线"
        >
          <IconStrikethrough className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('code') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleCode().run()}
          title="行内代码"
        >
          <IconCode className="size-3.5" stroke={1.75} />
        </Button>

        <div className="mx-1 h-4 w-px bg-border" />

        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('bulletList') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleBulletList().run()}
          title="无序列表"
        >
          <IconList className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('orderedList') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleOrderedList().run()}
          title="有序列表"
        >
          <IconListNumbers className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('taskList') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleTaskList().run()}
          title="任务清单"
        >
          <IconChecklist className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('blockquote') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleBlockquote().run()}
          title="引用块"
        >
          <IconQuote className="size-3.5" stroke={1.75} />
        </Button>
        <Button
          type="button"
          size="xs"
          variant={editor?.isActive('codeBlock') ? 'default' : 'ghost'}
          onClick={() => editor?.chain().focus().toggleCodeBlock().run()}
          title="代码块"
        >
          <IconCodeDots className="size-3.5" stroke={1.75} />
        </Button>

        <div className="mx-1 h-4 w-px bg-border" />

        <Button
          type="button"
          size="xs"
          variant={slashOpen ? 'default' : 'outline'}
          onClick={() => {
            setWikiOpen(false);
            setSlashOpen((prev) => !prev);
            setSlashFilter('');
            setSlashIndex(0);
          }}
        >
          <IconSlash className="size-3.5" stroke={1.75} />
          块命令
        </Button>
        <Button
          type="button"
          size="xs"
          variant={wikiOpen ? 'default' : 'outline'}
          onClick={() => {
            setSlashOpen(false);
            setWikiOpen((prev) => !prev);
            setWikiQuery('');
          }}
        >
          <IconLink className="size-3.5" stroke={1.75} />
          插入双向链接 [[
        </Button>
      </div>

      {/* Slash / 快捷命令浮层 */}
      {slashOpen ? (
        <div className="z-30 mx-3 mt-2 rounded-[10px] border border-border bg-popover p-2 shadow-lg">
          <div className="mb-1.5 flex items-center justify-between px-1">
            <span className="text-[11px] font-semibold text-muted-foreground">
              Slash 块级命令 {slashFilter ? `· 筛选 "${slashFilter}"` : '（上下键选择，回车插入）'}
            </span>
            <Button type="button" size="xs" variant="ghost" onClick={() => setSlashOpen(false)}>
              <IconX className="size-3.5" stroke={1.75} />
            </Button>
          </div>
          {filteredSlashCommands.length === 0 ? (
            <div className="py-4 text-center text-xs text-muted-foreground">无匹配命令</div>
          ) : (
            <div className="grid grid-cols-2 gap-1 sm:grid-cols-3">
              {filteredSlashCommands.map((cmd, idx) => (
                <button
                  key={cmd.id}
                  type="button"
                  onClick={() => executeSlashCommand(cmd)}
                  className={cn(
                    'flex cursor-pointer items-center gap-2 rounded-[7px] px-2.5 py-2 text-left transition-colors',
                    idx === slashIndex
                      ? 'bg-primary/10 text-primary'
                      : 'text-foreground hover:bg-muted',
                  )}
                >
                  <span className="shrink-0">{cmd.icon}</span>
                  <div className="min-w-0">
                    <div className="truncate text-xs font-medium">{cmd.label}</div>
                    <div className="truncate text-[11px] text-muted-foreground">{cmd.description}</div>
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>
      ) : null}

      {/* [[ 双向链接文档选择器浮层 */}
      {wikiOpen ? (
        <div className="z-30 mx-3 mt-2 rounded-[10px] border border-primary/30 bg-popover p-2.5 shadow-lg">
          <div className="mb-2 flex items-center gap-2">
            <div className="relative flex-1">
              <IconSearch
                className="pointer-events-none absolute left-2.5 top-2 size-3.5 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                value={wikiQuery}
                onChange={(e) => setWikiQuery(e.target.value)}
                placeholder="输入关键词检索当前租户可读文档，点击插入 [[双向链接]]…"
                className="h-8 pl-8 text-xs"
              />
            </div>
            <Button type="button" size="xs" variant="ghost" onClick={() => setWikiOpen(false)}>
              <IconX className="size-3.5" stroke={1.75} />
            </Button>
          </div>
          <div className="max-h-48 space-y-1 overflow-y-auto">
            {wikiLoading ? (
              <div className="py-4 text-center text-xs text-muted-foreground">正在检索可读文档…</div>
            ) : wikiCandidates.length === 0 ? (
              <div className="py-4 text-center text-xs text-muted-foreground">未找到可引用的知识文档</div>
            ) : (
              wikiCandidates.map((item) => (
                <button
                  key={item.pageId}
                  type="button"
                  onClick={() => insertWikiLink(item)}
                  className="flex w-full cursor-pointer items-center justify-between gap-2 rounded-[7px] px-2.5 py-1.5 text-left hover:bg-muted"
                >
                  <div className="min-w-0">
                    <div className="truncate text-xs font-medium text-foreground">{item.title}</div>
                    {item.snippet ? (
                      <div className="truncate text-[11px] text-muted-foreground">{item.snippet}</div>
                    ) : null}
                  </div>
                  <Badge tone="neutral">{item.spaceName || `空间#${item.spaceId}`}</Badge>
                </button>
              ))
            )}
          </div>
        </div>
      ) : null}

      {/* 正文编辑画布 */}
      <div className="p-4">
        <EditorContent editor={editor} />
      </div>
    </div>
  );
}

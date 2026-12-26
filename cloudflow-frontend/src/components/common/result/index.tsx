import React from 'react';
import { IconCheck, IconChevronDown, IconCopy } from '@tabler/icons-react';
import { toast } from '@/components/ui/toast';
import { copyToClipboard } from '@/utils/clipboard';
import { ResultPage } from '../ResultPage';

export const Result401: React.FC<{
  title?: string;
  subTitle?: string;
  extra?: React.ReactNode;
}> = (props) => <ResultPage status="401" {...props} />;

export const Result403: React.FC<{
  title?: string;
  subTitle?: string;
  extra?: React.ReactNode;
}> = (props) => <ResultPage status="403" {...props} />;

export const Result404: React.FC<{
  title?: string;
  subTitle?: string;
  extra?: React.ReactNode;
}> = (props) => <ResultPage status="404" {...props} />;

interface Result500Props {
  title?: string;
  subTitle?: string;
  error?: Error | null;
  showStack?: boolean;
  extra?: React.ReactNode;
}

export const Result500: React.FC<Result500Props> = ({
  title,
  subTitle,
  error,
  showStack = import.meta.env.DEV,
  extra,
}) => {
  const [copied, setCopied] = React.useState(false);

  // 业务可读文案优先，不将英文底层堆栈直接暴露为主副标题；技术诊断统一折叠收纳
  const diagnosticText = error
    ? [error.message, showStack ? error.stack : undefined].filter(Boolean).join('\n\n')
    : '';

  const details = diagnosticText ? (
    <div className="rounded-[11px] border border-border bg-[#F7F7F8] p-3 dark:bg-[#1B1B1F]">
      <div className="flex items-center justify-between gap-2">
        <details className="group w-full text-left">
          <summary className="flex cursor-pointer list-none items-center justify-between gap-2 text-xs font-medium text-muted-foreground transition-colors hover:text-foreground">
            <span className="inline-flex items-center gap-1.5">
              <IconChevronDown className="size-3.5 transition-transform group-open:rotate-180" stroke={1.8} />
              <span>展开技术诊断信息</span>
            </span>
            <button
              type="button"
              onClick={(e) => {
                e.preventDefault();
                const full = [
                  `路径：${typeof window !== 'undefined' ? window.location.href : ''}`,
                  `摘要：${error?.message || '未知异常'}`,
                  error?.stack ? `堆栈：\n${error.stack}` : '',
                ]
                  .filter(Boolean)
                  .join('\n');
                void copyToClipboard(full).then((ok) => {
                  if (ok) {
                    setCopied(true);
                    toast({ message: '诊断信息已复制', state: 'success' });
                    window.setTimeout(() => setCopied(false), 1800);
                  } else {
                    toast({ message: '复制诊断信息失败', state: 'error' });
                  }
                });
              }}
              className="inline-flex cursor-pointer items-center gap-1 rounded-[7px] border border-border bg-card px-2 py-1 text-[11px] font-medium text-foreground shadow-2xs transition-colors hover:bg-muted"
            >
              {copied ? <IconCheck size={12} /> : <IconCopy size={12} />}
              <span>{copied ? '已复制' : '复制诊断信息'}</span>
            </button>
          </summary>
          <pre className="mt-2.5 max-h-44 overflow-auto rounded-[8px] border border-border bg-card p-2.5 font-mono text-[11px] leading-relaxed whitespace-pre-wrap break-all text-muted-foreground">
            {diagnosticText}
          </pre>
        </details>
      </div>
    </div>
  ) : undefined;

  return (
    <ResultPage
      status="500"
      title={title}
      subTitle={subTitle}
      details={details}
      extra={extra}
    />
  );
};

export const ResultNetworkError: React.FC<{
  title?: string;
  subTitle?: string;
  extra?: React.ReactNode;
}> = (props) => <ResultPage status="network" {...props} />;

export { ResultPage } from '../ResultPage';
export type { ResultStatus } from '../ResultPage';

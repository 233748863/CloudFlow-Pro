import React from 'react';
import {
  IconAlertTriangle,
  IconArrowLeft,
  IconBan,
  IconCircleCheck,
  IconHome,
  IconLock,
  IconRefresh,
  IconSearchOff,
  IconServerOff,
  IconSparkles,
  IconWifiOff,
} from '@tabler/icons-react';
import { Button } from '@/components/ui/button';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { cn } from '@/utils/cn';

export type ResultStatus =
  | '401'
  | '403'
  | '404'
  | '500'
  | 'network'
  | 'success'
  | 'warning';

interface StatusConfig {
  icon: React.ComponentType<{ size?: number; stroke?: number; className?: string }>;
  code: string;
  tag: string;
  tone: BadgeTone;
  title: string;
  subTitle: string;
  hint: string;
}

const STATUS_MAP: Record<ResultStatus, StatusConfig> = {
  '401': {
    icon: IconLock,
    code: '401',
    tag: '会话已失效',
    tone: 'warning',
    title: '登录状态已过期',
    subTitle: '为保障企业数据安全，当前登录凭证已失效，请重新验证身份后继续办理业务。',
    hint: '系统已自动保留您的安全边界，重新登录即可恢复工作台。',
  },
  '403': {
    icon: IconBan,
    code: '403',
    tag: '权限受限',
    tone: 'danger',
    title: '暂无该页面访问权限',
    subTitle: '您当前所属角色或组织数据范围未授权查看此模块，如需开通请联系企业管理员。',
    hint: '您可返回上一页或回到综合工作台处理已授权业务。',
  },
  '404': {
    icon: IconSearchOff,
    code: '404',
    tag: '页面未找到',
    tone: 'neutral',
    title: '当前访问的页面不存在',
    subTitle: '目标路由可能已迁移或链接输入有误，请返回首页并通过左侧导航重新进入。',
    hint: '您也可以使用顶部全局搜索（Ctrl / ⌘ + K）快速定位功能入口。',
  },
  '500': {
    icon: IconServerOff,
    code: '500',
    tag: '运行异常',
    tone: 'danger',
    title: '页面加载遇到异常',
    subTitle: '当前视图渲染或数据响应中断，请先尝试刷新重试；如问题持续，可复制下方诊断信息反馈给管理员。',
    hint: '其他业务模块不受影响，您可随时返回首页继续处理其他事项。',
  },
  network: {
    icon: IconWifiOff,
    code: 'NETWORK',
    tag: '网络中断',
    tone: 'warning',
    title: '网络连接异常',
    subTitle: '当前无法连接到企业服务节点，请检查本地网络状态或稍后点击重试。',
    hint: '恢复连接后页面将重新同步最新业务数据。',
  },
  success: {
    icon: IconCircleCheck,
    code: 'OK',
    tag: '执行完成',
    tone: 'success',
    title: '操作已完成',
    subTitle: '本次业务请求已成功提交并生效。',
    hint: '您可返回工作台继续处理其他事项。',
  },
  warning: {
    icon: IconAlertTriangle,
    code: 'NOTICE',
    tag: '状态提醒',
    tone: 'warning',
    title: '需要注意当前状态',
    subTitle: '请核对业务前提条件后继续操作。',
    hint: '如有疑问请联系业务管理员确认配置。',
  },
};

interface ResultPageProps {
  status: ResultStatus;
  title?: string;
  subTitle?: string;
  extra?: React.ReactNode;
  details?: React.ReactNode;
  fullscreen?: boolean;
  className?: string;
}

const DefaultExtra: React.FC<{ status: ResultStatus }> = ({ status }) => {
  const back = () => window.history.back();
  const home = () => {
    window.location.href = '/dashboard';
  };
  const reload = () => window.location.reload();
  const login = () => {
    window.location.href = '/login';
  };

  if (status === '401') {
    return (
      <Button onClick={login}>
        <IconLock size={14} />
        重新登录
      </Button>
    );
  }
  if (status === '500' || status === 'network') {
    return (
      <>
        <Button onClick={reload}>
          <IconRefresh size={14} />
          重新加载
        </Button>
        <Button variant="outline" onClick={home}>
          <IconHome size={14} />
          返回工作台
        </Button>
      </>
    );
  }
  if (status === 'success' || status === 'warning') {
    return null;
  }
  return (
    <>
      <Button onClick={back}>
        <IconArrowLeft size={14} />
        返回上一页
      </Button>
      <Button variant="outline" onClick={home}>
        <IconHome size={14} />
        返回工作台
      </Button>
    </>
  );
};

export const ResultPage: React.FC<ResultPageProps> = ({
  status,
  title,
  subTitle,
  extra,
  details,
  fullscreen = false,
  className,
}) => {
  const cfg = STATUS_MAP[status];
  const Icon = cfg.icon;
  const currentPath = typeof window !== 'undefined' ? window.location.pathname : '';

  const container = fullscreen
    ? 'fixed inset-0 z-[60] flex items-center justify-center bg-[#F8F8F8] px-6 py-10 dark:bg-[#0E0E10]'
    : 'flex min-h-[70vh] w-full flex-1 items-center justify-center bg-[#F8F8F8] px-6 py-12 dark:bg-[#0E0E10]';

  const effectiveTitle = title ?? cfg.title;
  const effectiveSubTitle = subTitle ?? cfg.subTitle;

  return (
    <div data-slot="result-page" data-status={status} className={cn(container, className)}>
      <div className="w-full max-w-[540px] rounded-[22px] bg-[#EFEFEF] p-1.5 dark:bg-[#161618]">
        {/* 顶部灰托盘状态条 */}
        <div className="flex items-center justify-between px-3.5 py-2 text-xs">
          <div className="flex items-center gap-2 text-muted-foreground">
            <span className="flex size-5 items-center justify-center rounded-[6px] bg-card text-foreground shadow-[0_0_0_1px_var(--border)]">
              <IconSparkles className="size-3" stroke={1.9} />
            </span>
            <span className="font-medium text-foreground">CloudFlow Pro</span>
            <span className="text-border">/</span>
            <span className="font-mono text-[11px]">{cfg.code}</span>
          </div>
          <Badge tone={cfg.tone} dot>
            {cfg.tag}
          </Badge>
        </div>

        {/* 1:1 affectui 极简白卡主体 */}
        <div className="rounded-[17px] border border-[#E5E5E5] bg-card px-7 py-7 shadow-[0_1px_2px_rgba(0,0,0,0.05)] dark:border-[#2A2A2E]">
          <div className="flex items-start gap-4">
            <div className="flex size-11 shrink-0 items-center justify-center rounded-[12px] border border-[#E7E7EA] bg-[#F6F6F7] text-foreground dark:border-[#2D2D32] dark:bg-[#222226]">
              <Icon size={21} stroke={1.7} />
            </div>
            <div className="min-w-0 flex-1">
              <h1 className="text-[19px] font-semibold tracking-tight text-foreground">
                {effectiveTitle}
              </h1>
              {effectiveSubTitle ? (
                <p className="mt-1.5 text-[13px] leading-relaxed text-muted-foreground">
                  {effectiveSubTitle}
                </p>
              ) : null}
            </div>
          </div>

          {/* 辅助提示与当前路径 */}
          <div className="mt-5 flex flex-wrap items-center justify-between gap-2 rounded-[10px] border border-border bg-[#FAFAFA] px-3.5 py-2.5 text-[11.5px] text-muted-foreground dark:bg-[#1E1E22]">
            <span>{cfg.hint}</span>
            {currentPath ? (
              <span className="font-mono text-[11px] text-muted-foreground/80">{currentPath}</span>
            ) : null}
          </div>

          {details ? <div className="mt-4">{details}</div> : null}

          <div className="mt-6 flex flex-wrap items-center gap-2.5 border-t border-border pt-5">
            {extra ?? <DefaultExtra status={status} />}
          </div>
        </div>
      </div>
    </div>
  );
};

export default ResultPage;

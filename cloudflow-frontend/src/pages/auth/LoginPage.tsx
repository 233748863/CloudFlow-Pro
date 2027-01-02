import * as React from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import {
  IconBriefcase,
  IconBuilding,
  IconBuildingSkyscraper,
  IconCash,
  IconCheck,
  IconChevronDown,
  IconChevronRight,
  IconChevronsRight,
  IconEye,
  IconEyeOff,
  IconGitBranch,
  IconLoader2,
  IconLock,
  IconMail,
  IconMoon,
  IconRefresh,
  IconSearch,
  IconServer,
  IconShieldCheck,
  IconSun,
  IconUser,
  IconUsers,
  IconUsersGroup,
  IconX,
} from '@tabler/icons-react';
import { useAuth } from '@/context/AuthContext';
import { useTheme } from '@/context/ThemeContext';
import {
  fetchLegalDocument,
  fetchSliderCaptcha,
  getAuthBootstrap,
  loginSession,
  registerAccount,
  verifySessionTotp,
  verifySliderCaptcha,
  type AuthBootstrapData,
  type AuthTenantOption,
} from '@/services/auth/session';
import type { CaptchaResponse, LegalDocumentDetail } from '@/services/auth/session';
import { IntegrationBeam, type BeamTool } from '@/components/ui/integration-beam';
import { BrandMark, BrandWordmark } from '@/components/ui/brand-logo';
import { SegmentedControl } from '@/components/ui/segmented-control';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Checkbox } from '@/components/ui/checkbox';
import { Alert, AlertDescription } from '@/components/ui/alert';
import { Popover, PopoverContent, PopoverTrigger } from '@/components/ui/popover';
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  InputOTP,
  InputOTPGroup,
  InputOTPSeparator,
  InputOTPSlot,
} from '@/components/ui/input-otp';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { MobileServerConfigDialog } from '@/components/mobile';
import { consumePendingDeepLinkPath } from '@/services/desktop/desktopBridge';

const AUTH_BEAM_LEFT: BeamTool[] = [
  { name: '流程与审批', logo: <IconGitBranch className="size-6 text-[#171717] dark:text-[#EDEDED]" stroke={1.7} /> },
  { name: '客户经营 CRM', logo: <IconBuilding className="size-6 text-[#171717] dark:text-[#EDEDED]" stroke={1.7} /> },
  { name: '人力资源 HR', logo: <IconUsers className="size-6 text-[#171717] dark:text-[#EDEDED]" stroke={1.7} /> },
];

const AUTH_BEAM_RIGHT: BeamTool[] = [
  { name: '协同办公 OA', logo: <IconBriefcase className="size-6 text-[#171717] dark:text-[#EDEDED]" stroke={1.7} /> },
  { name: '回款与预算', logo: <IconCash className="size-6 text-[#171717] dark:text-[#EDEDED]" stroke={1.7} /> },
  { name: '安全与审计', logo: <IconShieldCheck className="size-6 text-[#171717] dark:text-[#EDEDED]" stroke={1.7} /> },
];

interface TenantPickerProps {
  tenants: AuthTenantOption[];
  value: string;
  onChange: (tenantCode: string) => void;
  disabled?: boolean;
  loading?: boolean;
}

function TenantCombobox({ tenants, value, onChange, disabled, loading }: TenantPickerProps) {
  const [open, setOpen] = React.useState(false);
  const [query, setQuery] = React.useState('');

  const selectedTenant = React.useMemo(
    () => tenants.find((item) => item.tenantCode === value) ?? null,
    [tenants, value],
  );

  const filteredTenants = React.useMemo(() => {
    const keyword = query.trim().toLowerCase();
    if (!keyword) return tenants;
    return tenants.filter(
      (item) =>
        item.tenantName.toLowerCase().includes(keyword) ||
        item.tenantCode.toLowerCase().includes(keyword),
    );
  }, [tenants, query]);

  return (
    <Popover
      open={open}
      onOpenChange={(next) => {
        setOpen(next);
        if (!next) setQuery('');
      }}
    >
      <PopoverTrigger
        disabled={disabled}
        data-slot="tenant-picker-trigger"
        className={cn(
          'focus-field inline-flex h-9 w-full cursor-pointer items-center justify-between gap-2 rounded-[6px] border border-input bg-card px-2.5 text-[13px] text-foreground transition-colors hover:border-slate-300 disabled:pointer-events-none disabled:opacity-50',
          open && 'border-primary ring-2 ring-primary/15',
        )}
      >
        <span className="flex min-w-0 flex-1 items-center gap-2">
          <IconBuildingSkyscraper className="size-4 shrink-0 text-slate-400" stroke={1.75} />
          <span className={cn('truncate', !selectedTenant && 'text-slate-400')}>
            {selectedTenant
              ? selectedTenant.tenantName
              : loading
                ? '正在加载企业列表…'
                : '请选择企业组织'}
          </span>
        </span>
        <span className="flex shrink-0 items-center gap-1.5">
          {selectedTenant ? (
            <span className="rounded-[4px] bg-slate-100 px-1.5 py-0.5 font-mono text-[11px] text-slate-500">
              {selectedTenant.tenantCode}
            </span>
          ) : null}
          <IconChevronDown
            className={cn(
              'size-3.5 text-slate-400 transition-transform duration-150',
              open && 'rotate-180 text-primary',
            )}
            stroke={1.75}
          />
        </span>
      </PopoverTrigger>

      <PopoverContent
        side="bottom"
        align="start"
        sideOffset={4}
        data-slot="tenant-picker-content"
        className="w-[var(--anchor-width)] max-w-[calc(100vw-32px)] overflow-hidden rounded-[8px] p-0"
      >
        <div className="border-b border-border bg-slate-50/70 p-2">
          <div className="relative">
            <IconSearch
              className="pointer-events-none absolute left-2.5 top-1/2 size-3.5 -translate-y-1/2 text-slate-400"
              stroke={1.75}
            />
            <Input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={`搜索企业名称或代码（共 ${tenants.length} 家）`}
              className="h-8 bg-card pl-8 text-xs"
              autoFocus
            />
          </div>
        </div>

        <div className="max-h-[216px] overflow-y-auto p-1">
          {filteredTenants.length === 0 ? (
            <div className="py-6 text-center text-xs text-muted-foreground">
              未找到匹配的企业组织
            </div>
          ) : (
            <div className="space-y-0.5">
              {filteredTenants.map((tenant) => {
                const active = tenant.tenantCode === value;
                return (
                  <button
                    key={tenant.tenantCode}
                    type="button"
                    onClick={() => {
                      onChange(tenant.tenantCode);
                      setOpen(false);
                      setQuery('');
                    }}
                    className={cn(
                      'flex h-8 w-full cursor-pointer items-center justify-between gap-2 rounded-[5px] px-2.5 text-left text-[13px] transition-colors',
                      active
                        ? 'bg-primary/10 font-medium text-primary'
                        : 'text-foreground hover:bg-muted',
                    )}
                  >
                    <span className="flex min-w-0 flex-1 items-center gap-1.5 truncate">
                      <span className="truncate">{tenant.tenantName}</span>
                      {tenant.platform ? (
                        <span className="shrink-0 rounded-[4px] bg-primary/15 px-1.5 py-0.5 text-[10px] font-medium text-primary">
                          平台总控
                        </span>
                      ) : null}
                    </span>
                    <span className="flex shrink-0 items-center gap-1.5">
                      <span
                        className={cn(
                          'font-mono text-[11px]',
                          active ? 'text-primary/80' : 'text-slate-400',
                        )}
                      >
                        {tenant.tenantCode}
                      </span>
                      <span className="inline-flex size-3.5 items-center justify-center">
                        {active ? <IconCheck className="size-3.5 text-primary" stroke={2.2} /> : null}
                      </span>
                    </span>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      </PopoverContent>
    </Popover>
  );
}

function extractErrorMessage(err: unknown, fallback: string): string {
  if (err && typeof err === 'object') {
    const record = err as {
      response?: { data?: { msg?: string; message?: string } };
      message?: string;
    };
    const serverMsg = record.response?.data?.msg || record.response?.data?.message;
    if (typeof serverMsg === 'string' && serverMsg.trim()) {
      return serverMsg.trim();
    }
    if (typeof record.message === 'string' && record.message.trim() && !record.message.startsWith('Request failed with status code')) {
      return record.message.trim();
    }
  }
  return fallback;
}

interface SliderModalProps {
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onVerified: (passToken: string) => void;
  mode?: 'login' | 'register';
}

type SliderStatus = 'idle' | 'verifying' | 'success' | 'fail';

const STAGE_WIDTH = 320;
const STAGE_HEIGHT = 160;
const HANDLE_SIZE = 36;
const BG_ORIGIN_WIDTH = 300;
const BG_ORIGIN_HEIGHT = 150;

function SliderCaptchaModal({ open, onOpenChange, onVerified, mode = 'login' }: SliderModalProps) {
  const [captcha, setCaptcha] = React.useState<CaptchaResponse | null>(null);
  const [loading, setLoading] = React.useState(false);
  const [status, setStatus] = React.useState<SliderStatus>('idle');
  const [dragging, setDragging] = React.useState(false);
  const [offsetX, setOffsetX] = React.useState(0);
  const [errorText, setErrorText] = React.useState('');
  const [naturalSize, setNaturalSize] = React.useState({
    width: BG_ORIGIN_WIDTH,
    height: BG_ORIGIN_HEIGHT,
  });

  const draggingRef = React.useRef(false);
  const startClientXRef = React.useRef(0);
  const originOffsetRef = React.useRef(0);
  const offsetRef = React.useRef(0);
  const timerRef = React.useRef<number | null>(null);

  const scaleX = STAGE_WIDTH / (naturalSize.width || BG_ORIGIN_WIDTH);
  const scaleY = STAGE_HEIGHT / (naturalSize.height || BG_ORIGIN_HEIGHT);
  const pieceRenderWidth = Math.round((captcha?.sliderWidth ?? 52) * scaleX);
  const pieceRenderHeight = Math.round((captcha?.sliderHeight ?? 52) * scaleY);
  const maxPieceTravel = Math.max(160, STAGE_WIDTH - pieceRenderWidth);
  // 轨道内部宽度 = STAGE_WIDTH - 2(左右边框) - 2(左右1px留边) - HANDLE_SIZE
  const maxHandleTravel = STAGE_WIDTH - HANDLE_SIZE - 4;
  const handleLeft = Math.round((offsetX / maxPieceTravel) * maxHandleTravel);

  const clearTimer = React.useCallback(() => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const loadCaptcha = React.useCallback(async () => {
    clearTimer();
    setLoading(true);
    setStatus('idle');
    setErrorText('');
    setDragging(false);
    draggingRef.current = false;
    setOffsetX(0);
    offsetRef.current = 0;
    setNaturalSize({ width: BG_ORIGIN_WIDTH, height: BG_ORIGIN_HEIGHT });
    try {
      const data = await fetchSliderCaptcha();
      setCaptcha(data);
    } catch (err) {
      setErrorText(extractErrorMessage(err, '安全拼图加载失败，请点击刷新重试'));
    } finally {
      setLoading(false);
    }
  }, [clearTimer]);

  React.useEffect(() => {
    if (open) {
      void loadCaptcha();
    } else {
      clearTimer();
    }
    return clearTimer;
  }, [open, loadCaptcha, clearTimer]);

  const verifyCurrentPosition = React.useCallback(
    async (currentPieceX: number) => {
      if (!captcha || status === 'verifying' || status === 'success') return;
      if (currentPieceX < 6) {
        setOffsetX(0);
        offsetRef.current = 0;
        return;
      }
      setStatus('verifying');
      setErrorText('');
      try {
        const backendX = Math.round(currentPieceX / scaleX);
        const res = await verifySliderCaptcha(captcha.uuid, backendX);
        if (res?.passToken) {
          setStatus('success');
          timerRef.current = window.setTimeout(() => {
            onVerified(res.passToken);
            onOpenChange(false);
          }, 420);
          return;
        }
        throw new Error('拼图未对齐，请重新拖动');
      } catch (err) {
        setStatus('fail');
        setErrorText(extractErrorMessage(err, '拼图未对齐，正在为您刷新'));
        timerRef.current = window.setTimeout(() => {
          void loadCaptcha();
        }, 720);
      }
    },
    [captcha, status, scaleX, onVerified, onOpenChange, loadCaptcha],
  );

  const handlePointerDown = (event: React.PointerEvent<HTMLButtonElement>) => {
    if (loading || status !== 'idle' || !captcha) return;
    event.preventDefault();
    draggingRef.current = true;
    setDragging(true);
    startClientXRef.current = event.clientX;
    originOffsetRef.current = offsetRef.current;
    event.currentTarget.setPointerCapture(event.pointerId);
  };

  const handlePointerMove = (event: React.PointerEvent<HTMLButtonElement>) => {
    if (!draggingRef.current) return;
    const delta = event.clientX - startClientXRef.current;
    // 将手柄位移精确等比映射到拼图行程，确保拖动末端与拼图右边界严格同步
    const pieceDelta = (delta / maxHandleTravel) * maxPieceTravel;
    const next = Math.max(0, Math.min(maxPieceTravel, originOffsetRef.current + pieceDelta));
    offsetRef.current = next;
    setOffsetX(next);
  };

  const handlePointerUp = (event: React.PointerEvent<HTMLButtonElement>) => {
    if (!draggingRef.current) return;
    draggingRef.current = false;
    setDragging(false);
    try {
      event.currentTarget.releasePointerCapture(event.pointerId);
    } catch {
      // ignore
    }
    void verifyCurrentPosition(offsetRef.current);
  };

  const handleTrackKeyDown = (event: React.KeyboardEvent<HTMLDivElement>) => {
    if (loading || status !== 'idle' || !captcha) return;
    if (event.key === 'ArrowRight') {
      event.preventDefault();
      const next = Math.min(maxPieceTravel, offsetRef.current + 6);
      offsetRef.current = next;
      setOffsetX(next);
    } else if (event.key === 'ArrowLeft') {
      event.preventDefault();
      const next = Math.max(0, offsetRef.current - 6);
      offsetRef.current = next;
      setOffsetX(next);
    } else if (event.key === 'Enter' || event.key === ' ') {
      event.preventDefault();
      void verifyCurrentPosition(offsetRef.current);
    }
  };

  const successActionText = mode === 'register' ? '验证通过，正在提交注册…' : '验证通过，正在登录…';
  const statusMeta =
    status === 'success'
      ? { text: '安全校验已完成', color: 'text-[var(--success)]' }
      : status === 'fail'
        ? { text: '拼图未对齐，正在刷新…', color: 'text-[var(--error)]' }
        : status === 'verifying'
          ? { text: '正在校验拼图位置…', color: 'text-primary' }
          : { text: '拖动滑块对齐拼图缺口', color: 'text-muted-foreground' };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[360px] p-0">
        <DialogHeader className="px-5 py-3.5">
          <DialogTitle className="text-[14px]">安全拼图验证</DialogTitle>
          <DialogDescription>
            {mode === 'register' ? '完成安全验证后即可提交账号注册' : '完成安全验证后即可登录统一工作台'}
          </DialogDescription>
        </DialogHeader>

        <div className="space-y-3 px-5 pb-5 pt-4">
          {/* 320x160 严格 2:1 拼图舞台（1:1 映射后端 300x150 坐标系） */}
          <div
            style={{ width: STAGE_WIDTH, height: STAGE_HEIGHT }}
            className={cn(
              'relative mx-auto overflow-hidden rounded-[8px] border bg-slate-900/5 transition-colors duration-200 select-none',
              status === 'success'
                ? 'border-[var(--success)]'
                : status === 'fail'
                  ? 'border-[var(--error)]'
                  : 'border-border',
            )}
          >
            {captcha?.bgImage ? (
              <>
                <img
                  src={captcha.bgImage}
                  alt="安全验证背景"
                  draggable={false}
                  onLoad={(e) => {
                    const img = e.currentTarget;
                    if (img.naturalWidth > 0 && img.naturalHeight > 0) {
                      setNaturalSize({ width: img.naturalWidth, height: img.naturalHeight });
                    }
                  }}
                  className="size-full object-fill"
                />
                <img
                  src={captcha.sliderImage}
                  alt="安全验证拼图块"
                  draggable={false}
                  style={{
                    top: `${Math.round((captcha.y || 0) * scaleY)}px`,
                    left: `${Math.round(offsetX)}px`,
                    width: `${pieceRenderWidth}px`,
                    height: `${pieceRenderHeight}px`,
                    transition: dragging ? 'none' : 'left 180ms cubic-bezier(0.22, 1, 0.36, 1)',
                  }}
                  className="pointer-events-none absolute z-10 drop-shadow-[0_4px_10px_rgba(15,23,42,0.35)]"
                />
              </>
            ) : (
              <div className="flex size-full flex-col items-center justify-center gap-2 bg-slate-50 text-xs text-muted-foreground">
                <IconLoader2 className={cn('size-5 text-primary', loading && 'animate-spin')} stroke={1.75} />
                <span>{loading ? '正在生成安全拼图…' : '点击右上角按钮重新获取'}</span>
              </div>
            )}

            {status !== 'success' ? (
              <button
                type="button"
                onClick={() => void loadCaptcha()}
                disabled={loading || status === 'verifying'}
                title="换一张拼图"
                aria-label="换一张拼图"
                className="absolute right-2 top-2 z-20 inline-flex size-7 cursor-pointer items-center justify-center rounded-[6px] border border-white/50 bg-white/90 text-slate-700 shadow-xs backdrop-blur-xs transition-colors hover:bg-white hover:text-primary disabled:pointer-events-none disabled:opacity-50"
              >
                <IconRefresh className={cn('size-3.5', loading && 'animate-spin')} stroke={1.8} />
              </button>
            ) : null}
          </div>

          {/* 精简状态提示条：验证中/通过/失败时隐藏右侧快捷键提示，避免视觉干扰 */}
          <div className="mx-auto flex h-4 w-[320px] items-center justify-between text-[11px]">
            <span className={cn('inline-flex items-center gap-1 font-medium no-underline', statusMeta.color)}>
              {status === 'verifying' ? <IconLoader2 className="size-3 animate-spin" stroke={2} /> : null}
              {status === 'success' ? <IconCheck className="size-3.5" stroke={2.4} /> : null}
              {status === 'fail' ? <IconX className="size-3.5" stroke={2.4} /> : null}
              <span>{statusMeta.text}</span>
            </span>
            {status === 'idle' ? <span className="text-slate-400">支持 ← → 与 Enter</span> : null}
          </div>

          {/* 40px 现代高质感滑块轨道：成功态切为整条验证通过横幅，消除半截进度与错位手柄 */}
          <div
            role="slider"
            tabIndex={0}
            aria-label="向右拖动滑块完成安全验证"
            aria-valuemin={0}
            aria-valuemax={Math.round(maxPieceTravel)}
            aria-valuenow={Math.round(offsetX)}
            onKeyDown={handleTrackKeyDown}
            style={{ width: STAGE_WIDTH }}
            className={cn(
              'relative mx-auto h-10 overflow-hidden rounded-[8px] border bg-slate-100/90 transition-colors duration-200 outline-none select-none focus-visible:ring-2 focus-visible:ring-primary/25',
              status === 'success'
                ? 'border-[var(--success)] bg-[var(--success-soft)]'
                : status === 'fail'
                  ? 'border-[var(--error)] bg-[var(--error-soft)]'
                  : dragging
                    ? 'border-primary/60 bg-slate-100'
                    : 'border-border',
            )}
          >
            {status === 'success' ? (
              <div className="flex size-full items-center justify-center gap-2 bg-emerald-500/12 text-xs font-medium text-[var(--success)]">
                <span className="inline-flex size-5 items-center justify-center rounded-full bg-[var(--success)] text-white">
                  <IconCheck className="size-3.5" stroke={2.6} />
                </span>
                <span>{successActionText}</span>
              </div>
            ) : (
              <>
                {/* 左侧进度高亮带：止于手柄中心线后方，杜绝圆角外露缝隙 */}
                <div
                  style={{
                    width: `${offsetX > 0 ? handleLeft + HANDLE_SIZE / 2 + 1 : 0}px`,
                    transition: dragging ? 'none' : 'width 180ms cubic-bezier(0.22, 1, 0.36, 1)',
                  }}
                  className={cn(
                    'pointer-events-none absolute inset-y-0 left-0',
                    status === 'fail' ? 'bg-red-500/16' : 'bg-primary/14',
                  )}
                />

                {/* 居中提示语：拖动开始后立即淡出，杜绝穿帮截断 */}
                <div
                  className={cn(
                    'pointer-events-none absolute inset-0 flex items-center justify-center pl-8 text-xs font-medium text-slate-500 transition-opacity duration-150',
                    offsetX > 4 || status !== 'idle' ? 'opacity-0' : 'opacity-100',
                  )}
                >
                  按住滑块向右拖动
                </div>

                {/* 36x36 正方形手柄（上下 1px 居中对齐） */}
                <button
                  type="button"
                  onPointerDown={handlePointerDown}
                  onPointerMove={handlePointerMove}
                  onPointerUp={handlePointerUp}
                  disabled={loading || status === 'verifying'}
                  style={{
                    left: `${handleLeft + 1}px`,
                    width: `${HANDLE_SIZE}px`,
                    height: `${HANDLE_SIZE}px`,
                    transition: dragging ? 'none' : 'left 180ms cubic-bezier(0.22, 1, 0.36, 1)',
                  }}
                  className={cn(
                    'absolute top-px z-10 inline-flex cursor-grab items-center justify-center rounded-[6px] border transition-colors active:cursor-grabbing disabled:pointer-events-none',
                    status === 'fail'
                      ? 'border-[var(--error)] bg-[var(--error)] text-white shadow-xs'
                      : dragging || status === 'verifying'
                        ? 'border-[#171717] bg-[#171717] text-white shadow-sm dark:border-[#FAFAFA] dark:bg-[#FAFAFA] dark:text-[#121213]'
                        : 'border-[#E5E5E5] bg-card text-muted-foreground shadow-xs hover:border-[#A3A3A3] hover:text-foreground dark:border-[#323237]',
                  )}
                  aria-label="拖动滑块"
                >
                  {status === 'verifying' ? (
                    <IconLoader2 className="size-4 animate-spin" stroke={2} />
                  ) : status === 'fail' ? (
                    <IconX className="size-4" stroke={2.4} />
                  ) : (
                    <IconChevronsRight className="size-4" stroke={2} />
                  )}
                </button>
              </>
            )}
          </div>

          {errorText ? (
            <Alert variant="error">
              <AlertDescription>{errorText}</AlertDescription>
            </Alert>
          ) : null}
        </div>
      </DialogContent>
    </Dialog>
  );
}

export interface LoginPageProps {
  initialMode?: 'login' | 'register';
}

export function LoginPage({ initialMode }: LoginPageProps = {}) {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, applySession } = useAuth();
  const { resolvedTheme, setThemeMode } = useTheme();

  const resolvedMode: 'login' | 'register' =
    initialMode ?? (location.pathname.endsWith('/register') ? 'register' : 'login');
  const [authMode, setAuthMode] = React.useState<'login' | 'register'>(resolvedMode);

  React.useEffect(() => {
    setAuthMode(resolvedMode);
    setErrorMsg('');
    setTotpChallenge(null);
    setTotpCode('');
  }, [resolvedMode]);

  const [bootstrap, setBootstrap] = React.useState<AuthBootstrapData | null>(null);
  const [loadingBootstrap, setLoadingBootstrap] = React.useState(true);
  const [tenantCode, setTenantCode] = React.useState('');
  const [username, setUsername] = React.useState('admin');
  const [email, setEmail] = React.useState('');
  const [password, setPassword] = React.useState('');
  const [confirmPassword, setConfirmPassword] = React.useState('');
  const [showPassword, setShowPassword] = React.useState(false);
  const [agreedLegal, setAgreedLegal] = React.useState(true);

  const [submitting, setSubmitting] = React.useState(false);
  const [errorMsg, setErrorMsg] = React.useState('');
  const [captchaModalOpen, setCaptchaModalOpen] = React.useState(false);

  const [totpChallenge, setTotpChallenge] = React.useState<{
    tempToken: string;
    maskedAccount: string;
  } | null>(null);
  const [totpCode, setTotpCode] = React.useState('');

  const [legalDocOpen, setLegalDocOpen] = React.useState(false);
  const [legalDoc, setLegalDoc] = React.useState<LegalDocumentDetail | null>(null);
  const [serverDialogOpen, setServerDialogOpen] = React.useState(false);
  const [bootstrapSeq, setBootstrapSeq] = React.useState(0);

  const switchMode = (nextMode: 'login' | 'register') => {
    if (nextMode === authMode) return;
    setAuthMode(nextMode);
    setErrorMsg('');
    setTotpChallenge(null);
    setTotpCode('');
    if (nextMode === 'register' && username === 'admin') {
      setUsername('');
    }
    navigate(nextMode === 'register' ? '/register' : '/login', { replace: true });
  };

  React.useEffect(() => {
    if (user) {
      const pendingPath = consumePendingDeepLinkPath();
      const defaultPath = user.platformAdmin && !user.impersonatingTenant ? '/system/tenant' : '/dashboard';
      navigate(pendingPath || defaultPath, { replace: true });
    }
  }, [user, navigate]);

  React.useEffect(() => {
    let active = true;
    setLoadingBootstrap(true);
    getAuthBootstrap()
      .then((data) => {
        if (!active) return;
        setBootstrap(data);
        const defaultCode = data.defaultTenantCode || data.tenants?.[0]?.tenantCode || '';
        setTenantCode(defaultCode);
      })
      .catch((err) => {
        if (!active) return;
        const rawMsg = extractErrorMessage(err, '');
        setErrorMsg(
          rawMsg && rawMsg !== 'Network Error'
            ? rawMsg
            : '当前未连接到企业服务器，请确认后端服务已启动，或点击「配置私有化服务器」修改连接地址',
        );
      })
      .finally(() => {
        if (active) setLoadingBootstrap(false);
      });
    return () => {
      active = false;
    };
  }, [bootstrapSeq]);

  const handleTenantChange = (nextTenantCode: string) => {
    setTenantCode(nextTenantCode);
    setErrorMsg('');
    if (!nextTenantCode) return;
    getAuthBootstrap(nextTenantCode)
      .then((data) => {
        setBootstrap((prev) =>
          prev
            ? {
                ...prev,
                legalRelease: data.legalRelease,
                passwordMinLength: data.passwordMinLength,
              }
            : data,
        );
      })
      .catch(() => {
        // 保持当前租户列表，不中断表单输入
      });
  };

  const handleOpenLegalDoc = async (docType: string) => {
    const releaseCode = bootstrap?.legalRelease?.releaseCode;
    if (!tenantCode || !releaseCode) return;
    try {
      const detail = await fetchLegalDocument(tenantCode, releaseCode, docType);
      setLegalDoc(detail);
      setLegalDocOpen(true);
    } catch {
      toast({ message: '加载协议全文失败', state: 'error' });
    }
  };

  const executeLogin = async (captchaPassToken: string) => {
    setSubmitting(true);
    setErrorMsg('');
    try {
      const result = await loginSession({
        tenantCode,
        username: username.trim(),
        password,
        captchaToken: captchaPassToken,
        legalReleaseCode: bootstrap?.legalRelease?.releaseCode,
      });
      if (result.requiresTotp && result.tempToken) {
        setTotpChallenge({
          tempToken: result.tempToken,
          maskedAccount: result.userEmailMasked || username.trim(),
        });
        setTotpCode('');
        return;
      }
      applySession(result);
      toast({
        message: `欢迎回来，${result.user?.nickName || result.user?.userName || username}`,
        state: 'success',
      });
      const pendingPath = consumePendingDeepLinkPath();
      navigate(pendingPath || '/dashboard', { replace: true });
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, '登录失败，请检查账号和密码'));
    } finally {
      setSubmitting(false);
    }
  };

  const executeRegister = async (captchaPassToken: string) => {
    setSubmitting(true);
    setErrorMsg('');
    try {
      await registerAccount({
        tenantCode,
        username: username.trim(),
        password,
        confirmPassword,
        email: email.trim() || undefined,
        captchaToken: captchaPassToken,
        legalReleaseCode: bootstrap?.legalRelease?.releaseCode,
      });
      toast({
        message: `账号 ${username.trim()} 注册成功，请登录进入工作台`,
        state: 'success',
      });
      setPassword('');
      setConfirmPassword('');
      setAuthMode('login');
      navigate('/login', { replace: true });
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, '注册失败，请检查填写信息后重试'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleFormSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    setErrorMsg('');
    if (!tenantCode) {
      setErrorMsg('请选择所属企业');
      return;
    }
    if (!username.trim() || !password) {
      setErrorMsg(authMode === 'register' ? '请填写工作账号与登录密码' : '请输入登录账号与密码');
      return;
    }
    if (authMode === 'register') {
      const minLen = bootstrap?.passwordMinLength ?? 8;
      if (password.length < minLen) {
        setErrorMsg(`登录密码长度不能少于 ${minLen} 位`);
        return;
      }
      if (password !== confirmPassword) {
        setErrorMsg('两次输入的密码不一致');
        return;
      }
      if (email.trim() && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim())) {
        setErrorMsg('请输入有效的企业邮箱格式');
        return;
      }
    }
    if (bootstrap?.legalRelease && !agreedLegal) {
      setErrorMsg('请先阅读并同意服务协议与隐私政策');
      return;
    }
    if (bootstrap?.captchaEnabled === false) {
      void (authMode === 'register' ? executeRegister('') : executeLogin(''));
      return;
    }
    setCaptchaModalOpen(true);
  };

  const handleTotpSubmit = async (codeValue: string) => {
    if (!totpChallenge || codeValue.length !== 6 || submitting) return;
    setSubmitting(true);
    setErrorMsg('');
    try {
      const result = await verifySessionTotp(totpChallenge.tempToken, codeValue);
      applySession(result);
      toast({ message: '双因素身份验证通过', state: 'success' });
      const pendingPath = consumePendingDeepLinkPath();
      navigate(pendingPath || '/dashboard', { replace: true });
    } catch (err) {
      setErrorMsg(extractErrorMessage(err, '动态验证码不正确，请重新输入'));
      setTotpCode('');
    } finally {
      setSubmitting(false);
    }
  };

  const tenants = bootstrap?.tenants ?? [];

  return (
    <div className="grid min-h-screen grid-cols-1 bg-[#F8F8F8] dark:bg-[#0E0E10] lg:grid-cols-12">
      {/* 左侧：1:1 affectui 极简黑白灰品牌与 IntegrationBeam 动态协同舞台 */}
      <div className="relative hidden flex-col justify-between border-r border-border bg-[#F4F4F4]/70 px-12 py-9 dark:bg-[#121214] lg:col-span-7 lg:flex">
        <div className="mx-auto flex w-full max-w-[560px] items-center justify-between">
          <BrandWordmark size="lg" subtitle="企业级一体化协同与经营平台" />
          <span className="inline-flex items-center gap-1.5 rounded-full border border-border bg-card px-2.5 py-1 text-[11px] font-medium text-muted-foreground shadow-[0_1px_2px_rgba(0,0,0,0.03)]">
            <span className="size-1.5 rounded-full bg-emerald-500" />
            多租户实时在线
          </span>
        </div>

        <div className="mx-auto my-auto flex w-full max-w-[560px] flex-col gap-6 py-6">
          {/* 1:1 affectui 双层灰托盘 + 原版 IntegrationBeam 动态光束场景 */}
          <div className="rounded-[22px] bg-[#E9E9EC] p-1.5 dark:bg-[#1A1A1E]">
            <div className="rounded-[17px] border border-[#E5E5E5] bg-card px-7 pb-6 pt-5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] dark:border-[#2A2A2E]">
              <div className="mb-4 flex items-center justify-between">
                <span className="text-xs font-medium text-foreground">业务域实时流转中枢</span>
                <span className="text-[11px] text-muted-foreground">悬停聚焦轨道 · 点击切换连接</span>
              </div>
              <IntegrationBeam
                left={AUTH_BEAM_LEFT}
                right={AUTH_BEAM_RIGHT}
                center={{
                  name: 'CloudFlow Pro',
                  logo: <BrandMark size={40} variant="glyph" />,
                }}
              />
            </div>
          </div>

          <div className="space-y-2">
            <h2 className="text-[24px] font-semibold leading-snug tracking-tight text-foreground">
              一体化企业协同与经营工作台
            </h2>
            <p className="text-[13px] leading-relaxed text-muted-foreground">
              将审批流转、客户全生命周期、日常办公与人力薪酬收敛在同一工作空间，支持多企业组织安全隔离与高密度实时办理。
            </p>
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div className="rounded-[14px] border border-[#E7E7EA] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#27272B]">
              <div className="mb-2 flex size-7 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-foreground dark:bg-[#26262A]">
                <IconShieldCheck className="size-4" stroke={1.7} />
              </div>
              <div className="text-[13px] font-medium text-foreground">多租户隔离</div>
              <div className="mt-0.5 text-[11px] leading-normal text-muted-foreground">
                组织级权限与全链路审计
              </div>
            </div>
            <div className="rounded-[14px] border border-[#E7E7EA] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#27272B]">
              <div className="mb-2 flex size-7 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-foreground dark:bg-[#26262A]">
                <IconGitBranch className="size-4" stroke={1.7} />
              </div>
              <div className="text-[13px] font-medium text-foreground">沉浸式审批</div>
              <div className="mt-0.5 text-[11px] leading-normal text-muted-foreground">
                同屏叠卡快批与流光拓扑
              </div>
            </div>
            <div className="rounded-[14px] border border-[#E7E7EA] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.03)] dark:border-[#27272B]">
              <div className="mb-2 flex size-7 items-center justify-center rounded-[8px] bg-[#F4F4F4] text-foreground dark:bg-[#26262A]">
                <IconUsersGroup className="size-4" stroke={1.7} />
              </div>
              <div className="text-[13px] font-medium text-foreground">客户 360 视图</div>
              <div className="mt-0.5 text-[11px] leading-normal text-muted-foreground">
                线索商机报价回款全闭环
              </div>
            </div>
          </div>
        </div>

        <div className="mx-auto flex w-full max-w-[560px] items-center justify-between text-xs text-muted-foreground">
          <span>© 2026 CloudFlow Pro</span>
          <span>统一身份认证与多租户中心</span>
        </div>
      </div>

      {/* 右侧：1:1 affectui 双层灰托盘登录 / 注册卡片 */}
      <div className="relative flex flex-col items-center justify-center px-6 py-10 lg:col-span-5">
        <div className="absolute right-6 top-6 flex items-center gap-2">
          <Button
            type="button"
            variant="outline"
            size="sm"
            onClick={() => setServerDialogOpen(true)}
            title="配置私有化企业服务器地址"
          >
            <IconServer className="mr-1.5 size-3.5 text-muted-foreground" stroke={1.75} />
            服务器
          </Button>
          <Button
            type="button"
            variant="outline"
            size="icon-sm"
            onClick={() => setThemeMode(resolvedTheme === 'dark' ? 'light' : 'dark')}
            aria-label={resolvedTheme === 'dark' ? '切换浅色外观' : '切换深色外观'}
            title={resolvedTheme === 'dark' ? '切换浅色外观' : '切换深色外观'}
          >
            {resolvedTheme === 'dark' ? (
              <IconSun className="size-4 text-muted-foreground" stroke={1.75} />
            ) : (
              <IconMoon className="size-4 text-muted-foreground" stroke={1.75} />
            )}
          </Button>
        </div>

        <div className="w-full max-w-[436px] rounded-[22px] bg-[#EFEFEF] p-1.5 dark:bg-[#161618]">
          <div className="rounded-[17px] border border-[#E5E5E5] bg-card p-7 shadow-[0_1px_2px_rgba(0,0,0,0.05)] dark:border-[#2A2A2E]">
            <div className="mb-6">
              <div className="mb-4 flex items-center lg:hidden">
                <BrandWordmark size="md" />
              </div>
              {!totpChallenge ? (
                <div className="mb-5">
                  <SegmentedControl<'login' | 'register'>
                    value={authMode}
                    onChange={switchMode}
                    className="w-full"
                    options={[
                      { value: 'login', label: '账号登录' },
                      { value: 'register', label: '注册账号' },
                    ]}
                  />
                </div>
              ) : null}
              <h1 className="text-[20px] font-semibold tracking-tight text-foreground">
                {totpChallenge
                  ? '二次动态验证码校验'
                  : authMode === 'register'
                    ? '注册企业工作账号'
                    : '账号密码登录'}
              </h1>
              <p className="mt-1 text-xs text-muted-foreground">
                {totpChallenge
                  ? `请输入验证器为 ${totpChallenge.maskedAccount} 生成的 6 位动态码`
                  : authMode === 'register'
                    ? '选择所属企业组织并创建个人工作账号'
                    : '请选择所属企业组织并输入工作账号进入工作台'}
              </p>
            </div>

            {errorMsg ? (
              <Alert variant="error" className="mb-4">
                <AlertDescription>{errorMsg}</AlertDescription>
              </Alert>
            ) : null}

            {totpChallenge ? (
              <div className="space-y-5">
                <div className="flex justify-center py-2">
                  <InputOTP
                    maxLength={6}
                    value={totpCode}
                    onChange={(val) => {
                      setTotpCode(val);
                      if (val.length === 6) {
                        void handleTotpSubmit(val);
                      }
                    }}
                    disabled={submitting}
                  >
                    <InputOTPGroup>
                      <InputOTPSlot index={0} className="w-11" />
                      <InputOTPSlot index={1} className="w-11" />
                      <InputOTPSlot index={2} className="w-11" />
                    </InputOTPGroup>
                    <InputOTPSeparator />
                    <InputOTPGroup>
                      <InputOTPSlot index={3} className="w-11" />
                      <InputOTPSlot index={4} className="w-11" />
                      <InputOTPSlot index={5} className="w-11" />
                    </InputOTPGroup>
                  </InputOTP>
                </div>

                <div className="flex items-center justify-between gap-2.5">
                  <Button
                    type="button"
                    variant="outline"
                    size="lg"
                    className="flex-1"
                    onClick={() => {
                      setTotpChallenge(null);
                      setTotpCode('');
                      setErrorMsg('');
                    }}
                  >
                    返回重登
                  </Button>
                  <Button
                    type="button"
                    size="lg"
                    className="flex-1"
                    disabled={totpCode.length !== 6 || submitting}
                    onClick={() => void handleTotpSubmit(totpCode)}
                  >
                    {submitting ? '验证中…' : '确认进入'}
                  </Button>
                </div>
              </div>
            ) : (
              <form onSubmit={handleFormSubmit} className="space-y-4">
                {/* 所属企业：同宽正下方展开 + 平台总控一键切换 */}
                {(() => {
                  const platformTenant = tenants.find((t) => t.platform);
                  const firstEnterpriseTenant = tenants.find((t) => !t.platform);
                  const isPlatformSelected = Boolean(platformTenant && tenantCode === platformTenant.tenantCode);
                  return (
                    <div className="space-y-1.5">
                      <div className="flex items-center justify-between gap-2">
                        <label className="block text-xs font-medium text-foreground">
                          {isPlatformSelected ? '平台总控空间' : '所属企业'}
                        </label>
                        {authMode === 'login' && platformTenant ? (
                          <button
                            type="button"
                            onClick={() => {
                              if (isPlatformSelected && firstEnterpriseTenant) {
                                handleTenantChange(firstEnterpriseTenant.tenantCode);
                                if (username === 'superadmin') setUsername('admin');
                              } else {
                                handleTenantChange(platformTenant.tenantCode);
                                if (!username.trim() || username === 'admin') setUsername('superadmin');
                              }
                            }}
                            className="inline-flex cursor-pointer items-center gap-1 text-[11px] font-medium text-primary hover:underline"
                          >
                            <IconShieldCheck className="size-3.5" stroke={1.8} />
                            {isPlatformSelected ? '切回企业空间登录' : '平台总控台登录'}
                          </button>
                        ) : null}
                      </div>
                      <TenantCombobox
                        tenants={authMode === 'register' ? tenants.filter((t) => !t.platform) : tenants}
                        value={tenantCode}
                        onChange={handleTenantChange}
                        disabled={loadingBootstrap || tenants.length === 0}
                        loading={loadingBootstrap}
                      />
                    </div>
                  );
                })()}

                {/* 工作账号 */}
                <div className="space-y-1.5">
                  <label htmlFor="login-username" className="block text-xs font-medium text-foreground">
                    工作账号
                  </label>
                  <div className="relative">
                    <IconUser
                      className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground"
                      stroke={1.75}
                    />
                    <Input
                      id="login-username"
                      controlSize="lg"
                      autoComplete="username"
                      value={username}
                      onChange={(e) => setUsername(e.target.value)}
                      placeholder="请输入工作账号（如 admin）"
                      className="pl-8"
                    />
                  </div>
                </div>

                {/* 企业邮箱（仅注册模式） */}
                {authMode === 'register' ? (
                  <div className="space-y-1.5">
                    <label htmlFor="register-email" className="block text-xs font-medium text-foreground">
                      企业邮箱 <span className="font-normal text-muted-foreground">（选填）</span>
                    </label>
                    <div className="relative">
                      <IconMail
                        className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground"
                        stroke={1.75}
                      />
                      <Input
                        id="register-email"
                        controlSize="lg"
                        type="email"
                        autoComplete="email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        placeholder="name@company.com"
                        className="pl-8"
                      />
                    </div>
                  </div>
                ) : null}

                {/* 登录密码 */}
                <div className="space-y-1.5">
                  <label htmlFor="login-password" className="block text-xs font-medium text-foreground">
                    {authMode === 'register' ? '设置密码' : '登录密码'}
                  </label>
                  <div className="relative">
                    <IconLock
                      className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground"
                      stroke={1.75}
                    />
                    <Input
                      id="login-password"
                      controlSize="lg"
                      type={showPassword ? 'text' : 'password'}
                      autoComplete={authMode === 'register' ? 'new-password' : 'current-password'}
                      value={password}
                      onChange={(e) => setPassword(e.target.value)}
                      placeholder={
                        authMode === 'register'
                          ? `至少 ${bootstrap?.passwordMinLength ?? 8} 位字符`
                          : '请输入登录密码'
                      }
                      className="pl-8 pr-9"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPassword((prev) => !prev)}
                      className="absolute right-2 top-1/2 inline-flex size-6 -translate-y-1/2 cursor-pointer items-center justify-center rounded-[5px] text-muted-foreground hover:bg-muted hover:text-foreground"
                      aria-label={showPassword ? '隐藏密码' : '显示密码'}
                    >
                      {showPassword ? (
                        <IconEyeOff className="size-4" stroke={1.75} />
                      ) : (
                        <IconEye className="size-4" stroke={1.75} />
                      )}
                    </button>
                  </div>
                </div>

                {/* 确认密码（仅注册模式） */}
                {authMode === 'register' ? (
                  <div className="space-y-1.5">
                    <label htmlFor="register-confirm-password" className="block text-xs font-medium text-foreground">
                      确认密码
                    </label>
                    <div className="relative">
                      <IconLock
                        className="pointer-events-none absolute left-2.5 top-1/2 size-4 -translate-y-1/2 text-muted-foreground"
                        stroke={1.75}
                      />
                      <Input
                        id="register-confirm-password"
                        controlSize="lg"
                        type={showPassword ? 'text' : 'password'}
                        autoComplete="new-password"
                        value={confirmPassword}
                        onChange={(e) => setConfirmPassword(e.target.value)}
                        placeholder="请再次输入密码"
                        className="pl-8"
                      />
                    </div>
                  </div>
                ) : null}

                {/* 法律协议勾选 */}
                {bootstrap?.legalRelease ? (
                  <div className="flex items-start gap-2 rounded-[10px] border border-border bg-[#FAFAFA] px-3 py-2.5 text-xs text-muted-foreground dark:bg-[#1E1E22]">
                    <Checkbox
                      id="legal-agree"
                      checked={agreedLegal}
                      onCheckedChange={(checked) => setAgreedLegal(Boolean(checked))}
                      className="mt-0.5"
                    />
                    <label htmlFor="legal-agree" className="leading-relaxed">
                      我已阅读并同意
                      {(bootstrap.legalRelease.documents ?? []).map((doc, idx) => (
                        <React.Fragment key={doc.docType}>
                          {idx > 0 ? '、' : ' '}
                          <button
                            type="button"
                            onClick={() => void handleOpenLegalDoc(doc.docType)}
                            className="cursor-pointer font-medium text-foreground underline decoration-border underline-offset-2 hover:decoration-foreground"
                          >
                            《{doc.title}》
                          </button>
                        </React.Fragment>
                      ))}
                    </label>
                  </div>
                ) : null}

                <Button
                  type="submit"
                  size="lg"
                  disabled={submitting || loadingBootstrap}
                  className="w-full"
                >
                  <span>
                    {submitting
                      ? authMode === 'register'
                        ? '正在提交注册…'
                        : '正在验证并进入工作台…'
                      : authMode === 'register'
                        ? '立即注册'
                        : '安全登录'}
                  </span>
                  <IconChevronRight className="size-4" stroke={2} />
                </Button>

                <div className="flex items-center justify-between border-t border-border pt-3 text-xs text-muted-foreground">
                  <span>
                    {authMode === 'register' ? '已有工作账号？' : '还没有工作账号？'}
                    <button
                      type="button"
                      onClick={() => switchMode(authMode === 'register' ? 'login' : 'register')}
                      className="ml-1 cursor-pointer font-medium text-foreground hover:underline"
                    >
                      {authMode === 'register' ? '返回登录' : '立即注册'}
                    </button>
                  </span>
                  <span className="text-[11px] text-muted-foreground">
                    密码 ≥{bootstrap?.passwordMinLength ?? 8} 位
                  </span>
                </div>
              </form>
            )}
          </div>
        </div>
      </div>

      {/* 滑块验证码浮层 */}
      <SliderCaptchaModal
        open={captchaModalOpen}
        onOpenChange={setCaptchaModalOpen}
        mode={authMode}
        onVerified={(token) =>
          void (authMode === 'register' ? executeRegister(token) : executeLogin(token))
        }
      />

      {/* 协议全文预览弹窗 */}
      <Dialog open={legalDocOpen} onOpenChange={setLegalDocOpen}>
        <DialogContent className="w-[620px]">
          <DialogHeader>
            <DialogTitle>{legalDoc?.title || '法律协议'}</DialogTitle>
            <DialogDescription>
              版本 {legalDoc?.version || '-'} · 发布批次 {legalDoc?.releaseCode || '-'}
            </DialogDescription>
          </DialogHeader>
          <div className="max-h-[60vh] overflow-y-auto px-5 py-4 text-xs leading-relaxed whitespace-pre-wrap text-slate-700">
            {legalDoc?.content || '暂无正文内容'}
          </div>
        </DialogContent>
      </Dialog>

      <MobileServerConfigDialog
        open={serverDialogOpen}
        onOpenChange={setServerDialogOpen}
        onSaved={(profile) => {
          if (profile.defaultTenantCode) {
            setTenantCode(profile.defaultTenantCode);
          }
          setErrorMsg('');
          setBootstrapSeq((n) => n + 1);
        }}
      />
    </div>
  );
}

export default LoginPage;

import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { IconArrowBackUp, IconLock, IconShieldCheck, IconShieldLock } from '@tabler/icons-react';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Badge } from '@/components/ui/badge';
import { toast } from '@/components/ui/toast';
import { useAuth } from '@/context/AuthContext';
import {
  getPlatformAccessState,
  reauthenticatePlatformAccess,
  type PlatformAccessStateVO,
} from '@/services/system/platformAccess';
import { getErrorMessage } from '@/utils/errorMessage';

export function usePlatformAccess() {
  const query = useQuery({
    queryKey: ['platform', 'access', 'state'],
    queryFn: getPlatformAccessState,
    staleTime: 30_000,
    retry: false,
  });

  const state = query.data;
  const isVerified = Boolean(state?.configured && state?.verified);

  return {
    ...query,
    state,
    isVerified,
  };
}

interface PlatformAccessGateProps {
  title: string;
  state?: PlatformAccessStateVO;
  loading?: boolean;
  error?: unknown;
  onVerified?: () => void;
  children: React.ReactNode;
}

export function PlatformAccessGate({
  title,
  state,
  loading,
  error,
  onVerified,
  children,
}: PlatformAccessGateProps) {
  const { user, switchTenant } = useAuth();
  const queryClient = useQueryClient();
  const [password, setPassword] = React.useState('');
  const [totpCode, setTotpCode] = React.useState('');
  const [returningPlatform, setReturningPlatform] = React.useState(false);

  const handleReturnToPlatform = async () => {
    if (!user?.platformTenantId) return;
    setReturningPlatform(true);
    try {
      await switchTenant(user.platformTenantId);
    } finally {
      setReturningPlatform(false);
    }
  };

  const authMutation = useMutation({
    mutationFn: () =>
      reauthenticatePlatformAccess({
        password,
        totpCode: state?.totpRequired ? totpCode.trim() : undefined,
      }),
    onSuccess: async (nextState) => {
      setPassword('');
      setTotpCode('');
      queryClient.setQueryData(['platform', 'access', 'state'], nextState);
      toast.success('平台管理身份核验通过，5 分钟内有效');
      onVerified?.();
    },
    onError: (err) => toast.error(getErrorMessage(err, '身份核验失败，请检查账号密码')),
  });

  if (user?.impersonatingTenant && user?.platformTenantId) {
    return (
      <div className="flex flex-1 items-center justify-center p-6">
        <Card className="w-full max-w-md">
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm">
              <IconShieldCheck className="size-4 text-primary" />
              当前处于企业托管排障视图
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3 text-xs text-muted-foreground">
            <p>
              您当前正在托管查看「{user.tenantName || `租户 #${user.tenantId}`}」。「{title}」属于平台级治理功能，需先返回「{user.platformTenantName || '云流平台总控台'}」后操作。
            </p>
            <Button size="sm" disabled={returningPlatform} onClick={() => void handleReturnToPlatform()}>
              <IconArrowBackUp className="size-3.5" />
              {returningPlatform ? '正在返回…' : `返回${user.platformTenantName || '云流平台总控台'}`}
            </Button>
          </CardContent>
        </Card>
      </div>
    );
  }

  if (loading && !state) {
    return (
      <div className="flex flex-1 items-center justify-center p-8 text-xs text-muted-foreground">
        正在检查平台管理身份状态…
      </div>
    );
  }

  if (error && !state) {
    return (
      <div className="flex flex-1 items-center justify-center p-6">
        <Card className="w-full max-w-md">
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm">
              <IconShieldLock className="size-4 text-destructive" />
              无法访问「{title}」
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-3 text-xs text-muted-foreground">
            <p>{getErrorMessage(error, '当前账号暂不具备平台管理身份')}</p>
            <Button size="sm" variant="outline" onClick={() => void queryClient.invalidateQueries({ queryKey: ['platform', 'access', 'state'] })}>
              重新检测
            </Button>
          </CardContent>
        </Card>
      </div>
    );
  }

  if (state && !state.configured) {
    return (
      <div className="flex flex-1 items-center justify-center p-6">
        <Card className="w-full max-w-md">
          <CardHeader className="pb-2">
            <CardTitle className="flex items-center gap-2 text-sm">
              <IconLock className="size-4 text-amber-600" />
              平台管理身份尚未配置
            </CardTitle>
          </CardHeader>
          <CardContent className="space-y-2 text-xs text-muted-foreground">
            <p>{state.message || '当前环境未启用平台管理身份，相关功能已安全停用。'}</p>
            <p>请联系系统运维在认证服务配置管理租户与平台管理员账号后重试。</p>
          </CardContent>
        </Card>
      </div>
    );
  }

  if (state && !state.verified) {
    return (
      <div className="flex flex-1 items-center justify-center p-6">
        <Card className="w-full max-w-md">
          <CardHeader className="pb-2">
            <div className="flex items-center justify-between gap-2">
              <CardTitle className="flex items-center gap-2 text-sm">
                <IconShieldCheck className="size-4 text-primary" />
                平台高敏操作二次身份核验
              </CardTitle>
              <Badge tone="info">5 分钟有效</Badge>
            </div>
          </CardHeader>
          <CardContent>
            <form
              className="space-y-3 text-xs"
              onSubmit={(e) => {
                e.preventDefault();
                if (!password.trim()) {
                  toast.error('请输入当前登录密码');
                  return;
                }
                authMutation.mutate();
              }}
            >
              <p className="text-muted-foreground">
                「{title}」属于平台级高敏管理功能，请输入当前登录账号密码完成身份复核后继续。
              </p>
              <div className="space-y-1">
                <label className="font-medium text-muted-foreground">当前登录密码 *</label>
                <Input
                  type="password"
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="请输入当前账号密码"
                />
              </div>
              {state.totpRequired ? (
                <div className="space-y-1">
                  <label className="font-medium text-muted-foreground">动态口令 (6 位验证码) *</label>
                  <Input
                    inputMode="numeric"
                    maxLength={6}
                    value={totpCode}
                    onChange={(e) => setTotpCode(e.target.value)}
                    placeholder="请输入 6 位动态验证码"
                  />
                </div>
              ) : null}
              <div className="flex justify-end pt-1">
                <Button type="submit" size="sm" disabled={authMutation.isPending || !password.trim()}>
                  {authMutation.isPending ? '验证中…' : '验证并进入'}
                </Button>
              </div>
            </form>
          </CardContent>
        </Card>
      </div>
    );
  }

  return <>{children}</>;
}

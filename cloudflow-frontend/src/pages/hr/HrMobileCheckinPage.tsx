import * as React from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import {
  IconAlertTriangle,
  IconCamera,
  IconCheck,
  IconClockCheck,
  IconCurrentLocation,
  IconExternalLink,
  IconLoader2,
  IconMapPin,
  IconRefresh,
  IconShieldCheck,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { Card } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Input } from '@/components/ui/input';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { hrEssApi, type HrEssCheckinRecordVO } from '@/services/hr/ess';
import { isTauriRuntime } from '@/services/desktopConfig';
import { getErrorMessage } from '@/utils/errorMessage';
import {
  attendanceLocationMessage,
  calculateDistanceMeters,
  compressAttendancePhoto,
  locateForAttendance,
  outsidePolicyLabel,
  validateAttendancePhoto,
} from '@/utils/attendanceCheckin';

interface LocatedCoords {
  latitude: number;
  longitude: number;
  accuracy: number;
  locatedAt: number;
}

export default function HrMobileCheckinPage() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [nowMs, setNowMs] = React.useState<number>(() => Date.now());
  const [serverOffsetMs, setServerOffsetMs] = React.useState<number>(0);
  const [locationState, setLocationState] = React.useState<'idle' | 'locating' | 'ready' | 'error'>('idle');
  const [coords, setCoords] = React.useState<LocatedCoords | null>(null);
  const [locationError, setLocationError] = React.useState<string>('');
  const [locationName, setLocationName] = React.useState<string>('');
  const [remark, setRemark] = React.useState<string>('');
  const [photo, setPhoto] = React.useState<{ fileId: number; fileName: string } | null>(null);

  const todayQuery = useQuery({
    queryKey: ['hr', 'ess', 'today-attendance'],
    queryFn: hrEssApi.getTodayAttendance,
    staleTime: 15_000,
  });

  React.useEffect(() => {
    const serverStr = todayQuery.data?.serverTime;
    if (!serverStr) return;
    const parsed = Date.parse(serverStr.replace(' ', 'T'));
    if (Number.isFinite(parsed)) {
      setServerOffsetMs(parsed - Date.now());
    }
  }, [todayQuery.data?.serverTime]);

  React.useEffect(() => {
    const timer = window.setInterval(() => setNowMs(Date.now()), 1000);
    return () => window.clearInterval(timer);
  }, []);

  const requestLocation = React.useCallback(async () => {
    setLocationState('locating');
    setLocationError('');
    try {
      const pos = await locateForAttendance();
      const next: LocatedCoords = {
        latitude: Number(pos.coords.latitude.toFixed(7)),
        longitude: Number(pos.coords.longitude.toFixed(7)),
        accuracy: Math.round(pos.coords.accuracy || 0),
        locatedAt: Date.now(),
      };
      setCoords(next);
      setLocationState('ready');
      setLocationName((prev) => prev.trim() || `GPS (${next.latitude.toFixed(5)}, ${next.longitude.toFixed(5)})`);
    } catch (error) {
      setCoords(null);
      setLocationState('error');
      setLocationError(error instanceof Error ? error.message : '定位获取失败');
    }
  }, []);

  React.useEffect(() => {
    void requestLocation();
  }, [requestLocation]);

  const uploadPhotoMutation = useMutation({
    mutationFn: async (rawFile: File) => {
      const compressed = await compressAttendancePhoto(rawFile);
      const err = validateAttendancePhoto(compressed);
      if (err) {
        throw new Error(err);
      }
      return hrEssApi.uploadAttendancePhoto(compressed);
    },
    onSuccess: (res) => {
      setPhoto(res);
      toast.success(`照片「${res.fileName}」上传成功`);
    },
    onError: (err) => {
      toast.error(getErrorMessage(err, '打卡照片上传失败'));
    },
  });

  const geofence = todayQuery.data?.geofence;
  const distanceMeters = React.useMemo(() => {
    if (!geofence?.enabled || !coords || geofence.latitude == null || geofence.longitude == null) {
      return null;
    }
    return calculateDistanceMeters(coords.latitude, coords.longitude, geofence.latitude, geofence.longitude);
  }, [coords, geofence]);

  const insideFence = React.useMemo(() => {
    if (!geofence?.enabled) return true;
    if (distanceMeters === null || geofence.radiusMeters == null) return false;
    return distanceMeters <= geofence.radiusMeters;
  }, [distanceMeters, geofence]);

  const outsidePolicy = geofence?.outsidePolicy ?? 'ALLOW_WITH_FLAG';
  const needRemark = Boolean(geofence?.enabled && !insideFence && outsidePolicy === 'REQUIRE_OUTSIDE_REMARK');
  const needPhoto = Boolean(
    geofence?.requirePhotoAlways ||
      (geofence?.enabled && !insideFence && outsidePolicy === 'REQUIRE_OUTSIDE_REMARK' && geofence.requirePhotoWhenOutside),
  );
  const isBlocked = Boolean(geofence?.enabled && !insideFence && outsidePolicy === 'BLOCK');

  const checkins: HrEssCheckinRecordVO[] = todayQuery.data?.checkins ?? [];
  const hasCheckedIn = checkins.some((item) => item.logType === 'IN');
  const primaryLogType: 'IN' | 'OUT' = hasCheckedIn ? 'OUT' : 'IN';

  const checkinMutation = useMutation({
    mutationFn: (logType: 'IN' | 'OUT') => {
      if (isBlocked) {
        throw new Error('当前规则开启强围栏管控，请进入允许范围后再打卡或提交外勤申请');
      }
      if (needRemark && remark.trim().length < 4) {
        throw new Error('当前位置不在考勤范围内，请填写不少于 4 个字的外勤说明');
      }
      if (needPhoto && !photo?.fileId) {
        throw new Error('当前打卡策略要求必须先拍摄并上传现场照片');
      }
      const today = todayQuery.data;
      const shiftId =
        logType === 'IN'
          ? today?.inShift?.shiftId ?? today?.shift?.shiftId
          : today?.outShift?.shiftId ?? today?.shift?.shiftId;
      const checkMethod = isTauriRuntime() ? 'APP' : coords ? 'GPS' : 'WEB';
      return hrEssApi.submitSelfCheckin({
        logType,
        shiftId,
        checkMethod,
        latitude: coords?.latitude,
        longitude: coords?.longitude,
        locationName: locationName.trim() || (coords ? '移动端 GPS 打卡' : '移动端无定位打卡'),
        photoFileId: photo?.fileId,
        remark: remark.trim() || undefined,
      });
    },
    onSuccess: (_id, logType) => {
      toast.success(logType === 'IN' ? '上班打卡成功' : '下班打卡成功');
      setRemark('');
      setPhoto(null);
      void todayQuery.refetch();
      void queryClient.invalidateQueries({ queryKey: ['hr', 'ess'] });
    },
    onError: (err) => {
      toast.error(getErrorMessage(err, '打卡提交失败'));
    },
  });

  const displayDate = new Date(nowMs + serverOffsetMs);
  const timeText = displayDate.toLocaleTimeString('zh-CN', { hour12: false });
  const activeShift = todayQuery.data?.shift ?? todayQuery.data?.inShift ?? todayQuery.data?.outShift;

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <PageHeader
        domain="hr"
        title="移动定位打卡"
        subtitle={todayQuery.data?.today ? `考勤日 ${todayQuery.data.today}` : '实时同步服务端考勤时钟'}
        actions={
          <Button
            type="button"
            variant="outline"
            size="sm"
            className="min-h-9"
            onClick={() => navigate('/hr/attendance-appeals')}
          >
            <IconExternalLink className="mr-1.5 size-3.5" stroke={1.75} />
            补卡/申诉
          </Button>
        }
      />

      <div className="mx-auto flex w-full max-w-xl flex-1 flex-col gap-3.5 p-3.5 sm:p-5">
        {/* 班次与定位状态卡片 */}
        <Card className="space-y-3 p-4">
          <div className="flex items-center justify-between gap-2">
            <div className="min-w-0">
              <div className="text-xs text-muted-foreground">今日所属班次</div>
              <div className="mt-0.5 truncate text-sm font-semibold text-foreground">
                {activeShift?.shiftName || '弹性/未排班'}
              </div>
              {activeShift?.startTime && activeShift?.endTime ? (
                <div className="mt-0.5 font-mono text-xs text-muted-foreground">
                  {String(activeShift.startTime).slice(11, 16)} ~ {String(activeShift.endTime).slice(11, 16)}
                </div>
              ) : null}
            </div>
            <Badge tone={geofence?.enabled ? (insideFence ? 'success' : 'warning') : 'info'}>
              {geofence?.enabled ? (insideFence ? '围栏内' : '围栏外') : '自由定位'}
            </Badge>
          </div>

          <div className="rounded-[10px] border border-border bg-muted/30 p-3 text-xs">
            <div className="flex items-center justify-between gap-2">
              <span className="flex items-center gap-1.5 font-medium text-foreground">
                {locationState === 'locating' ? (
                  <IconLoader2 className="size-4 animate-spin text-primary" />
                ) : insideFence && coords ? (
                  <IconShieldCheck className="size-4 text-emerald-600" />
                ) : (
                  <IconMapPin className="size-4 text-amber-600" />
                )}
                {locationState === 'locating'
                  ? '正在获取高精度位置…'
                  : locationState === 'ready' && coords
                    ? distanceMeters !== null && geofence?.radiusMeters
                      ? insideFence
                        ? `已在考勤范围内（距中心 ${distanceMeters} 米 / 允许 ${Math.round(geofence.radiusMeters)} 米）`
                        : `超出考勤范围（距中心 ${distanceMeters} 米 / 允许 ${Math.round(geofence.radiusMeters)} 米）`
                      : `已获取坐标（精度约 ±${coords.accuracy} 米）`
                    : locationError || '尚未获取定位'}
              </span>
              <Button
                type="button"
                variant="ghost"
                size="xs"
                onClick={() => void requestLocation()}
                disabled={locationState === 'locating'}
                className="min-h-8 shrink-0"
              >
                <IconRefresh className="mr-1 size-3.5" />
                重定位
              </Button>
            </div>

            {geofence?.enabled ? (
              <div className="mt-1.5 text-[11px] text-muted-foreground">
                风控策略：{outsidePolicyLabel(outsidePolicy)}
              </div>
            ) : null}

            {locationState === 'error' && !isBlocked ? (
              <div className="mt-1.5 flex items-start gap-1.5 text-[11px] text-amber-700 dark:text-amber-400">
                <IconAlertTriangle className="mt-0.5 size-3.5 shrink-0" />
                <span>定位失败时仍可提交无位置打卡，系统将标记为位置异常供人事复核。</span>
              </div>
            ) : null}
          </div>
        </Card>

        {/* 中央圆形大按钮打卡区 */}
        <Card className="flex flex-col items-center gap-4 px-4 py-6">
          <div className="text-center">
            <div className="font-mono text-2xl font-semibold tracking-tight text-foreground tabular-nums">
              {timeText}
            </div>
            <div className="mt-1 text-xs text-muted-foreground">
              {isBlocked
                ? '当前处于围栏外且规则已开启强管控'
                : primaryLogType === 'IN'
                  ? '点击下方按钮完成今日上班打卡'
                  : '今日已打上班卡，点击完成下班打卡'}
            </div>
          </div>

          <button
            type="button"
            disabled={checkinMutation.isPending || isBlocked}
            onClick={() => checkinMutation.mutate(primaryLogType)}
            className={cn(
              'flex size-36 cursor-pointer flex-col items-center justify-center rounded-full text-center shadow-lg transition-transform active:scale-[0.97] disabled:cursor-not-allowed disabled:opacity-50',
              isBlocked
                ? 'bg-muted text-muted-foreground shadow-none'
                : insideFence
                  ? 'bg-[var(--aui-primary)] text-[var(--aui-on-primary)]'
                  : 'bg-amber-600 text-white',
            )}
          >
            {checkinMutation.isPending ? (
              <IconLoader2 className="size-7 animate-spin" />
            ) : (
              <IconClockCheck className="size-7" stroke={1.8} />
            )}
            <span className="mt-1.5 text-base font-semibold">
              {primaryLogType === 'IN' ? '上班打卡' : '下班打卡'}
            </span>
            <span className="mt-0.5 text-[11px] opacity-85">
              {insideFence ? '正常范围' : isBlocked ? '禁止打卡' : '外勤/异常'}
            </span>
          </button>

          <div className="flex w-full items-center justify-center gap-2.5">
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="min-h-10 flex-1"
              disabled={checkinMutation.isPending || isBlocked}
              onClick={() => checkinMutation.mutate('IN')}
            >
              补打上班卡
            </Button>
            <Button
              type="button"
              variant="outline"
              size="sm"
              className="min-h-10 flex-1"
              disabled={checkinMutation.isPending || isBlocked}
              onClick={() => checkinMutation.mutate('OUT')}
            >
              打下班卡
            </Button>
          </div>
        </Card>

        {/* 地点说明、外勤备注与现场拍照 */}
        <Card className="space-y-3 p-4">
          <div className="space-y-1">
            <label className="text-xs font-medium text-foreground">打卡地点说明</label>
            <div className="relative">
              <IconCurrentLocation className="pointer-events-none absolute top-1/2 left-2.5 size-4 -translate-y-1/2 text-muted-foreground" />
              <Input
                value={locationName}
                onChange={(e) => setLocationName(e.target.value)}
                placeholder="如：总部研发大楼 / 客户拜访现场"
                className="min-h-10 pl-8 text-sm"
              />
            </div>
          </div>

          <div className="space-y-1">
            <label className="text-xs font-medium text-foreground">
              外勤/异常备注 {needRemark ? <span className="text-destructive">*（不少于4字）</span> : '（可选）'}
            </label>
            <Input
              value={remark}
              onChange={(e) => setRemark(e.target.value)}
              placeholder={needRemark ? '请填写外勤事由或客户名称（至少4字）' : '外勤或特殊情况说明（可选）'}
              className="min-h-10 text-sm"
            />
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
            <label className="inline-flex min-h-11 cursor-pointer items-center gap-2 rounded-[10px] border border-dashed border-border bg-muted/20 px-3.5 text-xs font-medium text-foreground transition-colors hover:border-primary hover:text-primary">
              <IconCamera className="size-4" stroke={1.75} />
              <span>
                {uploadPhotoMutation.isPending
                  ? '正在压缩上传…'
                  : photo
                    ? '重新拍摄照片'
                    : needPhoto
                      ? '拍摄现场照片（必填）'
                      : '拍摄打卡照片（可选）'}
              </span>
              <input
                type="file"
                accept="image/jpeg,image/png,image/webp"
                capture="environment"
                className="hidden"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  e.target.value = '';
                  if (file) uploadPhotoMutation.mutate(file);
                }}
              />
            </label>

            {photo ? (
              <Badge tone="success" className="max-w-[180px] gap-1 truncate">
                <IconCheck className="size-3 shrink-0" />
                {photo.fileName}
              </Badge>
            ) : null}
          </div>
        </Card>

        {/* 今日打卡流水 */}
        <Card className="space-y-2.5 p-4">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-foreground">今日打卡流水</h2>
            <span className="text-xs text-muted-foreground tabular-nums">共 {checkins.length} 条</span>
          </div>

          {checkins.length === 0 ? (
            <div className="rounded-[10px] border border-dashed border-border py-6 text-center text-xs text-muted-foreground">
              今日暂无打卡记录
            </div>
          ) : (
            <div className="space-y-2">
              {checkins.map((item) => (
                <div
                  key={item.checkinId}
                  className="flex items-start justify-between gap-2 rounded-[10px] border border-border bg-muted/20 p-3 text-xs"
                >
                  <div className="min-w-0 space-y-0.5">
                    <div className="flex items-center gap-2 font-medium text-foreground">
                      <Badge tone={item.logType === 'IN' ? 'info' : 'neutral'}>
                        {item.logType === 'IN' ? '上班' : '下班'}
                      </Badge>
                      <span className="font-mono tabular-nums">
                        {item.checkTime ? String(item.checkTime).replace('T', ' ').slice(0, 19) : '-'}
                      </span>
                    </div>
                    <div className="truncate text-muted-foreground">
                      {item.locationName || '未填写地点'} · {item.checkMethod || 'APP'}
                    </div>
                    {item.remark ? (
                      <div className="text-muted-foreground">备注：{item.remark}</div>
                    ) : null}
                  </div>
                  <Badge tone={item.locationValidFlag === 0 ? 'warning' : 'success'} className="shrink-0">
                    {attendanceLocationMessage(item.locationValidFlag)}
                  </Badge>
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}

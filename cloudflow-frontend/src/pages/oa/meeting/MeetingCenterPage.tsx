import * as React from 'react';
import { useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  IconBuilding,
  IconCalendar,
  IconChartBar,
  IconCheck,
  IconChevronLeft,
  IconChevronRight,
  IconClock,
  IconEdit,
  IconFileText,
  IconLink,
  IconMapPin,
  IconPlus,
  IconRefresh,
  IconSearch,
  IconSend,
  IconSettings,
  IconTrash,
  IconUsers,
  IconX,
} from '@tabler/icons-react';
import { PageHeader } from '@/components/patterns/page-header/PageHeader';
import { DataTablePro, type DataTableColumn } from '@/components/patterns/data-table/DataTablePro';
import { DetailDrawer } from '@/components/patterns/detail-drawer/DetailDrawer';
import { UnifiedOrgPicker } from '@/components/patterns/org-picker/UnifiedOrgPicker';
import {
  UnifiedFileUploader,
  type UploadedFileItem,
} from '@/components/patterns/file-uploader/UnifiedFileUploader';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Textarea } from '@/components/ui/textarea';
import { Badge, type BadgeTone } from '@/components/ui/badge';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { KpiBoard, type KpiStatItem } from '@/components/ui/kpi-board';
import { SegmentedControl } from '@/components/ui/segmented-control';
import {
  Dialog,
  DialogContent,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from '@/components/ui/dialog';
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from '@/components/ui/select';
import { toast } from '@/components/ui/toast';
import { cn } from '@/lib/utils';
import { getErrorMessage } from '@/utils/errorMessage';
import { getStatusMeta, type BadgeTone as OaBadgeTone, type StatusMeta } from '@/services/oa/common';
import {
  oaMeetingApi,
  type MeetingAttendanceVO,
  type MeetingBookingVO,
  type MeetingMinutesVO,
  type MeetingRoomLaneVO,
  type MeetingRoomVO,
  type MeetingUsageVO,
} from '@/services/oa/meeting';

type MeetingTabKey = 'board' | 'mine' | 'minutes' | 'rooms';

const TAB_KEYS: MeetingTabKey[] = ['board', 'mine', 'minutes', 'rooms'];

const MEETING_STATUS_META: Record<string, StatusMeta> = {
  DRAFT: { label: '草稿', tone: 'neutral' },
  PLANNED: { label: '计划中', tone: 'info' },
  SCHEDULED: { label: '已排期', tone: 'info' },
  PENDING_APPROVAL: { label: '待审批', tone: 'warning' },
  APPROVING: { label: '审批中', tone: 'warning' },
  NOT_REQUIRED: { label: '已确认', tone: 'success' },
  CONFIRMED: { label: '已确认', tone: 'success' },
  APPROVED: { label: '已通过', tone: 'success' },
  IN_PROGRESS: { label: '进行中', tone: 'brand' },
  COMPLETED: { label: '已结束', tone: 'success' },
  CANCELLED: { label: '已取消', tone: 'neutral' },
  REJECTED: { label: '已驳回', tone: 'danger' },
  AVAILABLE: { label: '可用', tone: 'success' },
  MAINTENANCE: { label: '维护中', tone: 'warning' },
  DISABLED: { label: '已停用', tone: 'danger' },
};

function resolveMeetingStatus(status?: string, approvalStatus?: string): StatusMeta {
  const upperApproval = (approvalStatus || '').toUpperCase();
  if (
    upperApproval === 'PENDING_APPROVAL' ||
    upperApproval === 'APPROVING' ||
    upperApproval === 'REJECTED'
  ) {
    return getStatusMeta(upperApproval, MEETING_STATUS_META);
  }
  const upperStatus = (status || '').toUpperCase();
  if (upperStatus) {
    return getStatusMeta(upperStatus, MEETING_STATUS_META);
  }
  return getStatusMeta(approvalStatus || 'CONFIRMED', MEETING_STATUS_META);
}

const MINUTES_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'ALL', label: '全部状态' },
  { value: 'DRAFT', label: '草稿' },
  { value: 'CONFIRMED', label: '已确认' },
];

const ROOM_STATUS_OPTIONS: Array<{ value: string; label: string }> = [
  { value: 'AVAILABLE', label: '可用' },
  { value: 'MAINTENANCE', label: '维护中' },
  { value: 'DISABLED', label: '已停用' },
];

const WEEKDAY_OPTIONS: Array<{ value: number; label: string }> = [
  { value: 1, label: '周一' },
  { value: 2, label: '周二' },
  { value: 3, label: '周三' },
  { value: 4, label: '周四' },
  { value: 5, label: '周五' },
  { value: 6, label: '周六' },
  { value: 7, label: '周日' },
];

function toUiTone(tone: OaBadgeTone): BadgeTone {
  return tone === 'brand' ? 'purple' : tone;
}

function pad2(n: number): string {
  return n < 10 ? `0${n}` : String(n);
}

function formatDate(d: Date): string {
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
}

function shiftDate(dateStr: string, days: number): string {
  const parts = dateStr.split('-').map(Number);
  const d = new Date(parts[0] || new Date().getFullYear(), (parts[1] || 1) - 1, parts[2] || 1);
  d.setDate(d.getDate() + days);
  return formatDate(d);
}

function toDatetimeLocal(value?: string): string {
  if (!value) return '';
  return value.replace(' ', 'T').slice(0, 16);
}

function fromDatetimeLocal(value: string): string {
  if (!value) return '';
  const normalized = value.replace('T', ' ');
  return normalized.length === 16 ? `${normalized}:00` : normalized;
}

function shortTime(value?: string): string {
  if (!value) return '-';
  const idx = value.indexOf(' ');
  if (idx >= 0) return value.slice(idx + 1, idx + 6);
  const tIdx = value.indexOf('T');
  if (tIdx >= 0) return value.slice(tIdx + 1, tIdx + 6);
  return value.slice(0, 5);
}

function parseTab(raw: string | null): MeetingTabKey {
  if (raw && (TAB_KEYS as string[]).includes(raw)) {
    return raw as MeetingTabKey;
  }
  return 'board';
}

function parseEquipmentTags(room: MeetingRoomVO): string[] {
  const raw = room.equipmentTags || room.equipment || '';
  if (!raw.trim()) return [];
  if (raw.trim().startsWith('[')) {
    try {
      const parsed = JSON.parse(raw) as unknown;
      if (Array.isArray(parsed)) {
        return parsed.map((v) => String(v).trim()).filter(Boolean);
      }
    } catch {
      // fallback to split
    }
  }
  return raw
    .split(/[,，、;；]/)
    .map((v) => v.trim())
    .filter(Boolean);
}

function parseWeekdays(raw?: string): number[] {
  if (!raw || !raw.trim()) return [1, 2, 3, 4, 5];
  if (raw.trim().startsWith('[')) {
    try {
      const parsed = JSON.parse(raw) as unknown;
      if (Array.isArray(parsed)) {
        return parsed.map(Number).filter((n) => n >= 1 && n <= 7);
      }
    } catch {
      // fallback
    }
  }
  return raw
    .split(/[,，\s]+/)
    .map(Number)
    .filter((n) => n >= 1 && n <= 7);
}

interface BookingFormState {
  eventId?: number;
  version?: number;
  title: string;
  roomId: string;
  startTime: string;
  endTime: string;
  expectedAttendees: string;
  attendeeIdsText: string;
  meetingPlatform: string;
  joinUrl: string;
  description: string;
}

const ATTENDANCE_STATUS_META: Record<string, StatusMeta> = {
  CHECKED_IN: { label: '已签到', tone: 'success' },
  ATTEND: { label: '已出席', tone: 'success' },
  ACCEPTED: { label: '已接受', tone: 'success' },
  NOT_CHECKED: { label: '未签到', tone: 'neutral' },
  NONE: { label: '待回应', tone: 'neutral' },
  TENTATIVE: { label: '待定', tone: 'warning' },
  LATE: { label: '迟到', tone: 'warning' },
  LEAVE: { label: '请假', tone: 'info' },
  ABSENT: { label: '缺席', tone: 'danger' },
  DECLINED: { label: '已谢绝', tone: 'danger' },
};

const DECISION_PRIORITY_META: Record<string, { label: string; tone: BadgeTone }> = {
  URGENT: { label: '紧急', tone: 'danger' },
  HIGH: { label: '高优', tone: 'danger' },
  MEDIUM: { label: '常规', tone: 'warning' },
  LOW: { label: '低优', tone: 'neutral' },
};

const DECISION_STATUS_META: Record<string, StatusMeta> = {
  PENDING: { label: '待派发', tone: 'warning' },
  DISPATCHED: { label: '已派发', tone: 'success' },
  COMPLETED: { label: '已完成', tone: 'success' },
};

interface MeetingDecisionItem {
  title: string;
  ownerId?: number;
  ownerName?: string;
  dueDate?: string;
  priority?: string;
  remark?: string;
  status?: string;
  workTaskId?: number;
}

function parseMeetingDecisions(raw?: string | null): MeetingDecisionItem[] {
  const trimmed = (raw || '').trim();
  if (!trimmed) return [];
  if (trimmed.startsWith('[')) {
    try {
      const parsed = JSON.parse(trimmed) as unknown;
      if (Array.isArray(parsed)) {
        return parsed
          .filter((item): item is Record<string, unknown> => Boolean(item && typeof item === 'object'))
          .map((item) => ({
            title: String(item.title ?? '').trim(),
            ownerId:
              item.ownerId !== null && item.ownerId !== undefined && Number(item.ownerId) > 0
                ? Number(item.ownerId)
                : undefined,
            ownerName: item.ownerName ? String(item.ownerName).trim() : undefined,
            dueDate: item.dueDate ? String(item.dueDate).slice(0, 10) : undefined,
            priority: item.priority ? String(item.priority).trim().toUpperCase() : undefined,
            remark: item.remark
              ? String(item.remark).trim()
              : item.description
                ? String(item.description).trim()
                : undefined,
            status: item.status ? String(item.status).trim().toUpperCase() : undefined,
            workTaskId:
              item.workTaskId !== null && item.workTaskId !== undefined && Number(item.workTaskId) > 0
                ? Number(item.workTaskId)
                : undefined,
          }))
          .filter((item) => Boolean(item.title));
      }
    } catch {
      // fallback to line split below
    }
  }
  return trimmed
    .split(/\r?\n/)
    .map((line) => line.trim().replace(/^\d+[.、)\]]\s*/, ''))
    .filter(Boolean)
    .map((line) => ({ title: line }));
}

function serializeMeetingDecisions(items: MeetingDecisionItem[]): string | undefined {
  const cleaned = items
    .map((item) => ({
      title: item.title.trim(),
      ownerId: item.ownerId && item.ownerId > 0 ? item.ownerId : undefined,
      ownerName: item.ownerName?.trim() || undefined,
      dueDate: item.dueDate?.trim() || undefined,
      remark: item.remark?.trim() || undefined,
    }))
    .filter((item) => Boolean(item.title));
  return cleaned.length > 0 ? JSON.stringify(cleaned) : undefined;
}

interface MinutesFormState {
  id?: number;
  version?: number;
  meetingTitle: string;
  meetingTime: string;
  location: string;
  organizerName: string;
  scheduleEventId: string;
  minutesContent: string;
  decisionItems: MeetingDecisionItem[];
  attachmentUrl: string;
}

interface RoomFormState {
  roomId?: number;
  version?: number;
  name: string;
  location: string;
  capacity: string;
  equipment: string;
  status: string;
}

interface RuleFormState {
  roomId: number;
  roomName: string;
  version: number;
  openTime: string;
  closeTime: string;
  bookableWeekdays: number[];
  minBookingMinutes: string;
  maxBookingMinutes: string;
  advanceBookingDays: string;
  bufferMinutes: string;
  needApprovalFlag: string;
  approverId: string;
  equipmentTagsText: string;
}

interface DecisionDraftItem {
  title: string;
  assigneeId: string;
  ownerName?: string;
  dueDate: string;
  description: string;
  workTaskId?: number;
}

export default function MeetingCenterPage({ defaultTab = 'board' }: { defaultTab?: MeetingTabKey } = {}) {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();

  const [tab, setTab] = React.useState<MeetingTabKey>(() =>
    searchParams.get('tab') ? parseTab(searchParams.get('tab')) : defaultTab,
  );

  React.useEffect(() => {
    const param = searchParams.get('tab');
    setTab(param ? parseTab(param) : defaultTab);
  }, [searchParams, defaultTab]);

  const handleTabChange = (next: string) => {
    const normalized = parseTab(next);
    setTab(normalized);
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set('tab', normalized);
    setSearchParams(nextParams, { replace: true });
  };

  // ==================== 公共数据：会议室列表 ====================
  const roomsQuery = useQuery({
    queryKey: ['oa', 'meeting', 'rooms'],
    queryFn: () => oaMeetingApi.listRooms(),
  });
  const rooms: MeetingRoomVO[] = Array.isArray(roomsQuery.data) ? roomsQuery.data : [];
  const roomMap = React.useMemo(() => {
    const map = new Map<number, MeetingRoomVO>();
    for (const r of rooms) map.set(r.roomId, r);
    return map;
  }, [rooms]);

  // ==================== Tab 1: 预约看板状态 ====================
  const todayStr = React.useMemo(() => formatDate(new Date()), []);
  const [boardDate, setBoardDate] = React.useState<string>(todayStr);
  const [boardCapacity, setBoardCapacity] = React.useState<string>('');
  const [boardEquipment, setBoardEquipment] = React.useState<string>('');

  const boardQuery = useQuery({
    queryKey: ['oa', 'meeting', 'board', boardDate, boardCapacity, boardEquipment],
    queryFn: () => {
      const cap = Number(boardCapacity);
      const eq = boardEquipment
        .split(/[,，\s]+/)
        .map((s) => s.trim())
        .filter(Boolean);
      return oaMeetingApi.getBoard({
        start: `${boardDate} 00:00:00`,
        end: `${boardDate} 23:59:59`,
        capacity: Number.isFinite(cap) && cap > 0 ? cap : undefined,
        equipment: eq.length > 0 ? eq : undefined,
        pageNum: 1,
        pageSize: 50,
      });
    },
    enabled: tab === 'board',
  });
  const boardLanes: MeetingRoomLaneVO[] = boardQuery.data?.items ?? [];

  // ==================== Tab 2: 我的会议状态 ====================
  const [mineStart, setMineStart] = React.useState<string>(() => shiftDate(todayStr, -7));
  const [mineEnd, setMineEnd] = React.useState<string>(() => shiftDate(todayStr, 23));
  const [minePageNum, setMinePageNum] = React.useState<number>(1);
  const [minePageSize] = React.useState<number>(15);

  const [minutesDialogOpen, setMinutesDialogOpen] = React.useState(false);

  const mineQuery = useQuery({
    queryKey: ['oa', 'meeting', 'mine', mineStart, mineEnd, minePageNum, minePageSize],
    queryFn: () =>
      oaMeetingApi.getMine({
        start: `${mineStart} 00:00:00`,
        end: `${mineEnd} 23:59:59`,
        pageNum: minePageNum,
        pageSize: minePageSize,
      }),
    enabled: tab === 'mine' || minutesDialogOpen,
  });

  // 会议预约详情抽屉
  const [selectedBooking, setSelectedBooking] = React.useState<MeetingBookingVO | null>(null);
  const bookingDetailQuery = useQuery({
    queryKey: ['oa', 'meeting', 'booking-detail', selectedBooking?.eventId],
    queryFn: () => oaMeetingApi.getBookingDetail(selectedBooking!.eventId),
    enabled: Boolean(selectedBooking?.eventId),
  });

  // 新建/编辑预约弹窗
  const [bookingDialogOpen, setBookingDialogOpen] = React.useState(false);
  const [bookingForm, setBookingForm] = React.useState<BookingFormState>({
    title: '',
    roomId: '',
    startTime: `${todayStr}T09:30`,
    endTime: `${todayStr}T10:30`,
    expectedAttendees: '4',
    attendeeIdsText: '',
    meetingPlatform: '',
    joinUrl: '',
    description: '',
  });

  const openCreateBooking = (presetRoomId?: number, presetDate?: string) => {
    const d = presetDate || boardDate || todayStr;
    setBookingForm({
      title: '',
      roomId: presetRoomId ? String(presetRoomId) : rooms[0] ? String(rooms[0].roomId) : '',
      startTime: `${d}T09:30`,
      endTime: `${d}T10:30`,
      expectedAttendees: '4',
      attendeeIdsText: '',
      meetingPlatform: '',
      joinUrl: '',
      description: '',
    });
    setBookingDialogOpen(true);
  };

  const openEditBooking = (row: MeetingBookingVO) => {
    setBookingForm({
      eventId: row.eventId,
      version: row.version ?? 0,
      title: row.title || '',
      roomId: row.roomId ? String(row.roomId) : '',
      startTime: toDatetimeLocal(row.startTime),
      endTime: toDatetimeLocal(row.endTime),
      expectedAttendees: row.expectedAttendees ? String(row.expectedAttendees) : '',
      attendeeIdsText: (row.attendees || '').replace(/[\[\]"']/g, ''),
      meetingPlatform: row.meetingPlatform || '',
      joinUrl: row.joinUrl || '',
      description: row.description || '',
    });
    setBookingDialogOpen(true);
  };

  const saveBookingMutation = useMutation({
    mutationFn: async ({ draft }: { draft: boolean }) => {
      if (!bookingForm.title.trim()) throw new Error('请输入会议主题');
      if (!bookingForm.startTime || !bookingForm.endTime) throw new Error('请选择会议起止时间');
      const attendeeIds = bookingForm.attendeeIdsText
        .split(/[,，\s]+/)
        .map((s) => Number(s.trim()))
        .filter((n) => Number.isFinite(n) && n > 0);
      const payload: Record<string, unknown> = {
        version: bookingForm.version ?? 0,
        title: bookingForm.title.trim(),
        description: bookingForm.description.trim() || undefined,
        roomId: bookingForm.roomId ? Number(bookingForm.roomId) : undefined,
        startTime: fromDatetimeLocal(bookingForm.startTime),
        endTime: fromDatetimeLocal(bookingForm.endTime),
        expectedAttendees: bookingForm.expectedAttendees
          ? Number(bookingForm.expectedAttendees)
          : undefined,
        attendeeIds: attendeeIds.length > 0 ? attendeeIds : undefined,
        meetingPlatform: bookingForm.meetingPlatform.trim() || undefined,
        joinUrl: bookingForm.joinUrl.trim() || undefined,
        draft,
      };
      if (bookingForm.eventId) {
        return oaMeetingApi.updateBooking(bookingForm.eventId, payload);
      }
      return oaMeetingApi.createBooking(payload);
    },
    onSuccess: (_res, vars) => {
      toast.success(
        bookingForm.eventId
          ? '会议预约已更新'
          : vars.draft
            ? '会议草稿已保存'
            : '会议预约已提交',
      );
      setBookingDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存会议预约失败')),
  });

  const submitBookingMutation = useMutation({
    mutationFn: (row: MeetingBookingVO) =>
      oaMeetingApi.submitBooking(row.eventId, row.version ?? 0, false),
    onSuccess: () => {
      toast.success('会议预约已提交');
      setSelectedBooking(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '提交会议预约失败')),
  });

  const [cancelTarget, setCancelTarget] = React.useState<MeetingBookingVO | null>(null);
  const [cancelReason, setCancelReason] = React.useState('');

  const cancelBookingMutation = useMutation({
    mutationFn: () => {
      if (!cancelTarget) throw new Error('未选择要取消的会议');
      if (!cancelReason.trim()) throw new Error('请输入取消原因');
      return oaMeetingApi.cancelBooking(
        cancelTarget.eventId,
        cancelTarget.version ?? 0,
        cancelReason.trim(),
      );
    },
    onSuccess: () => {
      toast.success('会议预约已取消');
      setCancelTarget(null);
      setCancelReason('');
      setSelectedBooking(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '取消会议失败')),
  });

  const respondBookingMutation = useMutation({
    mutationFn: ({ id, status }: { id: number; status: string }) =>
      oaMeetingApi.respondBooking(id, status),
    onSuccess: () => {
      toast.success('已提交参会回应');
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '回应会议邀请失败')),
  });

  // ==================== Tab 3: 会议纪要状态 ====================
  const [minutesKeywordInput, setMinutesKeywordInput] = React.useState('');
  const [minutesKeyword, setMinutesKeyword] = React.useState('');
  const [minutesStatus, setMinutesStatus] = React.useState('ALL');
  const [minutesPageNum, setMinutesPageNum] = React.useState(1);
  const [minutesPageSize] = React.useState(15);

  React.useEffect(() => {
    const timer = window.setTimeout(() => {
      setMinutesKeyword(minutesKeywordInput.trim());
      setMinutesPageNum(1);
    }, 250);
    return () => window.clearTimeout(timer);
  }, [minutesKeywordInput]);

  const minutesQuery = useQuery({
    queryKey: ['oa', 'meeting', 'minutes', minutesKeyword, minutesStatus, minutesPageNum, minutesPageSize],
    queryFn: () =>
      oaMeetingApi.listMinutes({
        keyword: minutesKeyword || undefined,
        status: minutesStatus === 'ALL' ? undefined : minutesStatus,
        pageNum: minutesPageNum,
        pageSize: minutesPageSize,
      }),
    enabled: tab === 'minutes',
  });

  const [selectedMinutes, setSelectedMinutes] = React.useState<MeetingMinutesVO | null>(null);
  const attendanceQuery = useQuery({
    queryKey: ['oa', 'meeting', 'minutes-attendance', selectedMinutes?.id],
    queryFn: () => oaMeetingApi.listAttendance(selectedMinutes!.id),
    enabled: Boolean(selectedMinutes?.id),
  });
  const attendanceList: MeetingAttendanceVO[] = Array.isArray(attendanceQuery.data)
    ? attendanceQuery.data
    : [];

  const [minutesForm, setMinutesForm] = React.useState<MinutesFormState>({
    meetingTitle: '',
    meetingTime: `${todayStr}T10:00`,
    location: '',
    organizerName: '',
    scheduleEventId: '',
    minutesContent: '',
    decisionItems: [],
    attachmentUrl: '',
  });

  const openCreateMinutes = () => {
    setMinutesForm({
      meetingTitle: '',
      meetingTime: `${todayStr}T10:00`,
      location: '',
      organizerName: '',
      scheduleEventId: '',
      minutesContent: '',
      decisionItems: [],
      attachmentUrl: '',
    });
    setMinutesDialogOpen(true);
  };

  const openEditMinutes = (row: MeetingMinutesVO) => {
    setMinutesForm({
      id: row.id,
      version: row.version,
      meetingTitle: row.meetingTitle || '',
      meetingTime: toDatetimeLocal(row.meetingTime),
      location: row.location || '',
      organizerName: row.organizerName || '',
      scheduleEventId: row.scheduleEventId ? String(row.scheduleEventId) : '',
      minutesContent: row.minutesContent || '',
      decisionItems: parseMeetingDecisions(row.decisions),
      attachmentUrl: row.attachmentUrl || '',
    });
    setMinutesDialogOpen(true);
  };

  const saveMinutesMutation = useMutation({
    mutationFn: () => {
      if (!minutesForm.meetingTitle.trim()) throw new Error('请输入会议主题');
      const payload: Partial<MeetingMinutesVO> = {
        id: minutesForm.id,
        version: minutesForm.version,
        meetingTitle: minutesForm.meetingTitle.trim(),
        meetingTime: minutesForm.meetingTime ? fromDatetimeLocal(minutesForm.meetingTime) : undefined,
        location: minutesForm.location.trim() || undefined,
        organizerName: minutesForm.organizerName.trim() || undefined,
        scheduleEventId: minutesForm.scheduleEventId
          ? Number(minutesForm.scheduleEventId)
          : undefined,
        minutesContent: minutesForm.minutesContent.trim() || undefined,
        decisions: serializeMeetingDecisions(minutesForm.decisionItems),
        attachmentUrl: minutesForm.attachmentUrl.trim() || undefined,
      };
      return minutesForm.id
        ? oaMeetingApi.updateMinutes(payload)
        : oaMeetingApi.createMinutes(payload);
    },
    onSuccess: () => {
      toast.success(minutesForm.id ? '会议纪要已更新' : '会议纪要已创建');
      setMinutesDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting', 'minutes'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存会议纪要失败')),
  });

  const confirmMinutesMutation = useMutation({
    mutationFn: (id: number) => oaMeetingApi.confirmMinutes(id),
    onSuccess: () => {
      toast.success('会议纪要已确认发布');
      setSelectedMinutes(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting', 'minutes'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '确认会议纪要失败')),
  });

  const deleteMinutesMutation = useMutation({
    mutationFn: (id: number) => oaMeetingApi.deleteMinutes(id),
    onSuccess: () => {
      toast.success('会议纪要已删除');
      setSelectedMinutes(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting', 'minutes'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除会议纪要失败')),
  });

  // 派发决议任务弹窗
  const [dispatchTarget, setDispatchTarget] = React.useState<MeetingMinutesVO | null>(null);
  const [decisionItems, setDecisionItems] = React.useState<DecisionDraftItem[]>([
    { title: '', assigneeId: '', dueDate: todayStr, description: '' },
  ]);

  const openDispatchDialog = (row: MeetingMinutesVO) => {
    setDispatchTarget(row);
    const parsed = parseMeetingDecisions(row.decisions);
    if (parsed.length > 0) {
      setDecisionItems(
        parsed.map((item) => ({
          title: item.title,
          assigneeId: item.ownerId ? String(item.ownerId) : '',
          ownerName: item.ownerName,
          dueDate: item.dueDate || shiftDate(todayStr, 3),
          description: item.remark || '',
          workTaskId: item.workTaskId,
        })),
      );
    } else {
      setDecisionItems([
        { title: '', assigneeId: '', dueDate: shiftDate(todayStr, 3), description: '' },
      ]);
    }
  };

  const dispatchDecisionsMutation = useMutation({
    mutationFn: () => {
      if (!dispatchTarget) throw new Error('未选择会议纪要');
      const payload = decisionItems
        .filter((item) => item.title.trim())
        .map((item) => ({
          title: item.title.trim(),
          ownerId: item.assigneeId ? Number(item.assigneeId) : undefined,
          ownerName: item.ownerName?.trim() || undefined,
          dueDate: item.dueDate || undefined,
          remark: item.description.trim() || undefined,
        }));
      return oaMeetingApi.dispatchDecisions(dispatchTarget.id, payload);
    },
    onSuccess: (taskIds) => {
      const count = Array.isArray(taskIds) ? taskIds.length : 0;
      toast.success(count > 0 ? `已派发 ${count} 条决议工作任务` : '决议任务派发成功');
      setDispatchTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting', 'minutes'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '派发决议任务失败')),
  });

  // ==================== Tab 4: 会议室与效能配置状态 ====================
  const [usageStart, setUsageStart] = React.useState<string>(() => shiftDate(todayStr, -30));
  const [usageEnd, setUsageEnd] = React.useState<string>(todayStr);

  const usageQuery = useQuery({
    queryKey: ['oa', 'meeting', 'usage', usageStart, usageEnd],
    queryFn: () =>
      oaMeetingApi.getUsage({
        start: `${usageStart} 00:00:00`,
        end: `${usageEnd} 23:59:59`,
        pageNum: 1,
        pageSize: 50,
      }),
    enabled: tab === 'rooms',
  });
  const usageItems: MeetingUsageVO[] = usageQuery.data?.items ?? [];

  const usageSummary = React.useMemo(() => {
    if (usageItems.length === 0) {
      return { avgUsage: 0, avgBooking: 0, totalUsed: 0, roomCount: 0 };
    }
    const totalUsed = usageItems.reduce((sum, i) => sum + Number(i.usedMinutes ?? 0), 0);
    const avgUsage =
      usageItems.reduce((sum, i) => sum + Number(i.usagePercent ?? 0), 0) / usageItems.length;
    const avgBooking =
      usageItems.reduce((sum, i) => sum + Number(i.bookingPercent ?? 0), 0) / usageItems.length;
    return {
      avgUsage: Math.round(avgUsage * 10) / 10,
      avgBooking: Math.round(avgBooking * 10) / 10,
      totalUsed,
      roomCount: usageItems.length,
    };
  }, [usageItems]);

  // 会议室增改弹窗
  const [roomDialogOpen, setRoomDialogOpen] = React.useState(false);
  const [roomForm, setRoomForm] = React.useState<RoomFormState>({
    name: '',
    location: '',
    capacity: '10',
    equipment: '',
    status: 'AVAILABLE',
  });

  const openCreateRoom = () => {
    setRoomForm({
      name: '',
      location: '',
      capacity: '10',
      equipment: '投影仪,白板,视频会议',
      status: 'AVAILABLE',
    });
    setRoomDialogOpen(true);
  };

  const openEditRoom = (row: MeetingRoomVO) => {
    setRoomForm({
      roomId: row.roomId,
      version: row.version ?? 0,
      name: row.name || '',
      location: row.location || '',
      capacity: row.capacity ? String(row.capacity) : '10',
      equipment: row.equipment || parseEquipmentTags(row).join(','),
      status: row.status || 'AVAILABLE',
    });
    setRoomDialogOpen(true);
  };

  const saveRoomMutation = useMutation({
    mutationFn: () => {
      if (!roomForm.name.trim()) throw new Error('请输入会议室名称');
      const payload: Partial<MeetingRoomVO> = {
        roomId: roomForm.roomId,
        version: roomForm.version,
        name: roomForm.name.trim(),
        location: roomForm.location.trim() || undefined,
        capacity: roomForm.capacity ? Number(roomForm.capacity) : 10,
        equipment: roomForm.equipment.trim() || undefined,
        status: roomForm.status || 'AVAILABLE',
      };
      return roomForm.roomId ? oaMeetingApi.updateRoom(payload) : oaMeetingApi.createRoom(payload);
    },
    onSuccess: () => {
      toast.success(roomForm.roomId ? '会议室信息已更新' : '会议室已创建');
      setRoomDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存会议室失败')),
  });

  const [deleteRoomTarget, setDeleteRoomTarget] = React.useState<MeetingRoomVO | null>(null);
  const deleteRoomMutation = useMutation({
    mutationFn: () => {
      if (!deleteRoomTarget) throw new Error('未选择会议室');
      return oaMeetingApi.deleteRoom(deleteRoomTarget.roomId, deleteRoomTarget.version ?? 0);
    },
    onSuccess: () => {
      toast.success('会议室已删除');
      setDeleteRoomTarget(null);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '删除会议室失败')),
  });

  // 会议室预约规则配置弹窗
  const [ruleDialogOpen, setRuleDialogOpen] = React.useState(false);
  const [ruleForm, setRuleForm] = React.useState<RuleFormState | null>(null);

  const openRuleDialog = (row: MeetingRoomVO) => {
    setRuleForm({
      roomId: row.roomId,
      roomName: row.name,
      version: row.version ?? 0,
      openTime: (row.openTime || '08:30').slice(0, 5),
      closeTime: (row.closeTime || '20:00').slice(0, 5),
      bookableWeekdays: parseWeekdays(row.bookableWeekdays),
      minBookingMinutes: String(row.minBookingMinutes ?? 15),
      maxBookingMinutes: String(row.maxBookingMinutes ?? 240),
      advanceBookingDays: String(row.advanceBookingDays ?? 14),
      bufferMinutes: String(row.bufferMinutes ?? 0),
      needApprovalFlag: String(row.needApprovalFlag ?? 0),
      approverId: row.approverId ? String(row.approverId) : '',
      equipmentTagsText: parseEquipmentTags(row).join(','),
    });
    setRuleDialogOpen(true);
  };

  const toggleRuleWeekday = (day: number) => {
    if (!ruleForm) return;
    const exists = ruleForm.bookableWeekdays.includes(day);
    const next = exists
      ? ruleForm.bookableWeekdays.filter((d) => d !== day)
      : [...ruleForm.bookableWeekdays, day].sort((a, b) => a - b);
    setRuleForm({ ...ruleForm, bookableWeekdays: next });
  };

  const saveRuleMutation = useMutation({
    mutationFn: () => {
      if (!ruleForm) throw new Error('规则配置无效');
      const tags = ruleForm.equipmentTagsText
        .split(/[,，、;；]/)
        .map((s) => s.trim())
        .filter(Boolean);
      const payload: Record<string, unknown> = {
        version: ruleForm.version,
        openTime: `${ruleForm.openTime}:00`,
        closeTime: `${ruleForm.closeTime}:00`,
        bookableWeekdays: ruleForm.bookableWeekdays,
        minBookingMinutes: Number(ruleForm.minBookingMinutes) || 15,
        maxBookingMinutes: Number(ruleForm.maxBookingMinutes) || 240,
        advanceBookingDays: Number(ruleForm.advanceBookingDays) || 14,
        bufferMinutes: Number(ruleForm.bufferMinutes) || 0,
        needApprovalFlag: Number(ruleForm.needApprovalFlag) || 0,
        approverId: ruleForm.approverId ? Number(ruleForm.approverId) : undefined,
        equipmentTags: tags,
        confirmExistingConflicts: true,
      };
      return oaMeetingApi.saveRoomRule(ruleForm.roomId, payload);
    },
    onSuccess: () => {
      toast.success('会议室预约规则已保存');
      setRuleDialogOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
    },
    onError: (err) => toast.error(getErrorMessage(err, '保存预约规则失败')),
  });

  // ==================== 列定义 ====================
  const mineColumns: DataTableColumn<MeetingBookingVO>[] = [
    {
      key: 'title',
      title: '会议主题',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.title}</div>
          {row.meetingPlatform || row.joinUrl ? (
            <div className="mt-0.5 flex items-center gap-1 truncate text-xs text-muted-foreground">
              <IconLink className="size-3 shrink-0" stroke={1.75} />
              <span className="truncate">{row.meetingPlatform || row.joinUrl}</span>
            </div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'time',
      title: '会议时间',
      width: 210,
      render: (row) => (
        <div className="text-xs tabular-nums text-foreground">
          <div>{row.startTime?.slice(0, 16) || '-'}</div>
          <div className="text-muted-foreground">至 {row.endTime?.slice(0, 16) || '-'}</div>
        </div>
      ),
    },
    {
      key: 'room',
      title: '会议室',
      width: 150,
      render: (row) => {
        const room = row.roomId ? roomMap.get(row.roomId) : undefined;
        return (
          <span className="text-xs text-foreground">
            {room ? room.name : row.roomId ? `会议室 #${row.roomId}` : '线上/未指定'}
          </span>
        );
      },
    },
    {
      key: 'expectedAttendees',
      title: '人数',
      width: 72,
      align: 'center',
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">
          {row.expectedAttendees ?? '-'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 110,
      render: (row) => {
        const st = resolveMeetingStatus(row.status, row.approvalStatus);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 220,
      align: 'right',
      render: (row) => {
        const upper = (row.status || '').toUpperCase();
        const isDraft = upper === 'DRAFT';
        const canCancel = upper !== 'CANCELLED' && upper !== 'COMPLETED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="xs" onClick={() => setSelectedBooking(row)}>
              详情
            </Button>
            {canCancel ? (
              <Button variant="ghost" size="xs" onClick={() => openEditBooking(row)}>
                编辑
              </Button>
            ) : null}
            {isDraft ? (
              <Button
                variant="outline"
                size="xs"
                disabled={submitBookingMutation.isPending}
                onClick={() => submitBookingMutation.mutate(row)}
              >
                提交
              </Button>
            ) : null}
            {canCancel ? (
              <Button
                variant="ghost"
                size="xs"
                className="text-destructive hover:text-destructive"
                onClick={() => {
                  setCancelTarget(row);
                  setCancelReason('');
                }}
              >
                取消
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const minutesColumns: DataTableColumn<MeetingMinutesVO>[] = [
    {
      key: 'meetingTitle',
      title: '会议主题',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.meetingTitle}</div>
          {row.location ? (
            <div className="mt-0.5 truncate text-xs text-muted-foreground">{row.location}</div>
          ) : null}
        </div>
      ),
    },
    {
      key: 'meetingTime',
      title: '会议时间',
      width: 155,
      render: (row) => (
        <span className="text-xs tabular-nums text-foreground">
          {row.meetingTime?.slice(0, 16) || '-'}
        </span>
      ),
    },
    {
      key: 'organizerName',
      title: '组织人',
      width: 110,
      render: (row) => <span className="text-xs text-foreground">{row.organizerName || '-'}</span>,
    },
    {
      key: 'attendeeCount',
      title: '参会人数',
      width: 84,
      align: 'center',
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">
          {row.attendeeCount ?? '-'}
        </span>
      ),
    },
    {
      key: 'status',
      title: '状态',
      width: 96,
      render: (row) => {
        const st = getStatusMeta(row.status || 'DRAFT', MEETING_STATUS_META);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 245,
      align: 'right',
      render: (row) => {
        const isConfirmed = (row.status || '').toUpperCase() === 'CONFIRMED';
        return (
          <div
            className="flex items-center justify-end gap-1"
            onClick={(e) => e.stopPropagation()}
          >
            <Button variant="ghost" size="xs" onClick={() => setSelectedMinutes(row)}>
              查看
            </Button>
            {!isConfirmed ? (
              <Button variant="ghost" size="xs" onClick={() => openEditMinutes(row)}>
                编辑
              </Button>
            ) : null}
            {!isConfirmed ? (
              <Button
                variant="outline"
                size="xs"
                disabled={confirmMinutesMutation.isPending}
                onClick={() => confirmMinutesMutation.mutate(row.id)}
              >
                确认
              </Button>
            ) : null}
            <Button variant="outline" size="xs" onClick={() => openDispatchDialog(row)}>
              派发决议
            </Button>
            {!isConfirmed ? (
              <Button
                variant="ghost"
                size="icon-xs"
                className="text-destructive hover:text-destructive"
                onClick={() => deleteMinutesMutation.mutate(row.id)}
              >
                <IconTrash className="size-3.5" stroke={1.75} />
              </Button>
            ) : null}
          </div>
        );
      },
    },
  ];

  const roomColumns: DataTableColumn<MeetingRoomVO>[] = [
    {
      key: 'name',
      title: '会议室名称',
      render: (row) => (
        <div className="min-w-0">
          <div className="truncate font-medium text-foreground">{row.name}</div>
          <div className="mt-0.5 flex items-center gap-1 text-xs text-muted-foreground">
            <IconMapPin className="size-3 shrink-0" stroke={1.75} />
            <span className="truncate">{row.location || '未填写位置'}</span>
          </div>
        </div>
      ),
    },
    {
      key: 'capacity',
      title: '容量',
      width: 80,
      align: 'center',
      render: (row) => (
        <span className="text-xs font-medium tabular-nums text-foreground">
          {row.capacity ?? 0} 人
        </span>
      ),
    },
    {
      key: 'hours',
      title: '开放时段',
      width: 140,
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">
          {(row.openTime || '08:30').slice(0, 5)} - {(row.closeTime || '20:00').slice(0, 5)}
        </span>
      ),
    },
    {
      key: 'rule',
      title: '预约规则',
      width: 170,
      render: (row) => (
        <div className="flex flex-wrap items-center gap-1">
          <Badge tone={row.needApprovalFlag === 1 ? 'warning' : 'neutral'}>
            {row.needApprovalFlag === 1 ? '需审批' : '免审批'}
          </Badge>
          {row.bufferMinutes ? (
            <Badge tone="info">缓冲 {row.bufferMinutes}m</Badge>
          ) : null}
        </div>
      ),
    },
    {
      key: 'equipment',
      title: '设备标签',
      render: (row) => {
        const tags = parseEquipmentTags(row);
        if (tags.length === 0) return <span className="text-xs text-muted-foreground">-</span>;
        return (
          <div className="flex flex-wrap gap-1">
            {tags.slice(0, 3).map((tag) => (
              <Badge key={tag} tone="neutral">
                {tag}
              </Badge>
            ))}
            {tags.length > 3 ? <Badge tone="neutral">+{tags.length - 3}</Badge> : null}
          </div>
        );
      },
    },
    {
      key: 'status',
      title: '状态',
      width: 88,
      render: (row) => {
        const st = getStatusMeta(row.status || 'AVAILABLE', MEETING_STATUS_META);
        return (
          <Badge tone={toUiTone(st.tone)} dot>
            {st.label}
          </Badge>
        );
      },
    },
    {
      key: 'actions',
      title: '操作',
      width: 195,
      align: 'right',
      render: (row) => (
        <div className="flex items-center justify-end gap-1">
          <Button variant="ghost" size="xs" onClick={() => openEditRoom(row)}>
            <IconEdit className="size-3.5" stroke={1.75} />
            编辑
          </Button>
          <Button variant="outline" size="xs" onClick={() => openRuleDialog(row)}>
            <IconSettings className="size-3.5" stroke={1.75} />
            规则
          </Button>
          <Button
            variant="ghost"
            size="icon-xs"
            className="text-destructive hover:text-destructive"
            onClick={() => setDeleteRoomTarget(row)}
          >
            <IconTrash className="size-3.5" stroke={1.75} />
          </Button>
        </div>
      ),
    },
  ];

  const usageColumns: DataTableColumn<MeetingUsageVO>[] = [
    {
      key: 'room',
      title: '会议室',
      render: (row) => (
        <div>
          <div className="font-medium text-foreground">{row.room?.name || '-'}</div>
          <div className="text-xs text-muted-foreground">{row.room?.location || '-'}</div>
        </div>
      ),
    },
    {
      key: 'usedMinutes',
      title: '实际使用 / 预约 / 开放(分)',
      width: 210,
      render: (row) => (
        <span className="text-xs tabular-nums text-foreground">
          {row.usedMinutes ?? 0} / {row.bookedMinutes ?? 0} / {row.openMinutes ?? 0}
        </span>
      ),
    },
    {
      key: 'usagePercent',
      title: '实际使用率',
      width: 180,
      render: (row) => {
        const pct = Math.min(100, Math.max(0, Number(row.usagePercent ?? 0)));
        return (
          <div className="flex items-center gap-2">
            <div className="h-2 flex-1 overflow-hidden rounded-full bg-muted">
              <div className="h-full rounded-full bg-primary" style={{ width: `${pct}%` }} />
            </div>
            <span className="w-11 text-right text-xs font-medium tabular-nums text-foreground">
              {pct.toFixed(1)}%
            </span>
          </div>
        );
      },
    },
    {
      key: 'bookingPercent',
      title: '预约占比',
      width: 100,
      align: 'right',
      render: (row) => (
        <span className="text-xs tabular-nums text-muted-foreground">
          {Number(row.bookingPercent ?? 0).toFixed(1)}%
        </span>
      ),
    },
    {
      key: 'basis',
      title: '口径/状态',
      width: 140,
      render: (row) => (
        <span className="text-xs text-muted-foreground">
          {row.unavailableReason || row.basis || '正常统计'}
        </span>
      ),
    },
  ];

  const handleRefresh = () => {
    void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] });
  };

  const selectedBookingDetail = bookingDetailQuery.data as Record<string, unknown> | undefined;

  const usageKpiItems: KpiStatItem[] = [
    {
      id: 'rooms',
      label: '统计会议室数',
      value: usageSummary.roomCount,
      unit: '间',
      tone: 'default',
      icon: <IconBuilding className="size-4" stroke={1.75} />,
    },
    {
      id: 'avgUsage',
      label: '平均实际使用率',
      value: `${usageSummary.avgUsage}%`,
      tone: 'success',
      icon: <IconChartBar className="size-4" stroke={1.75} />,
    },
    {
      id: 'avgBooking',
      label: '平均预约占用率',
      value: `${usageSummary.avgBooking}%`,
      tone: 'info',
      icon: <IconCalendar className="size-4" stroke={1.75} />,
    },
    {
      id: 'totalUsed',
      label: '累计已用时长',
      value: usageSummary.totalUsed,
      unit: '分钟',
      tone: 'warning',
      icon: <IconClock className="size-4" stroke={1.75} />,
    },
  ];

  const renderFilterBar = () => {
    if (tab === 'board') {
      return (
        <>
          <div className="flex flex-wrap items-center gap-2">
            <div className="flex items-center gap-1">
              <Button
                variant="outline"
                size="icon-sm"
                onClick={() => setBoardDate(shiftDate(boardDate, -1))}
                aria-label="前一天"
              >
                <IconChevronLeft className="size-4" stroke={1.75} />
              </Button>
              <Input
                type="date"
                value={boardDate}
                onChange={(e) => setBoardDate(e.target.value || todayStr)}
                className="w-36"
              />
              <Button
                variant="outline"
                size="icon-sm"
                onClick={() => setBoardDate(shiftDate(boardDate, 1))}
                aria-label="后一天"
              >
                <IconChevronRight className="size-4" stroke={1.75} />
              </Button>
              <Button
                variant="outline"
                size="sm"
                onClick={() => setBoardDate(todayStr)}
                disabled={boardDate === todayStr}
              >
                今天
              </Button>
            </div>
            <Input
              type="number"
              min={1}
              placeholder="最少容纳人数"
              value={boardCapacity}
              onChange={(e) => setBoardCapacity(e.target.value)}
              className="w-32"
            />
            <Input
              placeholder="设备标签（逗号分隔）"
              value={boardEquipment}
              onChange={(e) => setBoardEquipment(e.target.value)}
              className="w-44"
            />
          </div>
          <div className="flex items-center gap-2 text-xs text-muted-foreground tabular-nums">
            <span>展示 {boardLanes.length} 间会议室</span>
            <span>·</span>
            <span>
              当日占用{' '}
              <strong className="font-semibold text-foreground">
                {boardLanes.reduce((sum, l) => sum + (l.meetings?.length ?? 0), 0)}
              </strong>{' '}
              场
            </span>
          </div>
        </>
      );
    }
    if (tab === 'mine') {
      return (
        <>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs text-muted-foreground">时间范围</span>
            <Input
              type="date"
              value={mineStart}
              onChange={(e) => {
                setMineStart(e.target.value);
                setMinePageNum(1);
              }}
              className="w-36"
            />
            <span className="text-xs text-muted-foreground">至</span>
            <Input
              type="date"
              value={mineEnd}
              onChange={(e) => {
                setMineEnd(e.target.value);
                setMinePageNum(1);
              }}
              className="w-36"
            />
          </div>
          <div className="text-xs text-muted-foreground tabular-nums">
            共 {mineQuery.data?.total ?? 0} 场会议
          </div>
        </>
      );
    }
    if (tab === 'minutes') {
      return (
        <>
          <div className="flex flex-wrap items-center gap-2">
            <div className="relative w-64">
              <IconSearch
                className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground"
                stroke={1.75}
              />
              <Input
                placeholder="搜索会议主题、内容或决议..."
                value={minutesKeywordInput}
                onChange={(e) => setMinutesKeywordInput(e.target.value)}
                className="pl-8"
              />
            </div>
            <div className="w-36">
              <Select
                value={minutesStatus}
                onValueChange={(v) => {
                  setMinutesStatus(String(v ?? 'ALL'));
                  setMinutesPageNum(1);
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {MINUTES_STATUS_OPTIONS.find((o) => o.value === minutesStatus)?.label ?? '全部状态'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {MINUTES_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <div className="text-xs text-muted-foreground tabular-nums">
            共 {minutesQuery.data?.total ?? 0} 份纪要
          </div>
        </>
      );
    }
    return (
      <>
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-xs text-muted-foreground">效能统计区间</span>
          <Input
            type="date"
            value={usageStart}
            onChange={(e) => setUsageStart(e.target.value)}
            className="w-36"
          />
          <span className="text-xs text-muted-foreground">至</span>
          <Input
            type="date"
            value={usageEnd}
            onChange={(e) => setUsageEnd(e.target.value)}
            className="w-36"
          />
        </div>
        <div className="text-xs text-muted-foreground tabular-nums">
          共 {rooms.length} 间会议室
        </div>
      </>
    );
  };

  return (
    <div className="flex min-h-0 min-w-0 flex-1 flex-col">
      <PageHeader
        title="会议中心"
        subtitle="会议室预约看板、个人会议日程、会议纪要与效能分析"
        extraLeft={
          <SegmentedControl<MeetingTabKey>
            size="sm"
            value={tab}
            onChange={(v) => handleTabChange(v)}
            options={[
              { value: 'board', label: '预约看板', icon: <IconCalendar className="size-3.5" stroke={1.75} />, count: rooms.length },
              { value: 'mine', label: '我的会议', icon: <IconUsers className="size-3.5" stroke={1.75} />, count: mineQuery.data?.total },
              { value: 'minutes', label: '会议纪要', icon: <IconFileText className="size-3.5" stroke={1.75} />, count: minutesQuery.data?.total },
              { value: 'rooms', label: '会议室与效能', icon: <IconChartBar className="size-3.5" stroke={1.75} /> },
            ]}
          />
        }
        actions={
          <>
            <Button variant="outline" size="sm" onClick={handleRefresh}>
              <IconRefresh className="size-3.5" stroke={1.75} />
              刷新
            </Button>
            {tab === 'minutes' ? (
              <Button size="sm" onClick={openCreateMinutes}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建纪要
              </Button>
            ) : tab === 'rooms' ? (
              <Button size="sm" onClick={openCreateRoom}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新增会议室
              </Button>
            ) : (
              <Button size="sm" onClick={() => openCreateBooking()}>
                <IconPlus className="size-3.5" stroke={1.75} />
                新建预约
              </Button>
            )}
          </>
        }
        filterBar={renderFilterBar()}
      />

      {/* ==================== Tab 1: 预约看板 ==================== */}
      {tab === 'board' ? (
        <div className="min-h-0 flex-1 space-y-3 overflow-y-auto p-4">
          {boardQuery.isLoading ? (
            <div className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
              <div className="rounded-[14px] border border-[#E5E5E5] bg-card py-10 text-center text-xs text-muted-foreground dark:border-[#2A2A2E]">
                正在加载会议室预约看板...
              </div>
            </div>
          ) : boardLanes.length === 0 ? (
            <div className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
              <div className="rounded-[14px] border border-[#E5E5E5] bg-card py-12 text-center text-xs text-muted-foreground dark:border-[#2A2A2E]">
                当前筛选条件下暂无可用会议室
              </div>
            </div>
          ) : (
            boardLanes.map((lane) => {
              const room = lane.room;
              const tags = parseEquipmentTags(room);
              const meetings = lane.meetings ?? [];
              return (
                <div key={room.roomId} className="rounded-[18px] bg-[#F0F0F0] p-1 dark:bg-[#161618]">
                  <div className="flex flex-col gap-3 rounded-[14px] border border-[#E5E5E5] bg-card p-3.5 shadow-[0_1px_2px_rgba(0,0,0,0.04)] md:flex-row md:items-start dark:border-[#2A2A2E]">
                    <div className="w-full shrink-0 border-b border-border/60 pb-2.5 md:w-64 md:border-r md:border-b-0 md:pr-3.5 md:pb-0">
                      <div className="flex items-center justify-between gap-2">
                        <div className="flex min-w-0 items-center gap-1.5">
                          <IconBuilding className="size-4 shrink-0 text-foreground/70" stroke={1.75} />
                          <span className="truncate text-[13px] font-semibold text-foreground">
                            {room.name}
                          </span>
                        </div>
                        {room.needApprovalFlag === 1 ? (
                          <Badge tone="warning">需审批</Badge>
                        ) : (
                          <Badge tone="success">即约</Badge>
                        )}
                      </div>
                      <div className="mt-1.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
                        <span className="inline-flex items-center gap-1">
                          <IconUsers className="size-3.5" stroke={1.75} />
                          {room.capacity ?? 0} 人
                        </span>
                        <span className="inline-flex items-center gap-1 tabular-nums">
                          <IconClock className="size-3.5" stroke={1.75} />
                          {(room.openTime || '08:30').slice(0, 5)}-
                          {(room.closeTime || '20:00').slice(0, 5)}
                        </span>
                      </div>
                      {room.location ? (
                        <div className="mt-1 truncate text-xs text-muted-foreground">
                          {room.location}
                        </div>
                      ) : null}
                      {tags.length > 0 ? (
                        <div className="mt-2 flex flex-wrap gap-1">
                          {tags.slice(0, 4).map((t) => (
                            <Badge key={t} tone="neutral">
                              {t}
                            </Badge>
                          ))}
                        </div>
                      ) : null}
                    </div>

                    <div className="min-w-0 flex-1">
                      <div className="mb-2 flex items-center justify-between gap-2">
                        <div className="text-xs text-muted-foreground">
                          {lane.unavailableReason ? (
                            <Badge tone="danger">{lane.unavailableReason}</Badge>
                          ) : meetings.length > 0 ? (
                            <span>当日已预约 {meetings.length} 个时段</span>
                          ) : (
                            <span className="text-foreground">全天开放空闲，可直接预约</span>
                          )}
                        </div>
                        <Button
                          variant="outline"
                          size="xs"
                          disabled={Boolean(lane.unavailableReason)}
                          onClick={() => openCreateBooking(room.roomId, boardDate)}
                        >
                          <IconPlus className="size-3" stroke={1.75} />
                          预约此室
                        </Button>
                      </div>

                      {meetings.length > 0 ? (
                        <div className="grid grid-cols-1 gap-2 sm:grid-cols-2 xl:grid-cols-3">
                          {meetings.map((m) => {
                            const st = resolveMeetingStatus(m.status, m.approvalStatus);
                            return (
                              <button
                                key={m.eventId}
                                type="button"
                                onClick={() =>
                                  setSelectedBooking({
                                    eventId: m.eventId,
                                    title: m.title,
                                    roomId: m.roomId,
                                    startTime: m.startTime,
                                    endTime: m.endTime,
                                    status: m.status,
                                    approvalStatus: m.approvalStatus,
                                  })
                                }
                                className="flex cursor-pointer flex-col gap-1 rounded-[10px] border border-[#E5E5E5] bg-[#FAFAFA] p-2.5 text-left transition-colors hover:bg-muted/60 dark:border-[#2A2A2E] dark:bg-[#1E1E22]"
                              >
                                <div className="flex items-center justify-between gap-2">
                                  <span className="text-xs font-semibold tabular-nums text-foreground">
                                    {shortTime(m.startTime)} - {shortTime(m.endTime)}
                                  </span>
                                  <Badge tone={toUiTone(st.tone)}>{st.label}</Badge>
                                </div>
                                <div className="truncate text-xs font-medium text-foreground">
                                  {m.detailsVisible === false ? '已占用（保密会议）' : m.title}
                                </div>
                              </button>
                            );
                          })}
                        </div>
                      ) : (
                        <div className="rounded-[10px] border border-dashed border-border bg-muted/20 px-3 py-3 text-xs text-muted-foreground">
                          暂无占用记录
                        </div>
                      )}
                    </div>
                  </div>
                </div>
              );
            })
          )}
        </div>
      ) : tab === 'mine' ? (
        /* ==================== Tab 2: 我的会议 ==================== */
        <div className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            columns={mineColumns}
            data={mineQuery.data?.items ?? []}
            rowKey={(row) => row.eventId}
            loading={mineQuery.isLoading}
            pageNum={minePageNum}
            pageSize={minePageSize}
            total={mineQuery.data?.total ?? 0}
            onPageChange={setMinePageNum}
            onRowClick={(row) => setSelectedBooking(row)}
            emptyTitle="暂无个人会议"
            emptyDescription="点击右上角“新建预约”发起会议或扩大日期筛选范围"
            className="min-h-0 flex-1"
          />
        </div>
      ) : tab === 'minutes' ? (
        /* ==================== Tab 3: 会议纪要 ==================== */
        <div className="flex min-h-0 flex-1 flex-col p-4">
          <DataTablePro
            columns={minutesColumns}
            data={minutesQuery.data?.items ?? []}
            rowKey={(row) => row.id}
            loading={minutesQuery.isLoading}
            pageNum={minutesPageNum}
            pageSize={minutesPageSize}
            total={minutesQuery.data?.total ?? 0}
            onPageChange={setMinutesPageNum}
            onRowClick={(row) => setSelectedMinutes(row)}
            emptyTitle="暂无会议纪要"
            emptyDescription="点击“新建纪要”整理会议内容并一键派发决议任务"
            className="min-h-0 flex-1"
          />
        </div>
      ) : (
        /* ==================== Tab 4: 会议室与效能配置 ==================== */
        <div className="min-h-0 flex-1 space-y-4 overflow-y-auto p-4">
          <KpiBoard items={usageKpiItems} />

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h2 className="text-[13px] font-semibold text-foreground">会议室档案与预约规则</h2>
              <span className="text-xs text-muted-foreground tabular-nums">共 {rooms.length} 间</span>
            </div>
            <DataTablePro
              columns={roomColumns}
              data={rooms}
              rowKey={(row) => row.roomId}
              loading={roomsQuery.isLoading}
              emptyTitle="暂无会议室"
              emptyDescription="点击右上角“新增会议室”初始化会议空间资源"
            />
          </div>

          <div className="space-y-2">
            <div className="flex items-center justify-between">
              <h2 className="text-[13px] font-semibold text-foreground">会议室使用率效能报表</h2>
              <span className="text-xs text-muted-foreground tabular-nums">
                {usageStart} 至 {usageEnd}
              </span>
            </div>
            <DataTablePro
              columns={usageColumns}
              data={usageItems}
              rowKey={(row, idx) => row.room?.roomId ?? idx}
              loading={usageQuery.isLoading}
              emptyTitle="暂无效能数据"
              emptyDescription="所选时间范围内暂无会议室使用统计记录"
            />
          </div>
        </div>
      )}

      {/* ==================== 会议预约详情抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedBooking)}
        onOpenChange={(open) => {
          if (!open) setSelectedBooking(null);
        }}
        approvalInstanceId={(selectedBooking as { instanceId?: string } | undefined)?.instanceId}
        onApprovalActionCompleted={() => void queryClient.invalidateQueries({ queryKey: ['oa', 'meeting'] })}
        title={selectedBooking?.title || '会议详情'}
        description={
          selectedBooking
            ? `${selectedBooking.startTime?.slice(0, 16) || ''} 至 ${selectedBooking.endTime?.slice(0, 16) || ''}`
            : undefined
        }
        headerExtra={
          selectedBooking ? (
            <Badge
              tone={toUiTone(
                resolveMeetingStatus(
                  selectedBooking.status,
                  selectedBooking.approvalStatus,
                ).tone,
              )}
              dot
            >
              {
                resolveMeetingStatus(
                  selectedBooking.status,
                  selectedBooking.approvalStatus,
                ).label
              }
            </Badge>
          ) : null
        }
        footer={
          selectedBooking ? (
            <div className="flex w-full flex-wrap items-center justify-between gap-2">
              <div className="flex items-center gap-1.5">
                <Button
                  variant="outline"
                  size="sm"
                  disabled={respondBookingMutation.isPending}
                  onClick={() =>
                    respondBookingMutation.mutate({
                      id: selectedBooking.eventId,
                      status: 'ACCEPTED',
                    })
                  }
                >
                  <IconCheck className="size-3.5" stroke={1.75} />
                  接受邀请
                </Button>
                <Button
                  variant="ghost"
                  size="sm"
                  disabled={respondBookingMutation.isPending}
                  onClick={() =>
                    respondBookingMutation.mutate({
                      id: selectedBooking.eventId,
                      status: 'DECLINED',
                    })
                  }
                >
                  <IconX className="size-3.5" stroke={1.75} />
                  谢绝
                </Button>
              </div>
              <div className="flex items-center gap-2">
                {(selectedBooking.status || '').toUpperCase() === 'DRAFT' ? (
                  <Button
                    size="sm"
                    disabled={submitBookingMutation.isPending}
                    onClick={() => submitBookingMutation.mutate(selectedBooking)}
                  >
                    提交预约
                  </Button>
                ) : null}
                {(selectedBooking.status || '').toUpperCase() !== 'CANCELLED' ? (
                  <>
                    <Button
                      variant="outline"
                      size="sm"
                      onClick={() => {
                        const row = selectedBooking;
                        setSelectedBooking(null);
                        openEditBooking(row);
                      }}
                    >
                      编辑
                    </Button>
                    <Button
                      variant="destructive"
                      size="sm"
                      onClick={() => {
                        setCancelTarget(selectedBooking);
                        setCancelReason('');
                      }}
                    >
                      取消会议
                    </Button>
                  </>
                ) : null}
              </div>
            </div>
          ) : null
        }
      >
        {selectedBooking ? (
          <div className="space-y-4">
            <Card>
              <CardHeader>
                <CardTitle>预约信息</CardTitle>
              </CardHeader>
              <CardContent className="grid grid-cols-2 gap-3 text-xs">
                <div>
                  <div className="text-muted-foreground">会议室</div>
                  <div className="mt-1 font-medium text-foreground">
                    {selectedBooking.roomId
                      ? roomMap.get(selectedBooking.roomId)?.name ||
                        `会议室 #${selectedBooking.roomId}`
                      : '线上会议/未指定'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">预计人数</div>
                  <div className="mt-1 font-medium text-foreground">
                    {selectedBooking.expectedAttendees ?? '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">线上平台</div>
                  <div className="mt-1 font-medium text-foreground">
                    {selectedBooking.meetingPlatform || '-'}
                  </div>
                </div>
                <div>
                  <div className="text-muted-foreground">入会链接</div>
                  <div className="mt-1 truncate font-medium text-primary">
                    {selectedBooking.joinUrl ? (
                      <a
                        href={selectedBooking.joinUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="underline"
                      >
                        {selectedBooking.joinUrl}
                      </a>
                    ) : (
                      '-'
                    )}
                  </div>
                </div>
                <div className="col-span-2">
                  <div className="text-muted-foreground">会议议程 / 说明</div>
                  <div className="mt-1 whitespace-pre-wrap rounded-[6px] bg-muted/30 p-2.5 text-foreground">
                    {selectedBooking.description ||
                      (typeof selectedBookingDetail?.description === 'string'
                        ? selectedBookingDetail.description
                        : '暂无会议说明')}
                  </div>
                </div>
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>

      {/* ==================== 新建/编辑预约弹窗 ==================== */}
      <Dialog open={bookingDialogOpen} onOpenChange={setBookingDialogOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>{bookingForm.eventId ? '编辑会议预约' : '新建会议预约'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">会议主题 *</label>
              <Input
                placeholder="例如：Q2 产品迭代评审会"
                value={bookingForm.title}
                onChange={(e) => setBookingForm({ ...bookingForm, title: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">会议室</label>
              <Select
                value={bookingForm.roomId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '__NONE__');
                  setBookingForm({ ...bookingForm, roomId: val === '__NONE__' ? '' : val });
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {bookingForm.roomId
                      ? roomMap.get(Number(bookingForm.roomId))?.name ||
                        `会议室 #${bookingForm.roomId}`
                      : '不指定会议室（纯线上）'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">不指定会议室（纯线上）</SelectItem>
                  {rooms.map((r) => (
                    <SelectItem key={r.roomId} value={String(r.roomId)}>
                      {r.name} ({r.capacity ?? 0}人)
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">预计参会人数</label>
              <Input
                type="number"
                min={1}
                value={bookingForm.expectedAttendees}
                onChange={(e) =>
                  setBookingForm({ ...bookingForm, expectedAttendees: e.target.value })
                }
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">开始时间 *</label>
              <Input
                type="datetime-local"
                value={bookingForm.startTime}
                onChange={(e) => setBookingForm({ ...bookingForm, startTime: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">结束时间 *</label>
              <Input
                type="datetime-local"
                value={bookingForm.endTime}
                onChange={(e) => setBookingForm({ ...bookingForm, endTime: e.target.value })}
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">线上会议平台</label>
              <Input
                placeholder="例如：飞书会议 / 腾讯会议"
                value={bookingForm.meetingPlatform}
                onChange={(e) =>
                  setBookingForm({ ...bookingForm, meetingPlatform: e.target.value })
                }
              />
            </div>

            <div className="space-y-1">
              <label className="font-medium text-foreground">入会链接</label>
              <Input
                placeholder="https://..."
                value={bookingForm.joinUrl}
                onChange={(e) => setBookingForm({ ...bookingForm, joinUrl: e.target.value })}
              />
            </div>

            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">参会人（可选）</label>
              <UnifiedOrgPicker
                mode="user"
                multiple
                placeholder="搜索并选择参会人"
                value={bookingForm.attendeeIdsText
                  .split(/[,，\s]+/)
                  .map((s) => Number(s.trim()))
                  .filter((n) => Number.isFinite(n) && n > 0)}
                onChange={(val) => {
                  const ids = Array.isArray(val) ? val : val ? [val] : [];
                  setBookingForm({ ...bookingForm, attendeeIdsText: ids.join(',') });
                }}
              />
            </div>

            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">会议议程与说明</label>
              <Textarea
                rows={3}
                placeholder="填写会议议题、会前准备材料..."
                value={bookingForm.description}
                onChange={(e) => setBookingForm({ ...bookingForm, description: e.target.value })}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setBookingDialogOpen(false)}>
              取消
            </Button>
            {!bookingForm.eventId ? (
              <Button
                variant="secondary"
                disabled={saveBookingMutation.isPending}
                onClick={() => saveBookingMutation.mutate({ draft: true })}
              >
                存为草稿
              </Button>
            ) : null}
            <Button
              disabled={saveBookingMutation.isPending}
              onClick={() => saveBookingMutation.mutate({ draft: false })}
            >
              {bookingForm.eventId ? '保存修改' : '保存并提交'}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 取消预约确认弹窗 ==================== */}
      <Dialog
        open={Boolean(cancelTarget)}
        onOpenChange={(open) => {
          if (!open) setCancelTarget(null);
        }}
      >
        <DialogContent className="w-[440px]">
          <DialogHeader>
            <DialogTitle>取消会议预约</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 px-5 py-4 text-xs">
            <div className="text-muted-foreground">
              确认取消会议 <strong className="text-foreground">{cancelTarget?.title}</strong>？
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">取消原因 *</label>
              <Textarea
                rows={3}
                placeholder="请输入取消原因（将同步通知参会人）"
                value={cancelReason}
                onChange={(e) => setCancelReason(e.target.value)}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setCancelTarget(null)}>
              返回
            </Button>
            <Button
              variant="destructive"
              disabled={cancelBookingMutation.isPending}
              onClick={() => cancelBookingMutation.mutate()}
            >
              确认取消
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 会议纪要详情抽屉 ==================== */}
      <DetailDrawer
        open={Boolean(selectedMinutes)}
        onOpenChange={(open) => {
          if (!open) setSelectedMinutes(null);
        }}
        title={selectedMinutes?.meetingTitle || '会议纪要详情'}
        description={
          selectedMinutes
            ? `${selectedMinutes.meetingTime?.slice(0, 16) || '-'} · ${selectedMinutes.location || '未填写地点'}`
            : undefined
        }
        headerExtra={
          selectedMinutes ? (
            <Badge
              tone={toUiTone(
                getStatusMeta(selectedMinutes.status || 'DRAFT', MEETING_STATUS_META).tone,
              )}
              dot
            >
              {getStatusMeta(selectedMinutes.status || 'DRAFT', MEETING_STATUS_META).label}
            </Badge>
          ) : null
        }
        footer={
          selectedMinutes ? (
            <div className="flex items-center gap-2">
              {(selectedMinutes.status || '').toUpperCase() !== 'CONFIRMED' ? (
                <>
                  <Button
                    variant="outline"
                    size="sm"
                    onClick={() => {
                      const target = selectedMinutes;
                      setSelectedMinutes(null);
                      openEditMinutes(target);
                    }}
                  >
                    编辑
                  </Button>
                  <Button
                    size="sm"
                    disabled={confirmMinutesMutation.isPending}
                    onClick={() => confirmMinutesMutation.mutate(selectedMinutes.id)}
                  >
                    <IconCheck className="size-3.5" stroke={1.75} />
                    确认纪要
                  </Button>
                </>
              ) : null}
              <Button
                variant="outline"
                size="sm"
                onClick={() => openDispatchDialog(selectedMinutes)}
              >
                <IconSend className="size-3.5" stroke={1.75} />
                派发决议任务
              </Button>
            </div>
          ) : null
        }
      >
        {selectedMinutes ? (
          <div className="space-y-4 text-xs">
            <Card>
              <CardHeader>
                <CardTitle>纪要正文</CardTitle>
              </CardHeader>
              <CardContent className="whitespace-pre-wrap leading-relaxed text-foreground">
                {selectedMinutes.minutesContent || '暂无纪要正文'}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>
                  会议决议与行动项 ({parseMeetingDecisions(selectedMinutes.decisions).length})
                </CardTitle>
              </CardHeader>
              <CardContent>
                {(() => {
                  const items = parseMeetingDecisions(selectedMinutes.decisions);
                  if (items.length === 0) {
                    return <div className="text-muted-foreground">暂无决议记录</div>;
                  }
                  return (
                    <div className="space-y-2.5">
                      {items.map((item, idx) => {
                        const stMeta = item.status
                          ? getStatusMeta(item.status, DECISION_STATUS_META)
                          : item.workTaskId
                            ? DECISION_STATUS_META.DISPATCHED
                            : DECISION_STATUS_META.PENDING;
                        const priMeta = item.priority
                          ? DECISION_PRIORITY_META[item.priority]
                          : undefined;
                        return (
                          <div
                            key={`${item.title}-${idx}`}
                            className="rounded-[10px] border border-border bg-muted/20 p-3"
                          >
                            <div className="flex items-start justify-between gap-2">
                              <div className="flex min-w-0 items-start gap-2">
                                <span className="mt-0.5 inline-flex size-5 shrink-0 items-center justify-center rounded-full bg-primary/10 text-[11px] font-semibold text-primary tabular-nums">
                                  {idx + 1}
                                </span>
                                <span className="font-medium leading-snug text-foreground">
                                  {item.title}
                                </span>
                              </div>
                              <div className="flex shrink-0 items-center gap-1.5">
                                {priMeta ? (
                                  <Badge tone={priMeta.tone}>{priMeta.label}</Badge>
                                ) : null}
                                <Badge tone={toUiTone(stMeta.tone)} dot>
                                  {item.workTaskId ? `${stMeta.label} #${item.workTaskId}` : stMeta.label}
                                </Badge>
                              </div>
                            </div>
                            <div className="mt-2 flex flex-wrap items-center gap-3 pl-7 text-[11px] text-muted-foreground">
                              <span>
                                负责人：
                                <strong className="font-medium text-foreground">
                                  {item.ownerName || (item.ownerId ? `用户 #${item.ownerId}` : '未指派')}
                                </strong>
                              </span>
                              {item.dueDate ? (
                                <span className="tabular-nums">截止日期：{item.dueDate}</span>
                              ) : null}
                            </div>
                            {item.remark ? (
                              <div className="mt-1.5 pl-7 text-[11.5px] leading-relaxed text-muted-foreground">
                                {item.remark}
                              </div>
                            ) : null}
                          </div>
                        );
                      })}
                    </div>
                  );
                })()}
              </CardContent>
            </Card>

            <Card>
              <CardHeader>
                <CardTitle>出席签到记录 ({attendanceList.length})</CardTitle>
              </CardHeader>
              <CardContent>
                {attendanceList.length === 0 ? (
                  <div className="text-muted-foreground">暂无出席登记记录</div>
                ) : (
                  <div className="space-y-1.5">
                    {attendanceList.map((att) => {
                      const rawStatus = att.attendStatus || att.acceptanceStatus || '';
                      const attMeta = rawStatus
                        ? getStatusMeta(rawStatus, ATTENDANCE_STATUS_META)
                        : { label: '已登记', tone: 'info' as OaBadgeTone };
                      return (
                        <div
                          key={att.id}
                          className="flex items-center justify-between rounded-[6px] border border-border bg-muted/20 px-2.5 py-1.5"
                        >
                          <span className="font-medium text-foreground">
                            {att.userName || `用户 #${att.userId ?? att.id}`}
                          </span>
                          <div className="flex items-center gap-2">
                            {att.checkInTime ? (
                              <span className="tabular-nums text-muted-foreground">
                                {att.checkInTime.slice(0, 16)}
                              </span>
                            ) : null}
                            <Badge tone={toUiTone(attMeta.tone)} dot>
                              {attMeta.label}
                            </Badge>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </CardContent>
            </Card>
          </div>
        ) : null}
      </DetailDrawer>

      {/* ==================== 新建/编辑会议纪要弹窗 ==================== */}
      <Dialog open={minutesDialogOpen} onOpenChange={setMinutesDialogOpen}>
        <DialogContent className="w-[680px] max-w-[92vw]">
          <DialogHeader>
            <DialogTitle>{minutesForm.id ? '编辑会议纪要' : '新建会议纪要'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">会议主题 *</label>
              <Input
                placeholder="输入会议主题"
                value={minutesForm.meetingTitle}
                onChange={(e) => setMinutesForm({ ...minutesForm, meetingTitle: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">会议时间</label>
              <Input
                type="datetime-local"
                value={minutesForm.meetingTime}
                onChange={(e) => setMinutesForm({ ...minutesForm, meetingTime: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">会议地点 / 会议室</label>
              <Input
                placeholder="例如：3F 创新会议室"
                value={minutesForm.location}
                onChange={(e) => setMinutesForm({ ...minutesForm, location: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">组织人</label>
              <Input
                placeholder="输入组织人姓名"
                value={minutesForm.organizerName}
                onChange={(e) => setMinutesForm({ ...minutesForm, organizerName: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">关联会议预约（可选）</label>
              <Select
                value={minutesForm.scheduleEventId || '__NONE__'}
                onValueChange={(v) => {
                  const val = String(v ?? '__NONE__');
                  const nextId = val === '__NONE__' ? '' : val;
                  const matched = (mineQuery.data?.items ?? []).find(
                    (m) => String(m.eventId) === nextId,
                  );
                  setMinutesForm({
                    ...minutesForm,
                    scheduleEventId: nextId,
                    meetingTitle: minutesForm.meetingTitle || matched?.title || '',
                    meetingTime: minutesForm.meetingTime || toDatetimeLocal(matched?.startTime),
                  });
                }}
              >
                <SelectTrigger>
                  <SelectValue>
                    {minutesForm.scheduleEventId
                      ? (() => {
                          const found = (mineQuery.data?.items ?? []).find(
                            (m) => String(m.eventId) === minutesForm.scheduleEventId,
                          );
                          return found
                            ? `${found.title} (${found.startTime.slice(0, 16)})`
                            : `会议预约 #${minutesForm.scheduleEventId}`;
                        })()
                      : '不关联会议预约'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="__NONE__">不关联会议预约</SelectItem>
                  {(mineQuery.data?.items ?? []).map((m) => (
                    <SelectItem key={m.eventId} value={String(m.eventId)}>
                      {m.title} ({m.startTime.slice(0, 16)})
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">纪要正文</label>
              <Textarea
                rows={4}
                placeholder="记录会议讨论要点与同步结论..."
                value={minutesForm.minutesContent}
                onChange={(e) => setMinutesForm({ ...minutesForm, minutesContent: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-2">
              <div className="flex items-center justify-between">
                <label className="font-medium text-foreground">
                  会议决议与行动项（{minutesForm.decisionItems.length}）
                </label>
                <Button
                  type="button"
                  variant="outline"
                  size="xs"
                  onClick={() =>
                    setMinutesForm({
                      ...minutesForm,
                      decisionItems: [
                        ...minutesForm.decisionItems,
                        { title: '', dueDate: shiftDate(todayStr, 3), remark: '' },
                      ],
                    })
                  }
                >
                  <IconPlus className="size-3" stroke={1.75} />
                  添加决议项
                </Button>
              </div>
              {minutesForm.decisionItems.length === 0 ? (
                <div className="rounded-[8px] border border-dashed border-border bg-muted/20 px-3 py-3 text-center text-muted-foreground">
                  暂未添加会议决议，点击右上角「添加决议项」录入负责人与截止日期
                </div>
              ) : (
                <div className="space-y-2">
                  {minutesForm.decisionItems.map((item, idx) => (
                    <div
                      key={idx}
                      className="space-y-2 rounded-[8px] border border-border bg-muted/20 p-3"
                    >
                      <div className="flex items-end gap-2">
                        <div className="min-w-0 flex-1 space-y-1">
                          <label className="text-[11px] text-muted-foreground">决议事项 *</label>
                          <Input
                            placeholder="例如：完成 Q2 预算复核并提交财务"
                            value={item.title}
                            onChange={(e) => {
                              const next = [...minutesForm.decisionItems];
                              next[idx] = { ...next[idx], title: e.target.value };
                              setMinutesForm({ ...minutesForm, decisionItems: next });
                            }}
                          />
                        </div>
                        <Button
                          type="button"
                          variant="ghost"
                          size="icon-sm"
                          title="删除决议项"
                          onClick={() =>
                            setMinutesForm({
                              ...minutesForm,
                              decisionItems: minutesForm.decisionItems.filter((_, i) => i !== idx),
                            })
                          }
                        >
                          <IconTrash className="size-3.5 text-muted-foreground" stroke={1.75} />
                        </Button>
                      </div>
                      <div className="grid grid-cols-2 gap-2.5">
                        <div className="space-y-1">
                          <label className="text-[11px] text-muted-foreground">负责人</label>
                          <UnifiedOrgPicker
                            mode="user"
                            placeholder="选择负责人"
                            value={item.ownerId}
                            initialSelectedItems={
                              item.ownerId && item.ownerName
                                ? [{ id: item.ownerId, name: item.ownerName }]
                                : undefined
                            }
                            onChange={(val, items) => {
                              const next = [...minutesForm.decisionItems];
                              const selected = Array.isArray(items) ? items[0] : items;
                              next[idx] = {
                                ...next[idx],
                                ownerId: typeof val === 'number' ? val : undefined,
                                ownerName: selected?.name,
                              };
                              setMinutesForm({ ...minutesForm, decisionItems: next });
                            }}
                          />
                        </div>
                        <div className="space-y-1">
                          <label className="text-[11px] text-muted-foreground">截止日期</label>
                          <Input
                            type="date"
                            value={item.dueDate || ''}
                            onChange={(e) => {
                              const next = [...minutesForm.decisionItems];
                              next[idx] = { ...next[idx], dueDate: e.target.value };
                              setMinutesForm({ ...minutesForm, decisionItems: next });
                            }}
                          />
                        </div>
                      </div>
                      <Input
                        placeholder="补充说明 / 验收标准（可选）"
                        value={item.remark || ''}
                        onChange={(e) => {
                          const next = [...minutesForm.decisionItems];
                          next[idx] = { ...next[idx], remark: e.target.value };
                          setMinutesForm({ ...minutesForm, decisionItems: next });
                        }}
                      />
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="col-span-2 space-y-1.5">
              <label className="font-medium text-foreground">纪要附件（可选）</label>
              <UnifiedFileUploader
                multiple={false}
                maxCount={1}
                bizType="PUBLIC"
                value={
                  minutesForm.attachmentUrl
                    ? [
                        {
                          fileId:
                            Number(/\/file\/(\d+)\/content/.exec(minutesForm.attachmentUrl)?.[1]) || 0,
                          fileName:
                            minutesForm.attachmentUrl.split('/').pop()?.split('?')[0] || '已上传纪要附件',
                          url: minutesForm.attachmentUrl,
                        } satisfies UploadedFileItem,
                      ]
                    : []
                }
                onChange={(files) => {
                  const first = files[0];
                  const nextUrl = first
                    ? first.url || `/api/auth/system/file/${first.fileId}/content`
                    : '';
                  setMinutesForm({ ...minutesForm, attachmentUrl: nextUrl });
                }}
              />
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setMinutesDialogOpen(false)}>
              取消
            </Button>
            <Button
              disabled={saveMinutesMutation.isPending}
              onClick={() => saveMinutesMutation.mutate()}
            >
              保存纪要
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 派发决议工作任务弹窗 ==================== */}
      <Dialog
        open={Boolean(dispatchTarget)}
        onOpenChange={(open) => {
          if (!open) setDispatchTarget(null);
        }}
      >
        <DialogContent className="w-[680px] max-w-[92vw]">
          <DialogHeader>
            <DialogTitle>一键派发会议决议为工作任务</DialogTitle>
          </DialogHeader>
          <div className="space-y-3 overflow-y-auto px-5 py-4 text-xs">
            <div className="flex items-center justify-between">
              <span className="text-muted-foreground">
                来源纪要：<strong className="text-foreground">{dispatchTarget?.meetingTitle}</strong>
              </span>
              <Button
                variant="outline"
                size="xs"
                onClick={() =>
                  setDecisionItems([
                    ...decisionItems,
                    { title: '', assigneeId: '', dueDate: shiftDate(todayStr, 3), description: '' },
                  ])
                }
              >
                <IconPlus className="size-3" stroke={1.75} />
                添加决议项
              </Button>
            </div>

            <div className="space-y-2.5">
              {decisionItems.map((item, idx) => (
                <div
                  key={idx}
                  className="space-y-2 rounded-[8px] border border-border bg-muted/20 p-3"
                >
                  <div className="flex items-end gap-2">
                    <div className="min-w-0 flex-1 space-y-1">
                      <label className="text-[11px] text-muted-foreground">任务标题</label>
                      <Input
                        placeholder="决议执行任务标题"
                        value={item.title}
                        onChange={(e) => {
                          const next = [...decisionItems];
                          next[idx] = { ...next[idx], title: e.target.value };
                          setDecisionItems(next);
                        }}
                      />
                    </div>
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      disabled={decisionItems.length <= 1}
                      onClick={() =>
                        setDecisionItems(decisionItems.filter((_, i) => i !== idx))
                      }
                    >
                      <IconTrash className="size-3.5 text-muted-foreground" stroke={1.75} />
                    </Button>
                  </div>
                  <div className="grid grid-cols-2 gap-2.5">
                    <div className="space-y-1">
                      <label className="text-[11px] text-muted-foreground">负责人</label>
                      <UnifiedOrgPicker
                        mode="user"
                        placeholder="选择负责人"
                        value={item.assigneeId ? Number(item.assigneeId) : undefined}
                        initialSelectedItems={
                          item.assigneeId && item.ownerName
                            ? [{ id: Number(item.assigneeId), name: item.ownerName }]
                            : undefined
                        }
                        onChange={(val, items) => {
                          const next = [...decisionItems];
                          const selected = Array.isArray(items) ? items[0] : items;
                          next[idx] = {
                            ...next[idx],
                            assigneeId: typeof val === 'number' ? String(val) : '',
                            ownerName: selected?.name,
                          };
                          setDecisionItems(next);
                        }}
                      />
                    </div>
                    <div className="space-y-1">
                      <label className="text-[11px] text-muted-foreground">截止日期</label>
                      <Input
                        type="date"
                        value={item.dueDate}
                        onChange={(e) => {
                          const next = [...decisionItems];
                          next[idx] = { ...next[idx], dueDate: e.target.value };
                          setDecisionItems(next);
                        }}
                      />
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDispatchTarget(null)}>
              取消
            </Button>
            <Button
              disabled={dispatchDecisionsMutation.isPending}
              onClick={() => dispatchDecisionsMutation.mutate()}
            >
              <IconSend className="size-3.5" stroke={1.75} />
              确认派发
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 新增/编辑会议室弹窗 ==================== */}
      <Dialog open={roomDialogOpen} onOpenChange={setRoomDialogOpen}>
        <DialogContent className="w-[480px]">
          <DialogHeader>
            <DialogTitle>{roomForm.roomId ? '编辑会议室' : '新增会议室'}</DialogTitle>
          </DialogHeader>
          <div className="grid grid-cols-2 gap-3 px-5 py-4 text-xs">
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">会议室名称 *</label>
              <Input
                placeholder="例如：5F 领航大会议室"
                value={roomForm.name}
                onChange={(e) => setRoomForm({ ...roomForm, name: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">所在位置</label>
              <Input
                placeholder="例如：A座5层东侧"
                value={roomForm.location}
                onChange={(e) => setRoomForm({ ...roomForm, location: e.target.value })}
              />
            </div>
            <div className="space-y-1">
              <label className="font-medium text-foreground">容纳人数</label>
              <Input
                type="number"
                min={1}
                value={roomForm.capacity}
                onChange={(e) => setRoomForm({ ...roomForm, capacity: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">设备配置（逗号分隔）</label>
              <Input
                placeholder="投影仪,电子白板,视频会议终端"
                value={roomForm.equipment}
                onChange={(e) => setRoomForm({ ...roomForm, equipment: e.target.value })}
              />
            </div>
            <div className="col-span-2 space-y-1">
              <label className="font-medium text-foreground">运行状态</label>
              <Select
                value={roomForm.status}
                onValueChange={(v) => setRoomForm({ ...roomForm, status: String(v ?? 'AVAILABLE') })}
              >
                <SelectTrigger>
                  <SelectValue>
                    {ROOM_STATUS_OPTIONS.find((o) => o.value === roomForm.status)?.label ?? '可用'}
                  </SelectValue>
                </SelectTrigger>
                <SelectContent>
                  {ROOM_STATUS_OPTIONS.map((opt) => (
                    <SelectItem key={opt.value} value={opt.value}>
                      {opt.label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </div>
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setRoomDialogOpen(false)}>
              取消
            </Button>
            <Button
              disabled={saveRoomMutation.isPending}
              onClick={() => saveRoomMutation.mutate()}
            >
              保存会议室
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 删除会议室确认弹窗 ==================== */}
      <Dialog
        open={Boolean(deleteRoomTarget)}
        onOpenChange={(open) => {
          if (!open) setDeleteRoomTarget(null);
        }}
      >
        <DialogContent className="w-[420px]">
          <DialogHeader>
            <DialogTitle>删除会议室</DialogTitle>
          </DialogHeader>
          <div className="px-5 py-4 text-xs text-muted-foreground">
            确认删除会议室 <strong className="text-foreground">{deleteRoomTarget?.name}</strong>？此操作不可撤销。
          </div>
          <DialogFooter>
            <Button variant="outline" onClick={() => setDeleteRoomTarget(null)}>
              取消
            </Button>
            <Button
              variant="destructive"
              disabled={deleteRoomMutation.isPending}
              onClick={() => deleteRoomMutation.mutate()}
            >
              确认删除
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      {/* ==================== 会议室预约规则配置弹窗 ==================== */}
      <Dialog open={ruleDialogOpen} onOpenChange={setRuleDialogOpen}>
        <DialogContent className="w-[560px]">
          <DialogHeader>
            <DialogTitle>配置预约规则 · {ruleForm?.roomName}</DialogTitle>
          </DialogHeader>
          {ruleForm ? (
            <div className="grid grid-cols-2 gap-3 overflow-y-auto px-5 py-4 text-xs">
              <div className="space-y-1">
                <label className="font-medium text-foreground">每日开放开始</label>
                <Input
                  type="time"
                  value={ruleForm.openTime}
                  onChange={(e) => setRuleForm({ ...ruleForm, openTime: e.target.value })}
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">每日开放结束</label>
                <Input
                  type="time"
                  value={ruleForm.closeTime}
                  onChange={(e) => setRuleForm({ ...ruleForm, closeTime: e.target.value })}
                />
              </div>

              <div className="col-span-2 space-y-1.5">
                <label className="font-medium text-foreground">可预约工作日</label>
                <div className="flex flex-wrap gap-1.5">
                  {WEEKDAY_OPTIONS.map((d) => {
                    const active = ruleForm.bookableWeekdays.includes(d.value);
                    return (
                      <Button
                        key={d.value}
                        type="button"
                        size="xs"
                        variant={active ? 'default' : 'outline'}
                        onClick={() => toggleRuleWeekday(d.value)}
                      >
                        {d.label}
                      </Button>
                    );
                  })}
                </div>
              </div>

              <div className="space-y-1">
                <label className="font-medium text-foreground">最短时长（分钟）</label>
                <Input
                  type="number"
                  min={5}
                  value={ruleForm.minBookingMinutes}
                  onChange={(e) =>
                    setRuleForm({ ...ruleForm, minBookingMinutes: e.target.value })
                  }
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">最长时长（分钟）</label>
                <Input
                  type="number"
                  min={15}
                  value={ruleForm.maxBookingMinutes}
                  onChange={(e) =>
                    setRuleForm({ ...ruleForm, maxBookingMinutes: e.target.value })
                  }
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">最多提前预约天数</label>
                <Input
                  type="number"
                  min={1}
                  value={ruleForm.advanceBookingDays}
                  onChange={(e) =>
                    setRuleForm({ ...ruleForm, advanceBookingDays: e.target.value })
                  }
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">会后缓冲（分钟）</label>
                <Input
                  type="number"
                  min={0}
                  value={ruleForm.bufferMinutes}
                  onChange={(e) => setRuleForm({ ...ruleForm, bufferMinutes: e.target.value })}
                />
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">是否需要审批</label>
                <Select
                  value={ruleForm.needApprovalFlag}
                  onValueChange={(v) =>
                    setRuleForm({ ...ruleForm, needApprovalFlag: String(v ?? '0') })
                  }
                >
                  <SelectTrigger>
                    <SelectValue>
                      {ruleForm.needApprovalFlag === '1' ? '需要审批' : '免审批自动确认'}
                    </SelectValue>
                  </SelectTrigger>
                  <SelectContent>
                    <SelectItem value="0">免审批自动确认</SelectItem>
                    <SelectItem value="1">需要审批</SelectItem>
                  </SelectContent>
                </Select>
              </div>
              <div className="space-y-1">
                <label className="font-medium text-foreground">指定审批人（可选）</label>
                <UnifiedOrgPicker
                  mode="user"
                  placeholder="选择指定审批人"
                  value={ruleForm.approverId ? Number(ruleForm.approverId) : undefined}
                  onChange={(val) =>
                    setRuleForm({
                      ...ruleForm,
                      approverId: typeof val === 'number' ? String(val) : '',
                    })
                  }
                />
              </div>
              <div className="col-span-2 space-y-1">
                <label className="font-medium text-foreground">标准化设备标签（逗号分隔）</label>
                <Input
                  placeholder="投影仪,白板,视频会议"
                  value={ruleForm.equipmentTagsText}
                  onChange={(e) =>
                    setRuleForm({ ...ruleForm, equipmentTagsText: e.target.value })
                  }
                />
              </div>
            </div>
          ) : null}
          <DialogFooter>
            <Button variant="outline" onClick={() => setRuleDialogOpen(false)}>
              取消
            </Button>
            <Button
              disabled={saveRuleMutation.isPending}
              onClick={() => saveRuleMutation.mutate()}
            >
              保存规则
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

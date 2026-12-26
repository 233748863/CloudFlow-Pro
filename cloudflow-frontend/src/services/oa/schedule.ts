import request from '@/services/http';

export interface ScheduleAttendeeItem {
  userId: number;
  name: string;
}

export interface ScheduleEventVO {
  eventId: number;
  title: string;
  description?: string;
  startTime: string;
  endTime: string;
  isAllDay?: boolean;
  type?: 'MEETING' | 'PERSONAL' | 'WORK' | string;
  roomId?: number;
  creatorId?: number;
  attendees?: string;
  attendeeUsers?: ScheduleAttendeeItem[];
  attendeeNames?: string[];
  joinUrl?: string;
  meetingPlatform?: string;
  status?: string;
  version?: number;
}

export const oaScheduleApi = {
  getMyEvents: (start?: string, end?: string) =>
    request.get<ScheduleEventVO[]>('/oa/schedule/my-events', { params: { start, end } }),
  getToday: () => request.get<ScheduleEventVO[]>('/oa/schedule/today'),
  create: (data: Partial<ScheduleEventVO>) => request.post<boolean>('/oa/schedule', data),
  update: (data: Partial<ScheduleEventVO>) => request.put<boolean>('/oa/schedule', data),
  remove: (id: number, version: number, reason: string) =>
    request.delete<boolean>(`/oa/schedule/${id}`, { params: { version, reason } }),
  cancel: (id: number, version: number, reason: string) =>
    request.put<boolean>(`/oa/schedule/cancel/${id}`, null, { params: { version, reason } }),
};

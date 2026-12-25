import request from '@/services/api/request';
import { normalizePage, type PageResult } from './common';

export interface MeetingRoomVO {
  roomId: number;
  name: string;
  capacity?: number;
  location?: string;
  equipment?: string;
  equipmentTags?: string;
  openTime?: string;
  closeTime?: string;
  bookableWeekdays?: string;
  minBookingMinutes?: number;
  maxBookingMinutes?: number;
  advanceBookingDays?: number;
  needApprovalFlag?: number;
  approverId?: number;
  bufferMinutes?: number;
  photoFileId?: number;
  status?: string;
  version?: number;
}

export interface MeetingOccupancyVO {
  eventId: number;
  title: string;
  roomId: number;
  startTime: string;
  endTime: string;
  bufferedEndTime?: string;
  status?: string;
  approvalStatus?: string;
  detailsVisible?: boolean;
}

export interface MeetingRoomLaneVO {
  room: MeetingRoomVO;
  meetings: MeetingOccupancyVO[];
  unavailableReason?: string;
}

export interface MeetingBookingVO {
  eventId: number;
  title: string;
  description?: string;
  startTime: string;
  endTime: string;
  roomId?: number;
  creatorId?: number;
  attendees?: string;
  joinUrl?: string;
  meetingPlatform?: string;
  status?: string;
  approvalStatus?: string;
  expectedAttendees?: number;
  version?: number;
}

export interface MeetingUsageVO {
  room: MeetingRoomVO;
  usedMinutes?: number;
  bookedMinutes?: number;
  openMinutes?: number;
  usagePercent?: number;
  bookingPercent?: number;
  basis?: string;
  unavailableReason?: string;
}

export interface MeetingMinutesVO {
  id: number;
  meetingTitle: string;
  meetingTime?: string;
  roomId?: string;
  location?: string;
  organizerId?: number;
  organizerName?: string;
  scheduleEventId?: number;
  minutesContent?: string;
  decisions?: string;
  attachmentUrl?: string;
  status?: string;
  confirmedTime?: string;
  attendeeCount?: number;
  version?: number;
}

export interface MeetingAttendanceVO {
  id: number;
  minutesId?: number;
  scheduleEventId?: number;
  userId?: number;
  userName?: string;
  acceptanceStatus?: string;
  attendStatus?: string;
  checkInTime?: string;
  remark?: string;
}

export const oaMeetingApi = {
  listRooms: () => request.get<MeetingRoomVO[]>('/oa/meeting-room/list'),
  getRoom: (id: number) => request.get<MeetingRoomVO>(`/oa/meeting-room/${id}`),
  createRoom: (data: Partial<MeetingRoomVO>) => request.post('/oa/meeting-room', data),
  updateRoom: (data: Partial<MeetingRoomVO>) => request.put('/oa/meeting-room', data),
  deleteRoom: (id: number, version: number) =>
    request.delete(`/oa/meeting-room/${id}`, { params: { version } }),
  saveRoomRule: (id: number, data: Record<string, unknown>) =>
    request.put<MeetingRoomVO>(`/oa/meeting-room/${id}/booking-rule`, data),

  getBoard: async (params: {
    start: string;
    end: string;
    capacity?: number;
    equipment?: string[];
    pageNum?: number;
    pageSize?: number;
  }): Promise<PageResult<MeetingRoomLaneVO>> =>
    normalizePage<MeetingRoomLaneVO>(await request.get('/oa/meeting/board', { params })),

  getMine: async (params: {
    start: string;
    end: string;
    pageNum?: number;
    pageSize?: number;
  }): Promise<PageResult<MeetingBookingVO>> =>
    normalizePage<MeetingBookingVO>(await request.get('/oa/meeting/mine', { params })),

  getBookingDetail: (id: number) => request.get<Record<string, unknown>>(`/oa/meeting/booking/${id}`),
  createBooking: (data: Record<string, unknown>) =>
    request.post<MeetingBookingVO>('/oa/meeting/booking', data),
  updateBooking: (id: number, data: Record<string, unknown>) =>
    request.put<MeetingBookingVO>(`/oa/meeting/booking/${id}`, data),
  submitBooking: (id: number, version: number, confirmParticipantConflicts = false) =>
    request.post<MeetingBookingVO>(`/oa/meeting/booking/${id}/submit`, { version, confirmParticipantConflicts }),
  cancelBooking: (id: number, version: number, reason: string) =>
    request.post<MeetingBookingVO>(`/oa/meeting/booking/${id}/cancel`, { version, reason, targetState: 'CANCELLED' }),
  respondBooking: (id: number, acceptanceStatus: string, remark?: string) =>
    request.post<MeetingAttendanceVO>(`/oa/meeting/booking/${id}/respond`, { acceptanceStatus, remark }),
  getUsage: async (params: { start: string; end: string; pageNum?: number; pageSize?: number }) =>
    normalizePage<MeetingUsageVO>(await request.get('/oa/meeting/usage', { params })),

  listMinutes: async (params?: {
    keyword?: string;
    status?: string;
    scheduleEventId?: number;
    pageNum?: number;
    pageSize?: number;
  }) => normalizePage<MeetingMinutesVO>(await request.get('/oa/meeting/minutes/page', { params })),
  getMinutesDetail: (id: number) => request.get<MeetingMinutesVO>(`/oa/meeting/minutes/${id}`),
  createMinutes: (data: Partial<MeetingMinutesVO>) => request.post('/oa/meeting/minutes', data),
  updateMinutes: (data: Partial<MeetingMinutesVO>) => request.put('/oa/meeting/minutes', data),
  deleteMinutes: (id: number) => request.delete(`/oa/meeting/minutes/${id}`),
  confirmMinutes: (id: number) => request.post(`/oa/meeting/minutes/${id}/confirm`),
  listAttendance: (minutesId: number) =>
    request.get<MeetingAttendanceVO[]>(`/oa/meeting/minutes/${minutesId}/attendance`),
  upsertAttendance: (data: Partial<MeetingAttendanceVO>) =>
    request.post('/oa/meeting/minutes/attendance', data),
  dispatchDecisions: (id: number, decisions?: Array<Record<string, unknown>>) =>
    request.post<number[]>(`/oa/meeting/minutes/${id}/dispatch-decisions`, decisions ?? []),
};

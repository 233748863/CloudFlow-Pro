import request from '@/services/api/request';
import type { PageQueryParams, PageResult } from './types';

export interface HolidayCalendarVO {
  id: number;
  calendarCode: string;
  calendarName: string;
  countryCode?: string;
  timezone?: string;
  isDefault?: number;
  status: string;
  version?: number;
  remark?: string;
}

export interface HolidayDateItemVO {
  id?: number;
  calendarId?: number;
  holidayDate: string;
  dayType: 'WORKDAY' | 'WEEKEND' | 'HOLIDAY' | 'MAKEUP_WORKDAY' | string;
  holidayName?: string;
  isOverride?: boolean;
}

export interface HolidayYearViewVO {
  calendar: HolidayCalendarVO;
  year: number;
  workdayCount: number;
  holidayCount: number;
  makeupWorkdayCount: number;
  days: HolidayDateItemVO[];
}

export function getHolidayCalendarPage(params: PageQueryParams & { calendarName?: string; status?: string }): Promise<PageResult<HolidayCalendarVO>> {
  return request.get<PageResult<HolidayCalendarVO>>('/auth/system/holidays/calendars', { params });
}

export function getHolidayYearView(calendarId: number, year: number): Promise<HolidayYearViewVO> {
  return request.get<HolidayYearViewVO>(`/auth/system/holidays/calendars/${calendarId}/year-view`, {
    params: { year },
  });
}

export function saveHolidayCalendar(payload: Partial<HolidayCalendarVO>, isEdit: boolean): Promise<void> {
  return isEdit
    ? request.put<void>('/auth/system/holidays/calendars', payload)
    : request.post<void>('/auth/system/holidays/calendars', payload);
}

export function deleteHolidayCalendars(ids: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/holidays/calendars/${ids.join(',')}`);
}

export function batchSaveHolidayDates(payload: {
  calendarId: number;
  items: Array<{ holidayDate: string; dayType: string; holidayName?: string }>;
}): Promise<void> {
  return request.post<void>('/auth/system/holidays/dates/batch', payload);
}

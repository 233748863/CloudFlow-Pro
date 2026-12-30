import request from '@/services/http';
import type { PageQueryParams, PageResult } from './types';

export interface HolidayCalendarVO {
  id: number;
  calendarId?: number;
  calendarCode: string;
  calendarName: string;
  countryCode?: string;
  regionCode?: string;
  timezone?: string;
  isDefault?: number;
  defaultFlag?: number;
  status: string;
  version?: number;
  remark?: string;
}

export interface HolidayDateItemVO {
  id?: number;
  calendarId?: number;
  holidayDate: string;
  dayType: 'WORKDAY' | 'WEEKEND' | 'HOLIDAY' | 'MAKEUP_WORKDAY' | string;
  backendDateType?: 'WORKDAY' | 'REST' | 'HOLIDAY' | string;
  holidayName?: string;
  triplePayFlag?: number;
  isOverride?: boolean;
}

export interface HolidayOverrideItemVO {
  id?: number;
  holidayDate: string;
  dateType: 'WORKDAY' | 'REST' | 'HOLIDAY' | string;
  holidayName?: string;
  triplePayFlag?: number;
  remark?: string;
}

export interface HolidayYearViewVO {
  calendar: HolidayCalendarVO;
  year: number;
  workdayCount: number;
  holidayCount: number;
  makeupWorkdayCount: number;
  days: HolidayDateItemVO[];
  overrides: HolidayOverrideItemVO[];
}

interface RawHolidayCalendar {
  calendarId?: number;
  id?: number;
  calendarCode: string;
  calendarName: string;
  regionCode?: string;
  countryCode?: string;
  defaultFlag?: number;
  isDefault?: number;
  status?: string;
  version?: number;
  remark?: string;
}

interface RawDayType {
  date?: string;
  holidayDate?: string;
  dateType?: string;
  dayType?: string;
  holidayName?: string;
  triplePayFlag?: number;
}

interface RawHolidayYearView {
  calendar?: RawHolidayCalendar;
  year: number;
  days?: RawDayType[];
  overrides?: Array<{
    id?: number;
    holidayDate?: string;
    date?: string;
    dateType?: string;
    dayType?: string;
    holidayName?: string;
    triplePayFlag?: number;
    remark?: string;
  }>;
}

function adaptCalendar(raw: RawHolidayCalendar): HolidayCalendarVO {
  const id = Number(raw.calendarId ?? raw.id ?? 0);
  return {
    id,
    calendarId: id,
    calendarCode: raw.calendarCode,
    calendarName: raw.calendarName,
    countryCode: raw.regionCode ?? raw.countryCode,
    regionCode: raw.regionCode ?? raw.countryCode,
    isDefault: raw.defaultFlag ?? raw.isDefault,
    defaultFlag: raw.defaultFlag ?? raw.isDefault,
    status: raw.status || 'ENABLED',
    version: raw.version,
    remark: raw.remark,
  };
}

function isWeekendDate(isoDate: string): boolean {
  const [y, m, d] = isoDate.split('-').map(Number);
  if (!y || !m || !d) return false;
  const dow = new Date(y, m - 1, d).getDay();
  return dow === 0 || dow === 6;
}

export async function getHolidayCalendarPage(
  params: PageQueryParams & { calendarName?: string; status?: string },
): Promise<PageResult<HolidayCalendarVO>> {
  const res = await request.get<PageResult<RawHolidayCalendar>>('/auth/system/holidays/calendars', { params });
  return {
    ...res,
    items: (res?.items ?? []).map(adaptCalendar),
  };
}

export async function getHolidayYearView(calendarId: number, year: number): Promise<HolidayYearViewVO> {
  const raw = await request.get<RawHolidayYearView>(`/auth/system/holidays/calendars/${calendarId}/year-view`, {
    params: { year },
  });
  const overrides: HolidayOverrideItemVO[] = (raw?.overrides ?? [])
    .map((o) => ({
      id: o.id,
      holidayDate: String(o.holidayDate ?? o.date ?? '').slice(0, 10),
      dateType: String(o.dateType ?? o.dayType ?? 'HOLIDAY').toUpperCase(),
      holidayName: o.holidayName,
      triplePayFlag: o.triplePayFlag,
      remark: o.remark,
    }))
    .filter((o) => Boolean(o.holidayDate));
  const overrideMap = new Map<string, HolidayOverrideItemVO>(overrides.map((o) => [o.holidayDate, o]));

  let workdayCount = 0;
  let holidayCount = 0;
  let makeupWorkdayCount = 0;

  const days: HolidayDateItemVO[] = (raw?.days ?? [])
    .map((d) => {
      const iso = String(d.date ?? d.holidayDate ?? '').slice(0, 10);
      const rawType = String(d.dateType ?? d.dayType ?? 'WORKDAY').toUpperCase();
      const ov = overrideMap.get(iso);
      const weekend = isWeekendDate(iso);
      let dayType: HolidayDateItemVO['dayType'] = 'WORKDAY';
      if (rawType === 'HOLIDAY') {
        dayType = 'HOLIDAY';
        holidayCount += 1;
      } else if (rawType === 'WORKDAY' && (weekend || (ov && ov.dateType === 'WORKDAY'))) {
        dayType = 'MAKEUP_WORKDAY';
        workdayCount += 1;
        makeupWorkdayCount += 1;
      } else if (rawType === 'REST' || rawType === 'WEEKEND') {
        dayType = 'WEEKEND';
      } else {
        dayType = 'WORKDAY';
        workdayCount += 1;
      }
      return {
        calendarId,
        holidayDate: iso,
        dayType,
        backendDateType: rawType,
        holidayName: d.holidayName || ov?.holidayName,
        triplePayFlag: d.triplePayFlag,
        isOverride: Boolean(ov),
      };
    })
    .filter((d) => Boolean(d.holidayDate));

  return {
    calendar: raw?.calendar ? adaptCalendar(raw.calendar) : { id: calendarId, calendarId, calendarCode: '', calendarName: '', status: 'ENABLED' },
    year: raw?.year ?? year,
    workdayCount,
    holidayCount,
    makeupWorkdayCount,
    days,
    overrides,
  };
}

export function saveHolidayCalendar(payload: Partial<HolidayCalendarVO>, isEdit: boolean): Promise<void> {
  const body = {
    calendarId: isEdit ? (payload.calendarId ?? payload.id) : undefined,
    calendarCode: payload.calendarCode,
    calendarName: payload.calendarName,
    regionCode: payload.regionCode ?? payload.countryCode ?? 'CN',
    defaultFlag: payload.defaultFlag ?? payload.isDefault ?? 0,
    status: payload.status === '0' ? 'ENABLED' : payload.status === '1' ? 'DISABLED' : (payload.status || 'ENABLED'),
    remark: payload.remark,
    version: payload.version,
  };
  return isEdit
    ? request.put<void>('/auth/system/holidays/calendars', body)
    : request.post<void>('/auth/system/holidays/calendars', body);
}

export function deleteHolidayCalendars(ids: number[]): Promise<void> {
  return request.delete<void>(`/auth/system/holidays/calendars/${ids.join(',')}`);
}

export function batchSaveHolidayDates(payload: {
  calendarId: number;
  yearNo: number;
  dates: Array<{ holidayDate: string; dateType: string; holidayName?: string; triplePayFlag?: number }>;
}): Promise<void> {
  return request.post<void>('/auth/system/holidays/dates/batch', payload);
}

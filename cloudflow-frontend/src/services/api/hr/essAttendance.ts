import { http } from '@/services/http';
import { downloadAuthorizedFile } from '../file';
import { downloadBlob } from '@/utils/download';

export { attendanceLocationMessage, validateAttendancePhoto, locateForAttendance } from '@/utils/attendanceCheckin';

export interface AttendanceShift {
  shiftId: number;
  shiftName: string;
  attendanceDate: string;
  startTime: string;
  endTime: string;
}

export interface AttendanceCheckin {
  checkinId: number;
  checkTime: string;
  attendanceDate: string;
  logType: 'IN' | 'OUT';
  locationValidFlag: number | null;
  offshiftFlag: number | null;
  photoFileId?: number;
}

export interface TodayAttendance {
  today: string;
  serverTime: string;
  shift: AttendanceShift | null;
  inShift: AttendanceShift | null;
  outShift: AttendanceShift | null;
  checkins: AttendanceCheckin[];
}

export const getTodayAttendance = () => http.get<TodayAttendance>('/hr/ess/attendance/today');

export const uploadAttendancePhoto = (file: File) => {
  const form = new FormData();
  form.append('file', file);
  return http.post<{ fileId: number; fileName: string }>('/hr/ess/attendance/photos', form, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
};

export const submitAttendanceCheckin = (data: {
  logType: 'IN' | 'OUT';
  latitude: number;
  longitude: number;
  photoFileId?: number;
}) => http.post<number>('/hr/ess/attendance/checkins', data);

export async function downloadAttendancePhoto(fileId: number, checkinId: number) {
  const blob = await downloadAuthorizedFile(
    { bizType: 'HR_ATTENDANCE_PHOTO', bizId: String(fileId), fileId },
    new AbortController().signal,
  );
  const ext = blob.type.includes('png') ? 'png' : blob.type.includes('webp') ? 'webp' : 'jpg';
  downloadBlob(blob, `考勤照片-${checkinId}.${ext}`);
}

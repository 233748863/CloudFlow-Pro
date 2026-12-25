import type { PageResult } from '@/types';
import { hrAttendanceApi } from '@/services/hr/attendance';
import type { HrLeaveTypeVO, HrTimeRequestVO } from '@/services/hr/types';
import {
  getHrSelfServiceRestrictionMessage,
  isHrSelfServiceCreatableEmployee,
  resolveCurrentEmployee,
} from '@/services/api/hr/self-service';

export type HrLeaveTypeOption = HrLeaveTypeVO & {
  leaveName?: string;
  leaveCode?: string;
  unit?: string;
  status?: number;
};

export interface LeaveApplication {
  id?: number;
  applicationNo?: string;
  employeeId?: number;
  employeeName?: string;
  leaveTypeId: number;
  leaveTypeName?: string;
  startTime: string;
  endTime: string;
  duration: number;
  unit: string;
  periodType?: string;
  reason: string;
  status?: string;
  processInstanceId?: string | null;
  createTime?: string;
  updateTime?: string;
}

export interface LeaveApplicationForm {
  leaveTypeId: number;
  startTime: string;
  endTime: string;
  duration: number;
  unit: string;
  periodType?: string;
  reason: string;
}

const mapRecord = (item: HrTimeRequestVO): LeaveApplication => ({
  id: item.id,
  applicationNo: item.requestNo,
  employeeId: item.employeeId,
  employeeName: item.employeeName,
  leaveTypeId: item.leaveTypeId ?? 0,
  startTime: item.startTime || '',
  endTime: item.endTime || '',
  duration: Number(item.durationDays || 0),
  unit: 'DAY',
  reason: item.reason || '',
  status: item.status,
  processInstanceId: item.processInstanceId ?? null,
});

const assertSelfServiceEmployee = async (actionLabel: string) => {
  const employee = await resolveCurrentEmployee();
  if (!isHrSelfServiceCreatableEmployee(employee)) {
    throw new Error(getHrSelfServiceRestrictionMessage(employee, actionLabel));
  }
  return employee;
};

export const leaveApplicationApi = {
  listLeaveTypes: async (): Promise<HrLeaveTypeOption[]> => {
    const list = await hrAttendanceApi.listLeaveTypes();
    return list.map((item) => ({
      ...item,
      leaveName: item.typeName,
      leaveCode: item.typeCode,
      unit: 'DAY',
      status: item.status ?? 1,
    }));
  },

  list: async (params: {
    pageNum?: number;
    pageSize?: number;
    status?: string;
    leaveTypeId?: number;
    userId?: number;
  }): Promise<PageResult<LeaveApplication>> => {
    const employee = await resolveCurrentEmployee(params.userId);
    const items = await hrAttendanceApi.listTimeRequests({
      employeeId: employee.id,
      requestType: 'LEAVE',
      status: params.status?.trim() || undefined,
    });
    const records = items.map(mapRecord);
    return {
      total: records.length,
      rows: records,
      records,
    } as PageResult<LeaveApplication>;
  },

  add: async (data: LeaveApplicationForm) => {
    const employee = await assertSelfServiceEmployee('新建请假申请');
    const id = await hrAttendanceApi.createTimeRequest({
      employeeId: employee.id,
      requestType: 'LEAVE',
      leaveTypeId: data.leaveTypeId,
      startTime: data.startTime,
      endTime: data.endTime,
      duration: Number(data.duration),
      unit: data.unit,
      reason: data.reason.trim(),
    });
    return { id };
  },

  remove: async (ids: number[]) => {
    await Promise.all(ids.map((id) => hrAttendanceApi.changeTimeRequestStatus(id, 'cancel')));
    return true;
  },

  submit: async (id: number) => {
    await assertSelfServiceEmployee('提交请假申请');
    await hrAttendanceApi.changeTimeRequestStatus(id, 'submit');
    return true;
  },

  cancel: async (id: number) => hrAttendanceApi.changeTimeRequestStatus(id, 'cancel'),
};

package com.cloudflow.hr.service;

import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.hr.domain.dto.HrAttendanceAppealPayload;
import com.cloudflow.hr.domain.dto.attendance.HrAttendanceCommonQueryDTO;
import com.cloudflow.hr.domain.vo.attendance.HrAttendanceAppealVO;

import java.util.List;

/**
 * 考勤异常申诉服务（统一经由工作流 HR_ATTENDANCE_APPEAL 审批，审批通过回调自动写入 MANUAL 打卡并重算考勤）。
 */
public interface IHrAttendanceAppealService {

    /** 分页查询考勤申诉列表。 */
    PageResult<HrAttendanceAppealVO> pageAppeals(HrAttendanceCommonQueryDTO query);

    /** 本人申诉，包含管理人员代录的本人申诉。 */
    List<HrAttendanceAppealVO> ownAppeals();

    /** 提交申诉并经 Outbox 启动 HR_ATTENDANCE_APPEAL 审批流。 */
    Long submit(HrAttendanceAppealPayload payload);

    /** 已废除直批后门，保留签名返回工作流强约束异常。 */
    void managerReview(Long id, boolean pass, String remark);

    /** 已废除直批后门，保留签名返回工作流强约束异常。 */
    void hrReview(Long id, String finalDecision, String remark);

    /** 申请人撤回并联动撤回工作流实例。 */
    void cancel(Long id);

    HrAttendanceAppealVO getDetail(Long id);
}

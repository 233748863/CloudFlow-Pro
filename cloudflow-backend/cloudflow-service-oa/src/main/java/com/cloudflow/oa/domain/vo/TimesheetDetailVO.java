package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.dto.TimesheetSaveDTO;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class TimesheetDetailVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private TimesheetVO timesheet;
    private List<TimesheetDetailItemVO> details;

    public static TimesheetDetailVO from(TimesheetSaveDTO dto, boolean canViewCost) {
        if (dto == null) {
            return null;
        }
        TimesheetDetailVO vo = new TimesheetDetailVO();
        vo.setTimesheet(TimesheetVO.from(dto.getTimesheet(), canViewCost));
        vo.setDetails(dto.getDetails() == null
                ? List.of()
                : dto.getDetails().stream().map(item -> TimesheetDetailItemVO.from(item, canViewCost)).toList());
        return vo;
    }
}

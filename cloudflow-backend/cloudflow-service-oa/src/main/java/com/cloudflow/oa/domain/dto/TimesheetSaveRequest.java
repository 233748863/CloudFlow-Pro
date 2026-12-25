package com.cloudflow.oa.domain.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

@Data
public class TimesheetSaveRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private TimesheetRequest timesheet;
    private List<TimesheetDetailItemRequest> details;

    public TimesheetSaveDTO toDto() {
        TimesheetSaveDTO dto = new TimesheetSaveDTO();
        dto.setTimesheet(this.timesheet == null ? null : this.timesheet.toEntity());
        dto.setDetails(this.details == null ? null : this.details.stream().map(TimesheetDetailItemRequest::toEntity).toList());
        return dto;
    }
}

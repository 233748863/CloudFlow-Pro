package com.cloudflow.auth.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

@Data
@TableName("sys_dept")
public class SysDept {
    @TableId(type = IdType.AUTO)
    private Long deptId;
    private Long tenantId;
    private Long parentId;
    private String ancestors;
    private String deptName;
    private Integer orderNum;
    private Long leaderUserId;
    private String phone;
    private String email;
    /** 节假日日历归属，空值时回退租户默认日历。 */
    private Long holidayCalendarId;
    private String status;
    private Integer deleted;
    @Version
    private Integer version;
}

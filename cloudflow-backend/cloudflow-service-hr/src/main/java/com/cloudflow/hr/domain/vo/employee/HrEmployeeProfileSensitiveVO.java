package com.cloudflow.hr.domain.vo.employee;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * HR 员工档案敏感明文聚合 VO（仅在授权校验与审计留痕后，经受控解敏上下文返回）。
 */
@Data
@Schema(name = "HrEmployeeProfileSensitiveVO", description = "HR 员工档案敏感明文聚合 VO")
public class HrEmployeeProfileSensitiveVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "员工 ID")
    private Long employeeId;

    @Schema(description = "手机号明文")
    private String phone;

    @Schema(description = "邮箱明文")
    private String email;

    @Schema(description = "个人证件明文明细")
    private List<DocumentSensitiveItem> documents;

    @Schema(description = "工资卡明文明细")
    private List<BankCardSensitiveItem> bankCards;

    @Schema(description = "紧急联系人明文明细")
    private List<EmergencyContactSensitiveItem> emergencyContacts;

    @Schema(description = "家庭成员明文明细")
    private List<FamilyMemberSensitiveItem> familyMembers;

    @Data
    public static class DocumentSensitiveItem implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;
        private String documentNo;
    }

    @Data
    public static class BankCardSensitiveItem implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;
        private String accountNo;
    }

    @Data
    public static class EmergencyContactSensitiveItem implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;
        private String phone;
        private String address;
    }

    @Data
    public static class FamilyMemberSensitiveItem implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;
        private String phone;
        private String idCardNo;
    }
}

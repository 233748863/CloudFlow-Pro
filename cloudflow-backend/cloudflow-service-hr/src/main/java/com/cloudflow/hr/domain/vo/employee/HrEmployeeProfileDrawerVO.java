package com.cloudflow.hr.domain.vo.employee;

import com.cloudflow.hr.domain.vo.ess.HrBankCardVO;
import com.cloudflow.hr.domain.vo.ess.HrFamilyMemberVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 员工 360 档案抽屉一次性聚合 VO（单请求消除员工详情抽屉 7+ 次串行请求）。
 */
@Data
@Schema(name = "HrEmployeeProfileDrawerVO", description = "员工360档案抽屉聚合VO")
public class HrEmployeeProfileDrawerVO {

    private HrEmployeeVO employee;

    private Boolean canViewPlaintext;

    private String familyName;

    private String levelName;

    private String compGradeName;

    private BigDecimal currentTotalSalary;

    private LocalDate compEffectiveDate;

    private List<HrEmployeeContractVO> contracts;

    private List<HrEmployeeDocumentVO> documents;

    private List<HrEmergencyContactVO> emergencyContacts;

    private List<HrBankCardVO> bankCards;

    private List<HrFamilyMemberVO> familyMembers;

    private List<SkillSummary> skills;

    @Data
    public static class SkillSummary {
        private Long employeeSkillId;
        private Long skillId;
        private String skillName;
        private Integer currentLevel;
        private String assessmentStatus;
        private LocalDate expireDate;
    }
}

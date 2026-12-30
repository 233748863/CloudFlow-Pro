package com.cloudflow.hr.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.audit.domain.SysAuditLogEntity;
import com.cloudflow.common.audit.mapper.SysAuditLogMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.cloudflow.hr.client.AuthServiceClient;
import com.cloudflow.hr.client.dto.UserUpdateDTO;
import com.cloudflow.hr.domain.dto.HrEmergencyContactPayload;
import com.cloudflow.hr.domain.dto.HrEmployeeContractPayload;
import com.cloudflow.hr.domain.dto.HrEmployeeDocumentPayload;
import com.cloudflow.hr.domain.dto.HrEmployeePayload;
import com.cloudflow.hr.domain.dto.employee.HrEmployeeCommonQueryDTO;
import com.cloudflow.hr.domain.entity.HrBankCard;
import com.cloudflow.hr.domain.entity.HrCompGrade;
import com.cloudflow.hr.domain.entity.HrEmergencyContact;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrEmployeeComp;
import com.cloudflow.hr.domain.entity.HrEmployeeContract;
import com.cloudflow.hr.domain.entity.HrEmployeeDocument;
import com.cloudflow.hr.domain.entity.HrEmployeeSkill;
import com.cloudflow.hr.domain.entity.HrFamilyMember;
import com.cloudflow.hr.domain.entity.HrJobLevel;
import com.cloudflow.hr.domain.entity.HrPosition;
import com.cloudflow.hr.domain.entity.HrPositionFamily;
import com.cloudflow.hr.domain.entity.HrSkill;
import com.cloudflow.hr.domain.vo.employee.HrEmergencyContactVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeContractVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeDocumentVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeProfileDrawerVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeProfileSensitiveVO;
import com.cloudflow.hr.domain.vo.employee.HrEmployeeVO;
import com.cloudflow.hr.domain.vo.ess.HrBankCardVO;
import com.cloudflow.hr.domain.vo.ess.HrFamilyMemberVO;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrBankCardMapper;
import com.cloudflow.hr.mapper.HrCompGradeMapper;
import com.cloudflow.hr.mapper.HrEmergencyContactMapper;
import com.cloudflow.hr.mapper.HrEmployeeCompMapper;
import com.cloudflow.hr.mapper.HrEmployeeContractMapper;
import com.cloudflow.hr.mapper.HrEmployeeDocumentMapper;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrEmployeeSkillMapper;
import com.cloudflow.hr.mapper.HrFamilyMemberMapper;
import com.cloudflow.hr.mapper.HrJobLevelMapper;
import com.cloudflow.hr.mapper.HrPositionFamilyMapper;
import com.cloudflow.hr.mapper.HrPositionMapper;
import com.cloudflow.hr.mapper.HrSkillMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * HR 员工档案与 360 详情聚合服务（纯强类型实现，消除 N+1 列表查与万能反射）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrEmployeeService {

    private static final String PERM_EMPLOYEE_SENSITIVE = "hr:employees:sensitive";

    private final HrEmployeeMapper employeeMapper;
    private final HrEmployeeContractMapper contractMapper;
    private final HrEmployeeDocumentMapper documentMapper;
    private final HrEmergencyContactMapper emergencyContactMapper;
    private final HrBankCardMapper bankCardMapper;
    private final HrFamilyMemberMapper familyMemberMapper;
    private final HrEmployeeCompMapper employeeCompMapper;
    private final HrCompGradeMapper compGradeMapper;
    private final HrEmployeeSkillMapper employeeSkillMapper;
    private final HrSkillMapper skillMapper;
    private final HrPositionMapper positionMapper;
    private final HrPositionFamilyMapper familyMapper;
    private final HrJobLevelMapper levelMapper;
    private final HrOrganizationService organizationService;
    private final HrOrgDirectoryService orgDirectoryService;
    private final HrDomainGuardService guardService;
    private final AuthServiceClient authServiceClient;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<SysAuditLogMapper> sysAuditLogMapperProvider;

    public HrEmployeeVO getCurrentEmployee() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            return null;
        }
        HrEmployee entity = employeeMapper.selectByTenantAndUserId(guardService.currentTenantId(), userId);
        if (entity == null) {
            return null;
        }
        return enrichSingle(entity);
    }

    public PageResult<HrEmployeeVO> pageEmployees(HrEmployeeCommonQueryDTO query) {
        long pageNum = query != null && query.getPageNum() != null ? query.getPageNum() : 1L;
        long pageSize = query != null && query.getPageSize() != null ? query.getPageSize() : 20L;
        Page<HrEmployee> page = employeeMapper.selectScopedPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query,
                guardService.employeeReadScope());
        List<HrEmployeeVO> enriched = enrichBatch(page.getRecords());
        return PageResult.of(enriched, page.getTotal(), page.getCurrent(), page.getSize());
    }

    public HrEmployeeVO getEmployee(Long id) {
        HrEmployee entity = requireVisibleEmployee(id);
        return enrichSingle(entity);
    }

    /**
     * 员工 360 详情抽屉单请求聚合接口：一次性返回基础信息、组织职级、合同、证件、紧急联系人、银行卡、家庭成员、在生效薪酬与技能。
     */
    public HrEmployeeProfileDrawerVO getProfileDrawer(Long employeeId) {
        HrEmployee employee = requireVisibleEmployee(employeeId);
        long tenantId = guardService.currentTenantId();
        HrEmployeeProfileDrawerVO drawer = new HrEmployeeProfileDrawerVO();
        drawer.setEmployee(enrichSingle(employee));
        drawer.setCanViewPlaintext(canRevealEmployeeSensitive(employee));

        if (employee.getPositionId() != null) {
            HrPosition position = positionMapper.selectById(employee.getPositionId());
            if (position != null && Objects.equals(position.getTenantId(), tenantId)) {
                if (position.getFamilyId() != null) {
                    HrPositionFamily family = familyMapper.selectById(position.getFamilyId());
                    if (family != null) {
                        drawer.setFamilyName(family.getFamilyName());
                    }
                }
                if (position.getLevelId() != null) {
                    HrJobLevel level = levelMapper.selectById(position.getLevelId());
                    if (level != null) {
                        drawer.setLevelName(level.getLevelName());
                    }
                }
            }
        }

        drawer.setContracts(listContracts(employeeId));
        drawer.setDocuments(listDocuments(employeeId));
        drawer.setEmergencyContacts(listEmergencyContacts(employeeId));

        List<HrBankCard> cards = bankCardMapper.selectByEmployee(tenantId, employeeId);
        List<HrBankCardVO> cardVos = new ArrayList<>(cards.size());
        for (HrBankCard card : cards) {
            HrBankCardVO vo = objectMapper.convertValue(card, HrBankCardVO.class);
            cardVos.add(guardService.maskIfNotPrivileged(vo, HrBankCardVO.class));
        }
        drawer.setBankCards(cardVos);

        List<HrFamilyMember> members = familyMemberMapper.selectByEmployee(tenantId, employeeId);
        List<HrFamilyMemberVO> memberVos = new ArrayList<>(members.size());
        for (HrFamilyMember member : members) {
            HrFamilyMemberVO vo = objectMapper.convertValue(member, HrFamilyMemberVO.class);
            memberVos.add(guardService.maskIfNotPrivileged(vo, HrFamilyMemberVO.class));
        }
        drawer.setFamilyMembers(memberVos);

        if (guardService.isPrivilegedUser()) {
            HrEmployeeComp comp = employeeCompMapper.selectByEmployee(tenantId, employeeId)
                    .stream()
                    .filter(c -> "ACTIVE".equals(c.getStatus()) || "EFFECTIVE".equals(c.getStatus()))
                    .findFirst()
                    .orElse(null);
            if (comp != null) {
                drawer.setCurrentTotalSalary(comp.getTotalSalary());
                drawer.setCompEffectiveDate(comp.getEffectiveDate());
                if (comp.getGradeId() != null) {
                    HrCompGrade grade = compGradeMapper.selectById(comp.getGradeId());
                    if (grade != null) {
                        drawer.setCompGradeName(grade.getGradeName());
                    }
                }
            }
        }

        List<HrEmployeeSkill> empSkills = employeeSkillMapper.selectCurrentByEmployee(tenantId, employeeId);
        List<HrEmployeeProfileDrawerVO.SkillSummary> skillSummaries = new ArrayList<>(empSkills.size());
        if (!empSkills.isEmpty()) {
            Set<Long> skillIds = new LinkedHashSet<>();
            for (HrEmployeeSkill item : empSkills) {
                if (item.getSkillId() != null) {
                    skillIds.add(item.getSkillId());
                }
            }
            Map<Long, String> skillNames = new LinkedHashMap<>();
            if (!skillIds.isEmpty()) {
                for (HrSkill s : skillMapper.selectBatchIds(skillIds)) {
                    if (s != null && s.getSkillId() != null) {
                        skillNames.put(s.getSkillId(), s.getSkillName());
                    }
                }
            }
            for (HrEmployeeSkill item : empSkills) {
                HrEmployeeProfileDrawerVO.SkillSummary summary = new HrEmployeeProfileDrawerVO.SkillSummary();
                summary.setEmployeeSkillId(item.getEmployeeSkillId());
                summary.setSkillId(item.getSkillId());
                summary.setSkillName(skillNames.get(item.getSkillId()));
                summary.setCurrentLevel(item.getCurrentLevel());
                summary.setAssessmentStatus(item.getAssessmentStatus());
                summary.setExpireDate(item.getExpireDate());
                skillSummaries.add(summary);
            }
        }
        drawer.setSkills(skillSummaries);
        return drawer;
    }

    /**
     * 受控查看员工档案敏感明文（基础联系方式、证件号、银行卡号、紧急联系人及家庭成员联系方式）。
     * 仅限本人或具备 HR 敏感档案查看权限的角色，无论成功还是拒绝均同步写入 HR 审计日志与系统高危审计日志。
     */
    public HrEmployeeProfileSensitiveVO getEmployeeSensitive(Long employeeId) {
        HrEmployee employee = requireVisibleEmployee(employeeId);
        if (!canRevealEmployeeSensitive(employee)) {
            guardService.writeAuditLog("hr_employee", employeeId, "VIEW_SENSITIVE_DENY",
                    null, Map.of("reason", "角色或权限不足"));
            writeSysAuditLog("查看员工档案敏感明文(拒绝)", "HR_EMPLOYEE:" + employeeId, "原因=角色或权限不足");
            throw new ServiceException("无权查看员工档案敏感明文", ErrorCodeConstants.FORBIDDEN);
        }

        String fields = "phone,email,documents.documentNo,bankCards.accountNo,emergencyContacts.phone,familyMembers.phone";
        guardService.writeAuditLog("hr_employee", employeeId, "VIEW_SENSITIVE",
                null, Map.of("fields", fields));
        writeSysAuditLog("查看员工档案敏感明文", "HR_EMPLOYEE:" + employeeId, "字段=" + fields);

        long tenantId = guardService.currentTenantId();
        SensitiveContext.allowPlaintextForCurrentRequest();

        HrEmployeeProfileSensitiveVO vo = new HrEmployeeProfileSensitiveVO();
        vo.setEmployeeId(employee.getId());
        vo.setPhone(employee.getPhone());
        vo.setEmail(employee.getEmail());

        List<HrEmployeeDocument> docs = documentMapper.selectByEmployee(tenantId, employeeId);
        List<HrEmployeeProfileSensitiveVO.DocumentSensitiveItem> docItems = new ArrayList<>(docs.size());
        for (HrEmployeeDocument doc : docs) {
            HrEmployeeProfileSensitiveVO.DocumentSensitiveItem item = new HrEmployeeProfileSensitiveVO.DocumentSensitiveItem();
            item.setId(doc.getId());
            item.setDocumentNo(doc.getDocumentNo());
            docItems.add(item);
        }
        vo.setDocuments(docItems);

        List<HrBankCard> cards = bankCardMapper.selectByEmployee(tenantId, employeeId);
        List<HrEmployeeProfileSensitiveVO.BankCardSensitiveItem> cardItems = new ArrayList<>(cards.size());
        for (HrBankCard card : cards) {
            HrEmployeeProfileSensitiveVO.BankCardSensitiveItem item = new HrEmployeeProfileSensitiveVO.BankCardSensitiveItem();
            item.setId(card.getId());
            item.setAccountNo(card.getAccountNo());
            cardItems.add(item);
        }
        vo.setBankCards(cardItems);

        List<HrEmergencyContact> contacts = emergencyContactMapper.selectByEmployee(tenantId, employeeId);
        List<HrEmployeeProfileSensitiveVO.EmergencyContactSensitiveItem> contactItems = new ArrayList<>(contacts.size());
        for (HrEmergencyContact contact : contacts) {
            HrEmployeeProfileSensitiveVO.EmergencyContactSensitiveItem item = new HrEmployeeProfileSensitiveVO.EmergencyContactSensitiveItem();
            item.setId(contact.getId());
            item.setPhone(contact.getPhone());
            item.setAddress(contact.getAddress());
            contactItems.add(item);
        }
        vo.setEmergencyContacts(contactItems);

        List<HrFamilyMember> members = familyMemberMapper.selectByEmployee(tenantId, employeeId);
        List<HrEmployeeProfileSensitiveVO.FamilyMemberSensitiveItem> memberItems = new ArrayList<>(members.size());
        for (HrFamilyMember member : members) {
            HrEmployeeProfileSensitiveVO.FamilyMemberSensitiveItem item = new HrEmployeeProfileSensitiveVO.FamilyMemberSensitiveItem();
            item.setId(member.getId());
            item.setPhone(member.getPhone());
            item.setIdCardNo(member.getIdCardNo());
            memberItems.add(item);
        }
        vo.setFamilyMembers(memberItems);
        return vo;
    }

    public boolean canRevealEmployeeSensitive(HrEmployee employee) {
        Long currentUserId = UserContext.getUserId();
        if (employee != null && currentUserId != null && Objects.equals(currentUserId, employee.getUserId())) {
            return true;
        }
        if (guardService.isPrivilegedUser()) {
            return true;
        }
        Set<String> permissions = UserContext.getPermissions();
        return permissions != null
                && (permissions.contains("*:*:*")
                || permissions.contains("*:*")
                || permissions.contains("*")
                || permissions.contains(PERM_EMPLOYEE_SENSITIVE)
                || permissions.contains("hr:employees:edit"));
    }

    private void writeSysAuditLog(String action, String businessId, String detail) {
        SysAuditLogMapper auditLogMapper = sysAuditLogMapperProvider.getIfAvailable();
        if (auditLogMapper == null) {
            return;
        }
        try {
            SysAuditLogEntity entry = new SysAuditLogEntity();
            entry.setTenantId(guardService.currentTenantId());
            entry.setBizModule("hr");
            entry.setAuditName(action);
            entry.setAuditField(businessId);
            entry.setAfterVal(detail);
            entry.setHighRisk(1);
            entry.setRiskLevel("HIGH");
            entry.setCreateBy(guardService.currentUserName());
            entry.setCreateTime(LocalDateTime.now());
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.warn("写入员工敏感明文查看系统审计日志失败: target={}, error={}", businessId, ex.getMessage());
        }
    }

    /**
     * 仅供唯一入职审批通过回调与历史花名册 Excel 导入使用；不向前端暴露直接建档接口。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createEmployeeInternal(HrEmployeePayload payload, boolean adjustHeadcount) {
        if (payload == null || !StringUtils.hasText(payload.getEmployeeNo()) || !StringUtils.hasText(payload.getName())) {
            throw new HrBusinessException("INVALID_PARAMETER", "工号和姓名不能为空");
        }
        long tenantId = guardService.currentTenantId();
        HrEmployee entity = objectMapper.convertValue(payload, HrEmployee.class);
        entity.setId(null);
        entity.setTenantId(tenantId);
        if (!StringUtils.hasText(entity.getEmployeeType())) {
            entity.setEmployeeType("FULL_TIME");
        }
        if (!StringUtils.hasText(entity.getEmployeeStatus())) {
            entity.setEmployeeStatus("PROBATION");
        }
        entity.setDeleted(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        try {
            employeeMapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw HrBusinessException.duplicateEmployeeNo(payload.getEmployeeNo());
        }
        if (adjustHeadcount) {
            organizationService.adjustHeadcountOnEmployeeChange(tenantId, entity.getDeptId(), entity.getPositionId(), 1);
        }
        guardService.invalidateHolidayAssignments();
        guardService.writeAuditLog("hr_employee", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEmployee(Long id, HrEmployeePayload payload) {
        HrEmployee existing = requireVisibleEmployee(id);
        HrEmployee before = objectMapper.convertValue(existing, HrEmployee.class);
        if (payload.getName() != null) {
            existing.setName(payload.getName());
        }
        if (payload.getGender() != null) {
            existing.setGender(payload.getGender());
        }
        if (payload.getBirthDate() != null) {
            existing.setBirthDate(payload.getBirthDate());
        }
        if (payload.getPhone() != null) {
            existing.setPhone(SensitiveUtils.preserveIfMasked(payload.getPhone(), existing.getPhone(), SensitiveType.PHONE));
        }
        if (payload.getEmail() != null) {
            existing.setEmail(SensitiveUtils.preserveIfMasked(payload.getEmail(), existing.getEmail(), SensitiveType.EMAIL));
        }
        if (payload.getDeptId() != null) {
            existing.setDeptId(payload.getDeptId());
        }
        if (payload.getPostId() != null) {
            existing.setPostId(payload.getPostId());
        }
        if (payload.getPositionId() != null) {
            existing.setPositionId(payload.getPositionId());
        }
        if (payload.getEmployeeType() != null) {
            existing.setEmployeeType(payload.getEmployeeType());
        }
        if (payload.getEmployeeStatus() != null) {
            existing.setEmployeeStatus(payload.getEmployeeStatus());
        }
        if (payload.getHireDate() != null) {
            existing.setHireDate(payload.getHireDate());
        }
        if (payload.getRegularDate() != null) {
            existing.setRegularDate(payload.getRegularDate());
        }
        if (payload.getResignDate() != null) {
            existing.setResignDate(payload.getResignDate());
        }
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        employeeMapper.updateById(existing);
        syncAuthProfileIfChanged(before, existing);
        guardService.invalidateHolidayAssignments();
        guardService.writeAuditLog("hr_employee", id, "UPDATE", before, existing);
    }

    private void syncAuthProfileIfChanged(HrEmployee before, HrEmployee after) {
        if (after == null || after.getUserId() == null) {
            return;
        }
        boolean profileChanged = !Objects.equals(before.getDeptId(), after.getDeptId())
                || !Objects.equals(before.getPostId(), after.getPostId())
                || !Objects.equals(before.getName(), after.getName())
                || !Objects.equals(before.getEmail(), after.getEmail())
                || !Objects.equals(before.getPhone(), after.getPhone());
        if (!profileChanged) {
            return;
        }
        UserUpdateDTO dto = new UserUpdateDTO();
        dto.setDeptId(after.getDeptId());
        dto.setForceDeptSync(Boolean.TRUE);
        dto.setNickName(after.getName());
        dto.setEmail(after.getEmail());
        dto.setPhonenumber(after.getPhone());
        if (after.getPostId() != null) {
            dto.setPostIds(List.of(after.getPostId()));
        }
        R<Void> syncResult = authServiceClient.syncUserProfile(after.getUserId(), dto);
        if (syncResult == null || !syncResult.isSuccess()) {
            throw new HrBusinessException("员工档案已校验但同步系统账号资料失败，请稍后重试");
        }
    }

    @Audit(name = "删除员工档案", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteEmployee(Long id) {
        HrEmployee existing = requireVisibleEmployee(id);
        employeeMapper.softDeleteById(guardService.currentTenantId(), id, guardService.currentUserName(), LocalDateTime.now());
        guardService.invalidateHolidayAssignments();
        guardService.writeAuditLog("hr_employee", id, "DELETE", existing, null);
    }

    // ==================== 合同 ====================

    public List<HrEmployeeContractVO> listContracts(Long employeeId) {
        requireVisibleEmployee(employeeId);
        List<HrEmployeeContract> rows = contractMapper.selectByEmployee(guardService.currentTenantId(), employeeId);
        List<HrEmployeeContractVO> result = new ArrayList<>(rows.size());
        for (HrEmployeeContract row : rows) {
            result.add(objectMapper.convertValue(row, HrEmployeeContractVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createContract(HrEmployeeContractPayload payload) {
        if (payload == null || payload.getEmployeeId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "employeeId 不能为空");
        }
        requireVisibleEmployee(payload.getEmployeeId());
        HrEmployeeContract entity = objectMapper.convertValue(payload, HrEmployeeContract.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        entity.setDeleted(0);
        entity.setVersion(0);
        String operator = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(operator);
        entity.setUpdateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        contractMapper.insert(entity);
        guardService.writeAuditLog("hr_employee_contract", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateContract(Long id, HrEmployeeContractPayload payload) {
        HrEmployeeContract existing = requireContract(id);
        HrEmployeeContract before = objectMapper.convertValue(existing, HrEmployeeContract.class);
        HrEmployeeContract updated = objectMapper.convertValue(payload, HrEmployeeContract.class);
        updated.setId(existing.getId());
        updated.setTenantId(existing.getTenantId());
        updated.setEmployeeId(existing.getEmployeeId());
        updated.setDeleted(existing.getDeleted());
        updated.setCreateTime(existing.getCreateTime());
        updated.setUpdateTime(LocalDateTime.now());
        if (contractMapper.updateById(updated) != 1) {
            throw new HrBusinessException("CONFLICT", "合同记录已被并发修改");
        }
        guardService.writeAuditLog("hr_employee_contract", id, "UPDATE", before, updated);
    }

    @Audit(name = "删除劳动合同", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteContract(Long id) {
        HrEmployeeContract existing = requireContract(id);
        existing.setDeleted(1);
        existing.setUpdateBy(guardService.currentUserName());
        existing.setUpdateTime(LocalDateTime.now());
        contractMapper.updateById(existing);
        guardService.writeAuditLog("hr_employee_contract", id, "DELETE", existing, null);
    }

    // ==================== 证件 ====================

    public List<HrEmployeeDocumentVO> listDocuments(Long employeeId) {
        requireVisibleEmployee(employeeId);
        List<HrEmployeeDocument> rows = documentMapper.selectByEmployee(guardService.currentTenantId(), employeeId);
        List<HrEmployeeDocumentVO> result = new ArrayList<>(rows.size());
        for (HrEmployeeDocument row : rows) {
            HrEmployeeDocumentVO vo = objectMapper.convertValue(row, HrEmployeeDocumentVO.class);
            result.add(guardService.maskIfNotPrivileged(vo, HrEmployeeDocumentVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createDocument(HrEmployeeDocumentPayload payload) {
        if (payload == null || payload.getEmployeeId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "employeeId 不能为空");
        }
        requireVisibleEmployee(payload.getEmployeeId());
        HrEmployeeDocument entity = objectMapper.convertValue(payload, HrEmployeeDocument.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        entity.setDeleted(0);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        documentMapper.insert(entity);
        guardService.writeAuditLog("hr_employee_document", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDocument(Long id, HrEmployeeDocumentPayload payload) {
        HrEmployeeDocument existing = requireDocument(id);
        HrEmployeeDocument before = objectMapper.convertValue(existing, HrEmployeeDocument.class);
        HrEmployeeDocument updated = objectMapper.convertValue(payload, HrEmployeeDocument.class);
        updated.setId(existing.getId());
        updated.setTenantId(existing.getTenantId());
        updated.setEmployeeId(existing.getEmployeeId());
        updated.setDocumentNo(SensitiveUtils.preserveIfMasked(updated.getDocumentNo(), existing.getDocumentNo(), SensitiveType.ID_CARD));
        updated.setDeleted(existing.getDeleted());
        updated.setCreateTime(existing.getCreateTime());
        updated.setUpdateTime(LocalDateTime.now());
        if (documentMapper.updateById(updated) != 1) {
            throw new HrBusinessException("CONFLICT", "证件记录已被并发修改");
        }
        guardService.writeAuditLog("hr_employee_document", id, "UPDATE", before, updated);
    }

    @Audit(name = "删除员工证件档案", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteDocument(Long id) {
        HrEmployeeDocument existing = requireDocument(id);
        existing.setDeleted(1);
        existing.setUpdateTime(LocalDateTime.now());
        documentMapper.updateById(existing);
        guardService.writeAuditLog("hr_employee_document", id, "DELETE", existing, null);
    }

    // ==================== 紧急联系人 ====================

    public List<HrEmergencyContactVO> listEmergencyContacts(Long employeeId) {
        requireVisibleEmployee(employeeId);
        List<HrEmergencyContact> rows = emergencyContactMapper.selectByEmployee(guardService.currentTenantId(), employeeId);
        List<HrEmergencyContactVO> result = new ArrayList<>(rows.size());
        for (HrEmergencyContact row : rows) {
            HrEmergencyContactVO vo = objectMapper.convertValue(row, HrEmergencyContactVO.class);
            result.add(guardService.maskIfNotPrivileged(vo, HrEmergencyContactVO.class));
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createEmergencyContact(HrEmergencyContactPayload payload) {
        if (payload == null || payload.getEmployeeId() == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "employeeId 不能为空");
        }
        requireVisibleEmployee(payload.getEmployeeId());
        HrEmergencyContact entity = objectMapper.convertValue(payload, HrEmergencyContact.class);
        entity.setId(null);
        entity.setTenantId(guardService.currentTenantId());
        entity.setDeleted(0);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        emergencyContactMapper.insert(entity);
        guardService.writeAuditLog("hr_emergency_contact", entity.getId(), "CREATE", null, entity);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateEmergencyContact(Long id, HrEmergencyContactPayload payload) {
        HrEmergencyContact existing = requireEmergencyContact(id);
        HrEmergencyContact before = objectMapper.convertValue(existing, HrEmergencyContact.class);
        HrEmergencyContact updated = objectMapper.convertValue(payload, HrEmergencyContact.class);
        updated.setId(existing.getId());
        updated.setTenantId(existing.getTenantId());
        updated.setEmployeeId(existing.getEmployeeId());
        updated.setPhone(SensitiveUtils.preserveIfMasked(updated.getPhone(), existing.getPhone(), SensitiveType.PHONE));
        updated.setAddress(SensitiveUtils.preserveIfMasked(updated.getAddress(), existing.getAddress(), SensitiveType.ADDRESS));
        updated.setDeleted(existing.getDeleted());
        updated.setCreateTime(existing.getCreateTime());
        updated.setUpdateTime(LocalDateTime.now());
        if (emergencyContactMapper.updateById(updated) != 1) {
            throw new HrBusinessException("CONFLICT", "紧急联系人记录已被并发修改");
        }
        guardService.writeAuditLog("hr_emergency_contact", id, "UPDATE", before, updated);
    }

    @Audit(name = "删除紧急联系人", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteEmergencyContact(Long id) {
        HrEmergencyContact existing = requireEmergencyContact(id);
        emergencyContactMapper.deleteById(id);
        guardService.writeAuditLog("hr_emergency_contact", id, "DELETE", existing, null);
    }

    public HrEmployee requireVisibleEmployee(Long id) {
        if (id == null) {
            throw new HrBusinessException("INVALID_PARAMETER", "员工 ID 不能为空");
        }
        HrEmployee entity = employeeMapper.selectScopedById(
                guardService.currentTenantId(), id, guardService.employeeReadScope());
        if (entity == null) {
            throw new HrBusinessException("FORBIDDEN_EMPLOYEE", "员工不存在或无权访问：" + id);
        }
        return entity;
    }

    private HrEmployeeContract requireContract(Long id) {
        HrEmployeeContract existing = contractMapper.selectScopedById(guardService.currentTenantId(), id);
        if (existing == null) {
            throw new HrBusinessException("CONTRACT_NOT_FOUND", "员工合同不存在：" + id);
        }
        requireVisibleEmployee(existing.getEmployeeId());
        return existing;
    }

    private HrEmployeeDocument requireDocument(Long id) {
        HrEmployeeDocument existing = documentMapper.selectScopedById(guardService.currentTenantId(), id);
        if (existing == null) {
            throw new HrBusinessException("DOCUMENT_NOT_FOUND", "员工证件不存在：" + id);
        }
        requireVisibleEmployee(existing.getEmployeeId());
        return existing;
    }

    private HrEmergencyContact requireEmergencyContact(Long id) {
        HrEmergencyContact existing = emergencyContactMapper.selectScopedById(guardService.currentTenantId(), id);
        if (existing == null) {
            throw new HrBusinessException("CONTACT_NOT_FOUND", "紧急联系人不存在：" + id);
        }
        requireVisibleEmployee(existing.getEmployeeId());
        return existing;
    }

    private HrEmployeeVO enrichSingle(HrEmployee employee) {
        List<HrEmployeeVO> list = enrichBatch(Collections.singletonList(employee));
        return list.isEmpty() ? null : list.get(0);
    }

    private List<HrEmployeeVO> enrichBatch(Collection<HrEmployee> rows) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        long tenantId = guardService.currentTenantId();
        Set<Long> deptIds = new LinkedHashSet<>();
        Set<Long> postIds = new LinkedHashSet<>();
        Set<Long> positionIds = new LinkedHashSet<>();
        for (HrEmployee row : rows) {
            if (row.getDeptId() != null) {
                deptIds.add(row.getDeptId());
            }
            if (row.getPostId() != null) {
                postIds.add(row.getPostId());
            }
            if (row.getPositionId() != null) {
                positionIds.add(row.getPositionId());
            }
        }
        Map<Long, String> deptNames = deptIds.isEmpty()
                ? Collections.emptyMap()
                : orgDirectoryService.findDeptNames(tenantId, deptIds);
        Map<Long, String> postNames = postIds.isEmpty()
                ? Collections.emptyMap()
                : orgDirectoryService.findPostNames(tenantId, postIds);
        Map<Long, String> positionNames = new LinkedHashMap<>();
        if (!positionIds.isEmpty()) {
            for (HrPosition pos : positionMapper.selectBatchIds(positionIds)) {
                if (pos != null && Objects.equals(pos.getTenantId(), tenantId)) {
                    positionNames.put(pos.getId(), pos.getPositionName());
                }
            }
        }
        List<HrEmployeeVO> result = new ArrayList<>(rows.size());
        for (HrEmployee row : rows) {
            HrEmployeeVO vo = objectMapper.convertValue(row, HrEmployeeVO.class);
            vo.setDeptName(deptNames.get(row.getDeptId()));
            vo.setPostName(postNames.get(row.getPostId()));
            vo.setPositionName(positionNames.get(row.getPositionId()));
            vo.setCanViewPlaintext(canRevealEmployeeSensitive(row));
            result.add(guardService.maskIfNotPrivileged(vo, HrEmployeeVO.class));
        }
        return result;
    }
}

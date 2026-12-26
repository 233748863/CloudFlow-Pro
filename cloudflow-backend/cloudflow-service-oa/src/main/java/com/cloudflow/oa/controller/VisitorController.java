package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.domain.SysAuditLogEntity;
import com.cloudflow.common.audit.mapper.SysAuditLogMapper;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.oa.domain.Visitor;
import com.cloudflow.oa.domain.dto.VisitorRequest;
import com.cloudflow.oa.domain.vo.VisitorSensitiveVO;
import com.cloudflow.oa.domain.vo.VisitorVO;
import com.cloudflow.oa.service.IVisitorService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 访客管理 Controller
 */
@Slf4j
@RestController
@RequestMapping("/visitor")
@RequiredArgsConstructor
public class VisitorController {

    private static final String PERM_VISITOR_UNMASK = "oa:visitor:sensitive";
    private static final Set<String> UNMASK_ROLES = Set.of("admin", "super_admin", "oa_admin", "hr_admin");

    private final IVisitorService visitorService;
    private final SysAuditLogMapper auditLogMapper;

    @GetMapping("/list")
    @SaCheckPermission("oa:visitor:list")
    public R<Page<VisitorVO>> list(VisitorRequest query,
                                   @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                   @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        Visitor entity = query == null ? new Visitor() : query.toEntity();
        IPage<Visitor> page = visitorService.queryPage(entity, pageNum, pageSize);
        Page<VisitorVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<VisitorVO> records = page.getRecords().stream().map(this::toVisitorVo).toList();
        target.setRecords(records);
        return R.ok(target);
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:visitor:list")
    public R<VisitorVO> getInfo(@PathVariable("id") Long id) {
        Visitor visitor = visitorService.getById(id);
        return visitor != null ? R.ok(toVisitorVo(visitor)) : R.fail("访客记录不存在");
    }

    @GetMapping("/{id}/sensitive")
    @SaCheckPermission("oa:visitor:list")
    public R<VisitorSensitiveVO> getSensitive(@PathVariable("id") Long id) {
        Visitor visitor = visitorService.getById(id);
        Long tenantId = UserContext.getTenantId();
        if (visitor == null || (tenantId != null && visitor.getTenantId() != null && !Objects.equals(tenantId, visitor.getTenantId()))) {
            throw new ServiceException("访客记录不存在", ErrorCodeConstants.NOT_FOUND);
        }
        if (!canRevealVisitor(visitor)) {
            writeAudit("查看访客联系方式明文(拒绝)", "OA_VISITOR:" + id, "原因=角色或权限不足");
            throw new ServiceException("无权查看访客敏感联系方式明文", ErrorCodeConstants.FORBIDDEN);
        }
        writeAudit("查看访客联系方式明文", "OA_VISITOR:" + id, "字段=visitorPhone,idCard");
        SensitiveContext.allowPlaintextForCurrentRequest();
        VisitorSensitiveVO vo = new VisitorSensitiveVO();
        vo.setVisitorId(visitor.getVisitorId());
        vo.setVisitorPhone(visitor.getVisitorPhone());
        vo.setIdCard(visitor.getIdCard());
        return R.ok(vo);
    }

    private VisitorVO toVisitorVo(Visitor visitor) {
        VisitorVO vo = VisitorVO.from(visitor);
        if (vo != null) {
            vo.setCanViewPlaintext(canRevealVisitor(visitor));
        }
        return vo;
    }

    private boolean canRevealVisitor(Visitor visitor) {
        Long currentUserId = UserContext.getUserId();
        if (visitor != null && currentUserId != null && Objects.equals(currentUserId, visitor.getHostId())) {
            return true;
        }
        Set<String> permissions = UserContext.getPermissions();
        if (permissions != null
                && (permissions.contains("*:*:*")
                    || permissions.contains("*:*")
                    || permissions.contains("*")
                    || permissions.contains(PERM_VISITOR_UNMASK)
                    || permissions.contains("oa:visitor:edit"))) {
            return true;
        }
        Set<String> roles = UserContext.getRoles();
        if (roles != null) {
            for (String role : roles) {
                if (StringUtils.hasText(role) && UNMASK_ROLES.contains(role.trim().toLowerCase(Locale.ROOT))) {
                    return true;
                }
            }
        }
        return false;
    }

    private void writeAudit(String action, String businessId, String detail) {
        try {
            SysAuditLogEntity entry = new SysAuditLogEntity();
            entry.setTenantId(UserContext.getTenantId());
            entry.setBizModule("oa");
            entry.setAuditName(action);
            entry.setAuditField(businessId);
            entry.setAfterVal(detail);
            entry.setHighRisk(1);
            entry.setRiskLevel("HIGH");
            entry.setCreateBy(StringUtils.hasText(UserContext.getUserName()) ? UserContext.getUserName() : "system");
            entry.setCreateTime(LocalDateTime.now());
            auditLogMapper.insert(entry);
        } catch (Exception ex) {
            log.warn("写入访客明文查看审计日志失败: target={}, error={}", businessId, ex.getMessage());
        }
    }

    @SysLog("新增访客预约")
    @RepeatSubmit
    @PostMapping
    @SaCheckPermission("oa:visitor:add")
    public R<Void> add(@RequestBody VisitorRequest request) {
        try {
            Visitor visitor = request.toEntity();
            visitor.setCreateBy(UserContext.getUserName());
            return R.result(visitorService.createVisitor(visitor));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改访客信息")
    @PutMapping
    @SaCheckPermission("oa:visitor:edit")
    public R<Void> edit(@RequestBody VisitorRequest request) {
        if (request == null || request.getVisitorId() == null) {
            return R.fail("访客ID不能为空");
        }
        try {
            return R.result(visitorService.updateVisitor(request.toEntity()));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除访客记录")
    @DeleteMapping("/{ids}")
    @SaCheckPermission("oa:visitor:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        return R.result(visitorService.removeBatchByIds(ids));
    }

    @SysLog("确认访客预约")
    @PutMapping("/confirm/{id}")
    @SaCheckPermission("oa:visitor:confirm")
    public R<Void> confirm(@PathVariable("id") Long id) {
        return R.result(visitorService.confirmVisitor(id));
    }

    @SysLog("访客签到")
    @PutMapping("/checkin/{id}")
    @SaCheckPermission("oa:visitor:checkin")
    public R<Void> checkIn(@PathVariable("id") Long id) {
        return R.result(visitorService.checkInVisitor(id));
    }

    @SysLog("访客签退")
    @PutMapping("/checkout/{id}")
    @SaCheckPermission("oa:visitor:checkout")
    public R<Void> checkOut(@PathVariable("id") Long id) {
        return R.result(visitorService.checkOutVisitor(id));
    }

    @SysLog("取消访客预约")
    @PutMapping("/cancel/{id}")
    @SaCheckPermission("oa:visitor:cancel")
    public R<Void> cancel(@PathVariable("id") Long id) {
        return R.result(visitorService.cancelVisitor(id));
    }

    @GetMapping("/{id}/qrcode")
    @SaCheckPermission("oa:visitor:list")
    public void getQrCode(@PathVariable("id") Long id, HttpServletResponse response) throws IOException {
        response.setContentType("image/png");
        visitorService.generateQrCode(id, response.getOutputStream());
    }
}

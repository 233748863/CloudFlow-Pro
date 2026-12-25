package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.Visitor;
import com.cloudflow.oa.domain.dto.VisitorRequest;
import com.cloudflow.oa.domain.vo.VisitorVO;
import com.cloudflow.oa.service.IVisitorService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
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
import java.util.List;

/**
 * 访客管理 Controller
 */
@RestController
@RequestMapping("/visitor")
@RequiredArgsConstructor
public class VisitorController {

    private final IVisitorService visitorService;

    @GetMapping("/list")
    @SaCheckPermission("oa:visitor:list")
    public R<Page<VisitorVO>> list(VisitorRequest query,
                                   @RequestParam(value = "pageNum", defaultValue = "1") Integer pageNum,
                                   @RequestParam(value = "pageSize", defaultValue = "10") Integer pageSize) {
        Visitor entity = query == null ? new Visitor() : query.toEntity();
        IPage<Visitor> page = visitorService.queryPage(entity, pageNum, pageSize);
        Page<VisitorVO> target = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        target.setRecords(page.getRecords().stream().map(VisitorVO::from).toList());
        return R.ok(target);
    }

    @GetMapping("/{id}")
    @SaCheckPermission("oa:visitor:list")
    public R<VisitorVO> getInfo(@PathVariable("id") Long id) {
        Visitor visitor = visitorService.getById(id);
        return visitor != null ? R.ok(VisitorVO.from(visitor)) : R.fail("访客记录不存在");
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

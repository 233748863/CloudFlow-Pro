package com.cloudflow.hr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.common.event.outbox.OutboxPublisher;
import com.cloudflow.common.redis.config.RuntimeSysConfigService;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.hr.client.WorkflowServiceClient;
import com.cloudflow.hr.client.dto.ProcessStartDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallOrderPlaceDTO;
import com.cloudflow.hr.domain.dto.benefit.HrMallOrderQueryDTO;
import com.cloudflow.hr.domain.entity.HrEmployee;
import com.cloudflow.hr.domain.entity.HrMallItem;
import com.cloudflow.hr.domain.entity.HrMallOrder;
import com.cloudflow.hr.domain.entity.HrMallOrderItem;
import com.cloudflow.hr.domain.entity.HrPointAccount;
import com.cloudflow.hr.domain.vo.benefit.HrMallOrderItemVO;
import com.cloudflow.hr.domain.vo.benefit.HrMallOrderVO;
import com.cloudflow.hr.event.HrMallOrderSubmittedEvent;
import com.cloudflow.hr.exception.HrBusinessException;
import com.cloudflow.hr.mapper.HrEmployeeMapper;
import com.cloudflow.hr.mapper.HrMallItemMapper;
import com.cloudflow.hr.mapper.HrMallOrderItemMapper;
import com.cloudflow.hr.mapper.HrMallOrderMapper;
import com.cloudflow.hr.service.HrDomainGuardService;
import com.cloudflow.hr.service.HrEssSupport;
import com.cloudflow.hr.service.HrWorkflowBridgeService;
import com.cloudflow.hr.service.IHrMallItemService;
import com.cloudflow.hr.service.IHrMallOrderService;
import com.cloudflow.hr.service.IHrPointAccountService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class HrMallOrderServiceImpl implements IHrMallOrderService {

    private final HrMallOrderMapper orderMapper;
    private final HrMallOrderItemMapper orderItemMapper;
    private final HrMallItemMapper itemMapper;
    private final HrEmployeeMapper employeeMapper;
    private final IHrPointAccountService pointAccountService;
    private final IHrMallItemService mallItemService;
    private final HrDomainGuardService guardService;
    private final HrEssSupport essSupport;
    private final HrWorkflowBridgeService workflowBridgeService;
    private final WorkflowServiceClient workflowServiceClient;
    private final ObjectMapper objectMapper;
    private final OutboxPublisher outboxPublisher;
    private final RuntimeSysConfigService runtimeSysConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long placeOrder(HrMallOrderPlaceDTO dto) {
        if (dto == null) {
            throw new HrBusinessException("INVALID_PAYLOAD", "下单参数不能为空");
        }
        Long employeeId = essSupport.currentEmployeeId();
        Integer quantity = dto.getQuantity();
        if (quantity == null || quantity <= 0) {
            throw new HrBusinessException("INVALID_QUANTITY", "商品数量必须为正数");
        }

        HrMallItem item = itemMapper.selectById(dto.getItemId());
        if (item == null || Integer.valueOf(1).equals(item.getDeleted())
                || !Objects.equals(item.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("MALL_ITEM_NOT_FOUND", "商品不存在：" + dto.getItemId());
        }
        if (!"ON_SHELF".equals(item.getStatus())) {
            throw new HrBusinessException("MALL_ITEM_OFF_SHELF", "商品已下架：" + item.getItemName());
        }
        int totalPoints = item.getPointPrice() * quantity;

        HrPointAccount account = pointAccountService.findOrCreateAccount(employeeId);
        Long tenantId = guardService.currentTenantId();
        String userName = guardService.currentUserName();
        LocalDateTime now = LocalDateTime.now();

        HrMallOrder order = new HrMallOrder();
        order.setTenantId(tenantId);
        order.setOrderNo("MO-" + System.currentTimeMillis() + "-" + employeeId);
        order.setEmployeeId(employeeId);
        order.setTotalPoints(totalPoints);
        order.setReceiverName(dto.getReceiverName());
        order.setReceiverPhone(dto.getReceiverPhone());
        order.setReceiverAddress(dto.getReceiverAddress());
        order.setStatus("PENDING");
        order.setRemark(dto.getRemark());
        order.setDeleted(0);
        order.setVersion(0);
        order.setCreateBy(userName);
        order.setUpdateBy(userName);
        order.setCreateTime(now);
        order.setUpdateTime(now);
        orderMapper.insert(order);

        HrMallOrderItem oi = new HrMallOrderItem();
        oi.setTenantId(tenantId);
        oi.setOrderId(order.getId());
        oi.setItemId(item.getId());
        oi.setItemNo(item.getItemNo());
        oi.setCoverImage(item.getCoverImage());
        oi.setItemName(item.getItemName());
        oi.setPointPrice(item.getPointPrice());
        oi.setQuantity(quantity);
        oi.setSubtotal(totalPoints);
        oi.setDeleted(0);
        oi.setCreateBy(userName);
        oi.setUpdateBy(userName);
        oi.setCreateTime(now);
        oi.setUpdateTime(now);
        orderItemMapper.insert(oi);
        mallItemService.deductStock(item.getId(), quantity);

        pointAccountService.debit(account.getId(), totalPoints, "MALL_ORDER", order.getId(),
                "积分商城兑换-" + order.getOrderNo());

        int threshold = item.getApprovalThreshold() != null
                ? item.getApprovalThreshold()
                : runtimeSysConfigService.getInt(SysConfigKeys.HR_MALL_APPROVAL_THRESHOLD, 5000);
        if (totalPoints >= threshold) {
            UpdateWrapper<HrMallOrder> uw = new UpdateWrapper<>();
            uw.eq("id", order.getId()).eq("tenant_id", tenantId)
                    .set("status", "APPROVING")
                    .set("update_time", LocalDateTime.now());
            orderMapper.update(null, uw);
            HrMallOrderSubmittedEvent event = new HrMallOrderSubmittedEvent();
            event.setOrderId(order.getId());
            event.setOrderNo(order.getOrderNo());
            event.setSubmittedAt(LocalDateTime.now());
            publishMallOrderSubmittedEvent(order, event);
        } else {
            UpdateWrapper<HrMallOrder> uw = new UpdateWrapper<>();
            uw.eq("id", order.getId()).eq("tenant_id", tenantId)
                    .set("status", "APPROVED")
                    .set("update_time", LocalDateTime.now());
            orderMapper.update(null, uw);
        }

        return order.getId();
    }

    @Override
    public PageResult<HrMallOrderVO> page(HrMallOrderQueryDTO query) {
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;
        IPage<HrMallOrder> page = orderMapper.selectOrderPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getOrderNo(),
                query == null ? null : query.getEmployeeId(),
                query == null ? null : query.getStatus());
        List<HrMallOrderVO> items = page.getRecords().stream()
                .map(row -> objectMapper.convertValue(row, HrMallOrderVO.class))
                .map(vo -> guardService.maskIfNotPrivileged(vo, HrMallOrderVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public PageResult<HrMallOrderVO> listMine(HrMallOrderQueryDTO query) {
        Long mineEmployeeId = essSupport.currentEmployeeId();
        int pageNum = query != null && query.getPageNum() != null && query.getPageNum() > 0 ? query.getPageNum() : 1;
        int pageSize = query != null && query.getPageSize() != null && query.getPageSize() > 0 ? Math.min(query.getPageSize(), 200) : 20;
        IPage<HrMallOrder> page = orderMapper.selectOrderPage(
                new Page<>(pageNum, pageSize),
                guardService.currentTenantId(),
                query == null ? null : query.getOrderNo(),
                mineEmployeeId,
                query == null ? null : query.getStatus());
        List<HrMallOrderVO> items = page.getRecords().stream()
                .map(row -> objectMapper.convertValue(row, HrMallOrderVO.class))
                .toList();
        return PageResult.of(items, page.getTotal(), pageNum, pageSize);
    }

    @Override
    public HrMallOrderVO get(Long orderId) {
        HrMallOrder order = requireOrder(orderId);
        HrMallOrderVO vo = objectMapper.convertValue(order, HrMallOrderVO.class);
        vo = guardService.maskIfNotPrivileged(vo, HrMallOrderVO.class);
        QueryWrapper<HrMallOrderItem> qw = new QueryWrapper<>();
        qw.eq("order_id", orderId).eq("tenant_id", guardService.currentTenantId()).eq("deleted", 0);
        List<HrMallOrderItem> items = orderItemMapper.selectList(qw);
        List<HrMallOrderItemVO> itemVOs = new ArrayList<>(items == null ? 0 : items.size());
        if (items != null) {
            for (HrMallOrderItem oi : items) {
                itemVOs.add(objectMapper.convertValue(oi, HrMallOrderItemVO.class));
            }
        }
        vo.setItems(itemVOs);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ship(Long orderId, String expressCompany, String expressNo) {
        if (!StringUtils.hasText(expressCompany) || expressCompany.length() > 80
                || !StringUtils.hasText(expressNo) || expressNo.length() > 120) {
            throw new HrBusinessException("INVALID_DELIVERY", "请填写快递公司（最多80字）和物流单号（最多120字）");
        }
        HrMallOrder order = requireOrder(orderId);
        if (!"APPROVED".equals(order.getStatus())) {
            throw new HrBusinessException("MALL_ORDER_STATUS_INVALID",
                    "订单状态 " + order.getStatus() + " 不允许发货");
        }
        UpdateWrapper<HrMallOrder> uw = new UpdateWrapper<>();
        uw.eq("id", orderId).eq("tenant_id", guardService.currentTenantId()).eq("status", "APPROVED")
                .set("status", "SHIPPED")
                .set("express_company", expressCompany.trim())
                .set("express_no", expressNo.trim())
                .set("shipped_at", LocalDateTime.now())
                .set("update_time", LocalDateTime.now())
                .set("update_by", guardService.currentUserName());
        if (orderMapper.update(null, uw) != 1) {
            throw new HrBusinessException("MALL_ORDER_STATUS_INVALID", "订单状态已变更，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @Audit(name = "取消商城订单", highRisk = true)
    public void cancel(Long orderId, String reason) {
        if (reason != null && reason.length() > 500) {
            throw new HrBusinessException("INVALID_CANCEL_REASON", "取消原因最多500字");
        }
        HrMallOrder existing = requireOrder(orderId);
        if ("CANCELLED".equals(existing.getStatus())) {
            return;
        }
        if ("SHIPPED".equals(existing.getStatus()) || "COMPLETED".equals(existing.getStatus())) {
            throw new HrBusinessException("MALL_ORDER_STATUS_INVALID",
                    "订单状态 " + existing.getStatus() + " 不允许取消");
        }
        UpdateWrapper<HrMallOrder> uw = new UpdateWrapper<>();
        uw.eq("id", orderId).eq("tenant_id", guardService.currentTenantId())
                .notIn("status", List.of("SHIPPED", "COMPLETED", "CANCELLED"))
                .set("status", "CANCELLED")
                .set("cancel_reason", reason)
                .set("update_time", LocalDateTime.now())
                .set("update_by", guardService.currentUserName());
        int updated = orderMapper.update(null, uw);
        if (updated <= 0) {
            throw new HrBusinessException("MALL_ORDER_STATUS_INVALID", "订单状态已变更，请刷新后重试");
        }
        if ("APPROVING".equals(existing.getStatus())) {
            workflowBridgeService.cancelApproval("HR_MALL_ORDER", existing.getId(),
                    existing.getProcessInstanceId(), reason);
        }
        refundAndRestore(existing, reason);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(Long orderId) {
        HrMallOrder order = requireOrder(orderId);
        if (!"SHIPPED".equals(order.getStatus())) {
            throw new HrBusinessException("MALL_ORDER_STATUS_INVALID",
                    "订单状态 " + order.getStatus() + " 不允许确认收货");
        }
        UpdateWrapper<HrMallOrder> uw = new UpdateWrapper<>();
        uw.eq("id", orderId).eq("tenant_id", guardService.currentTenantId())
                .set("status", "COMPLETED")
                .set("completed_at", LocalDateTime.now())
                .set("update_time", LocalDateTime.now())
                .set("update_by", guardService.currentUserName());
        orderMapper.update(null, uw);
    }

    public void startMallOrderWorkflow(HrMallOrder order) {
        ProcessStartDTO processStartDTO = new ProcessStartDTO();
        processStartDTO.setTenantId(order.getTenantId());
        processStartDTO.setProcessDefinitionKey(runtimeSysConfigService.getString(
                SysConfigKeys.HR_MALL_ORDER_PROCESS_KEY,
                "wf_hr_mall_order"));
        processStartDTO.setBusinessType("HR_MALL_ORDER");
        processStartDTO.setBusinessId(order.getId());
        processStartDTO.setBusinessNo(order.getOrderNo());
        processStartDTO.setProcessTitle("积分商城兑换-" + order.getOrderNo());
        processStartDTO.setStartUserId(resolveStartUserId(order.getEmployeeId()));
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("orderId", order.getId());
        vars.put("totalPoints", order.getTotalPoints());
        vars.put("employeeId", order.getEmployeeId());
        processStartDTO.setVariables(vars);
        R<String> response = workflowServiceClient.startProcess(processStartDTO);
        if (response == null || !response.isSuccess() || !StringUtils.hasText(response.getData())) {
            String msg = response == null ? "Workflow 服务无响应" : response.getMsg();
            throw new HrBusinessException("WORKFLOW_START_FAILED", "积分商城订单审批启动失败：" + msg);
        }
        UpdateWrapper<HrMallOrder> uw = new UpdateWrapper<>();
        uw.eq("id", order.getId()).eq("tenant_id", order.getTenantId())
                .and(wrapper -> wrapper.isNull("process_instance_id").or().eq("process_instance_id", ""))
                .set("process_instance_id", response.getData())
                .set("update_time", LocalDateTime.now());
        orderMapper.update(null, uw);
    }

    private HrMallOrder requireOrder(Long orderId) {
        HrMallOrder order = orderId == null ? null : orderMapper.selectById(orderId);
        if (order == null || Objects.equals(order.getDeleted(), 1)
                || !Objects.equals(order.getTenantId(), guardService.currentTenantId())) {
            throw new HrBusinessException("MALL_ORDER_NOT_FOUND", "订单不存在：" + orderId);
        }
        return order;
    }

    private Long resolveStartUserId(Long employeeId) {
        if (employeeId != null) {
            HrEmployee employee = employeeMapper.selectById(employeeId);
            if (employee != null && employee.getUserId() != null) {
                return employee.getUserId();
            }
        }
        return UserContext.getUserId();
    }

    private void refundAndRestore(HrMallOrder order, String reason) {
        HrPointAccount account = pointAccountService.findOrCreateAccount(order.getEmployeeId());
        pointAccountService.credit(account.getId(), order.getTotalPoints(),
                "MALL_ORDER", order.getId(), "订单退回-" + order.getOrderNo()
                        + (StringUtils.hasText(reason) ? "-" + reason : ""));
        QueryWrapper<HrMallOrderItem> qw = new QueryWrapper<>();
        qw.eq("order_id", order.getId()).eq("deleted", 0);
        List<HrMallOrderItem> items = orderItemMapper.selectList(qw);
        for (HrMallOrderItem oi : items) {
            mallItemService.restoreStock(oi.getItemId(), oi.getQuantity());
        }
    }

    private void publishMallOrderSubmittedEvent(HrMallOrder order, HrMallOrderSubmittedEvent event) {
        try {
            BusinessEventEnvelope envelope = BusinessEventEnvelope.builder()
                    .eventType("HR_MALL_ORDER_SUBMITTED")
                    .sourceModule("cloudflow-hr")
                    .sourceId(order.getId())
                    .tenantId(order.getTenantId())
                    .payload(objectMapper.writeValueAsString(event))
                    .build();
            outboxPublisher.publish(envelope);
        } catch (Exception e) {
            throw new HrBusinessException("WORKFLOW_EVENT_PUBLISH_FAILED", "积分商城订单流程事件发布失败");
        }
    }
}

package com.cloudflow.hr.controller;

import com.cloudflow.hr.domain.vo.HrHealthVO;
import com.cloudflow.hr.domain.vo.HrServiceInfoVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 健康检查控制器
 * 用于验证服务是否正常运行
 */
@RestController
@RequestMapping
public class HealthController {

    @GetMapping("/health")
    public HrHealthVO health() {
        HrHealthVO result = new HrHealthVO();
        result.setStatus("UP");
        result.setService("cloudflow-service-hr");
        result.setTimestamp(LocalDateTime.now());
        result.setMessage("HR人力资源管理微服务运行正常");
        return result;
    }

    @GetMapping("/info")
    public HrServiceInfoVO info() {
        HrServiceInfoVO result = new HrServiceInfoVO();
        result.setName("CloudFlow HR Service");
        result.setDescription("CloudFlow Pro HR人力资源管理微服务");
        result.setVersion("1.0.0");
        result.setModules(List.of(
                "组织架构管理",
                "员工档案管理",
                "员工生命周期管理",
                "考勤管理",
                "薪酬管理",
                "招聘管理"
        ));
        return result;
    }
}

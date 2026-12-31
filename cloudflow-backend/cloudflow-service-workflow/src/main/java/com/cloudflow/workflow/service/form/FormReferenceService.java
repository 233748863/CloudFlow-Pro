package com.cloudflow.workflow.service.form;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.client.RemoteAuthReferenceClient;
import com.cloudflow.workflow.client.RemoteHrReferenceClient;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.vo.common.RemoteReferenceModels;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.domain.vo.form.FormVos.ReferenceOptionVO;
import com.cloudflow.workflow.mapper.WfInstanceLinkMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 低代码表单动态引用数据源解析器（字典、行政区划级联、组织成员/部门/岗位、HR 员工与关联审批单防重状态）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormReferenceService {

    private final RemoteAuthReferenceClient authReferenceClient;
    private final RemoteHrReferenceClient hrReferenceClient;
    private final WorkflowDirectoryService directoryService;
    private final WfInstanceMapper instanceMapper;
    private final WfInstanceLinkMapper instanceLinkMapper;

    public List<ReferenceOptionVO> resolve(Long tenantId, String type, String dictType,
                                           String processKeysCsv, String sourceProcessKey, String keyword) {
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "dict", "sys_dict" -> resolveDict(tenantId, dictType);
            case "post", "posts" -> resolvePosts(tenantId);
            case "user", "users" -> resolveUsers(tenantId, keyword);
            case "dept", "depts" -> resolveDeptTree(tenantId);
            case "hr-employee", "hr_employee" -> resolveHrEmployees(tenantId);
            case "hr-position", "hr_position" -> resolveHrPositions(tenantId);
            case "region", "regions" -> buildChinaRegionSampleTree();
            case "linked-process", "linked_process" -> resolveLinkedProcesses(
                    tenantId, processKeysCsv, sourceProcessKey, keyword);
            default -> List.of();
        };
    }

    private List<ReferenceOptionVO> resolveDict(Long tenantId, String dictType) {
        if (dictType == null || dictType.isBlank()) {
            return List.of();
        }
        try {
            R<List<RemoteReferenceModels.DictDataVO>> res = authReferenceClient.listDictData(tenantId, dictType);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                return List.of();
            }
            List<ReferenceOptionVO> list = new ArrayList<>();
            for (RemoteReferenceModels.DictDataVO d : res.getData()) {
                ReferenceOptionVO opt = new ReferenceOptionVO();
                opt.setValue(d.getDictValue());
                opt.setLabel(d.getDictLabel());
                list.add(opt);
            }
            return list;
        } catch (Exception ex) {
            log.warn("[FormRef] 读取字典 {} 失败: {}", dictType, ex.getMessage());
            return List.of();
        }
    }

    private List<ReferenceOptionVO> resolvePosts(Long tenantId) {
        try {
            R<List<RemoteReferenceModels.PostVO>> res = authReferenceClient.listPosts(tenantId, true, null, null);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                return List.of();
            }
            List<ReferenceOptionVO> list = new ArrayList<>();
            for (RemoteReferenceModels.PostVO p : res.getData()) {
                ReferenceOptionVO opt = new ReferenceOptionVO();
                opt.setValue(String.valueOf(p.getPostId()));
                opt.setLabel(p.getPostName());
                opt.setSubLabel(p.getPostCode());
                list.add(opt);
            }
            return list;
        } catch (Exception ex) {
            log.warn("[FormRef] 读取岗位失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<ReferenceOptionVO> resolveUsers(Long tenantId, String keyword) {
        List<DirectoryUserVO> users = directoryService.listAllTenantActiveUsers(tenantId);
        List<ReferenceOptionVO> list = new ArrayList<>();
        String kw = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";
        for (DirectoryUserVO u : users) {
            String name = u.displayName();
            if (!kw.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(kw)
                    && (u.getUserName() == null || !u.getUserName().toLowerCase(Locale.ROOT).contains(kw))) {
                continue;
            }
            ReferenceOptionVO opt = new ReferenceOptionVO();
            opt.setValue(String.valueOf(u.getUserId()));
            opt.setLabel(name);
            opt.setSubLabel(u.getDeptName());
            list.add(opt);
        }
        return list;
    }

    private List<ReferenceOptionVO> resolveDeptTree(Long tenantId) {
        List<DirectoryDeptVO> depts = directoryService.listAllTenantDepts(tenantId);
        Map<Long, ReferenceOptionVO> map = new HashMap<>();
        for (DirectoryDeptVO d : depts) {
            ReferenceOptionVO opt = new ReferenceOptionVO();
            opt.setValue(String.valueOf(d.getDeptId()));
            opt.setLabel(d.getDeptName());
            map.put(d.getDeptId(), opt);
        }
        List<ReferenceOptionVO> roots = new ArrayList<>();
        for (DirectoryDeptVO d : depts) {
            ReferenceOptionVO node = map.get(d.getDeptId());
            ReferenceOptionVO parent = d.getParentId() != null ? map.get(d.getParentId()) : null;
            if (parent != null) {
                parent.getChildren().add(node);
            } else {
                roots.add(node);
            }
        }
        return roots;
    }

    private List<ReferenceOptionVO> resolveHrEmployees(Long tenantId) {
        try {
            R<List<RemoteReferenceModels.HrEmployeeRefVO>> res = hrReferenceClient.listEmployees(tenantId, tenantId, true, null);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                return List.of();
            }
            List<ReferenceOptionVO> list = new ArrayList<>();
            for (RemoteReferenceModels.HrEmployeeRefVO e : res.getData()) {
                ReferenceOptionVO opt = new ReferenceOptionVO();
                opt.setValue(String.valueOf(e.getId()));
                opt.setLabel(e.getName());
                opt.setSubLabel(e.getEmployeeNo());
                list.add(opt);
            }
            return list;
        } catch (Exception ex) {
            log.warn("[FormRef] 读取 HR 员工失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<ReferenceOptionVO> resolveHrPositions(Long tenantId) {
        try {
            R<List<RemoteReferenceModels.HrPositionRefVO>> res = hrReferenceClient.listPositions(tenantId, tenantId, true, null);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                return List.of();
            }
            List<ReferenceOptionVO> list = new ArrayList<>();
            for (RemoteReferenceModels.HrPositionRefVO p : res.getData()) {
                ReferenceOptionVO opt = new ReferenceOptionVO();
                opt.setValue(String.valueOf(p.getId()));
                opt.setLabel(p.getPositionName());
                list.add(opt);
            }
            return list;
        } catch (Exception ex) {
            log.warn("[FormRef] 读取 HR 职位失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private List<ReferenceOptionVO> resolveLinkedProcesses(Long tenantId, String processKeysCsv,
                                                           String sourceProcessKey, String keyword) {
        List<String> targetKeys = (processKeysCsv == null || processKeysCsv.isBlank())
                ? List.of()
                : Arrays.stream(processKeysCsv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        Long currentUserId = UserContext.getUserId();
        List<WfInstance> instances = instanceMapper.selectLinkableInstances(
                tenantId, currentUserId, targetKeys, List.of("PASSED", "AUTO_PASSED"), keyword);
        Set<String> lockedIds = (sourceProcessKey != null && !sourceProcessKey.isBlank())
                ? new HashSet<>(instanceLinkMapper.selectLockedTargetIds(tenantId, sourceProcessKey))
                : Set.of();

        List<ReferenceOptionVO> options = new ArrayList<>();
        for (WfInstance inst : instances) {
            ReferenceOptionVO opt = new ReferenceOptionVO();
            opt.setValue(inst.getInstanceId());
            opt.setLabel(inst.getTitle());
            opt.setSubLabel(inst.getProcessNo() + " · " + inst.getProcessName());
            opt.setStatus(inst.getStatus());
            opt.setExclusiveLocked(lockedIds.contains(inst.getInstanceId()));
            options.add(opt);
        }
        return options;
    }

    private List<ReferenceOptionVO> buildChinaRegionSampleTree() {
        return List.of(
                region("110000", "北京市", List.of(
                        region("110100", "市辖区", List.of(
                                leaf("110101", "东城区"), leaf("110105", "朝阳区"), leaf("110108", "海淀区"))))),
                region("310000", "上海市", List.of(
                        region("310100", "市辖区", List.of(
                                leaf("310101", "黄浦区"), leaf("310104", "徐汇区"), leaf("310115", "浦东新区"))))),
                region("440000", "广东省", List.of(
                        region("440100", "广州市", List.of(leaf("440106", "天河区"), leaf("440104", "越秀区"))),
                        region("440300", "深圳市", List.of(leaf("440304", "福田区"), leaf("440305", "南山区"), leaf("440306", "宝安区"))))),
                region("330000", "浙江省", List.of(
                        region("330100", "杭州市", List.of(leaf("330106", "西湖区"), leaf("330108", "滨江区"), leaf("330110", "余杭区"))))),
                region("320000", "江苏省", List.of(
                        region("320100", "南京市", List.of(leaf("320102", "玄武区"), leaf("320105", "建邺区"))),
                        region("320500", "苏州市", List.of(leaf("320506", "吴中区"), leaf("320508", "姑苏区"))))),
                region("510000", "四川省", List.of(
                        region("510100", "成都市", List.of(leaf("510104", "锦江区"), leaf("510107", "武侯区"), leaf("510109", "高新区")))))
        );
    }

    private ReferenceOptionVO region(String code, String name, List<ReferenceOptionVO> children) {
        ReferenceOptionVO opt = new ReferenceOptionVO();
        opt.setValue(code);
        opt.setLabel(name);
        opt.setChildren(children);
        return opt;
    }

    private ReferenceOptionVO leaf(String code, String name) {
        ReferenceOptionVO opt = new ReferenceOptionVO();
        opt.setValue(code);
        opt.setLabel(name);
        return opt;
    }
}

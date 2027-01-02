package com.cloudflow.oa.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.oa.domain.OaProject;
import com.cloudflow.oa.domain.WorkTask;
import com.cloudflow.oa.domain.dto.ProjectDependencyRequest;
import com.cloudflow.oa.domain.dto.ProjectMemberRequest;
import com.cloudflow.oa.domain.dto.ProjectRequest;
import com.cloudflow.oa.domain.dto.ProjectRiskRequest;
import com.cloudflow.oa.domain.dto.ProjectTaskRequest;
import com.cloudflow.oa.domain.dto.ProjectTemplateRequest;
import com.cloudflow.oa.domain.dto.ProjectTemplateSaveRequest;
import com.cloudflow.oa.domain.dto.ProjectWbsTreeNodeDTO;
import com.cloudflow.oa.domain.dto.WorkTaskRequest;
import com.cloudflow.oa.domain.dto.WorkTaskStatusDTO;
import com.cloudflow.oa.domain.vo.ProjectCostSummaryVO;
import com.cloudflow.oa.domain.vo.ProjectDependencyVO;
import com.cloudflow.oa.domain.vo.ProjectMemberVO;
import com.cloudflow.oa.domain.vo.ProjectRiskVO;
import com.cloudflow.oa.domain.vo.ProjectTaskVO;
import com.cloudflow.oa.domain.vo.ProjectTemplateDetailVO;
import com.cloudflow.oa.domain.vo.ProjectTemplateVO;
import com.cloudflow.oa.domain.vo.ProjectVO;
import com.cloudflow.oa.domain.vo.ProjectWorkspaceVO;
import com.cloudflow.oa.domain.vo.WorkTaskVO;
import com.cloudflow.oa.service.IOaProjectService;
import com.cloudflow.oa.service.IWorkTaskService;
import com.cloudflow.oa.service.impl.OaProjectTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目管理、项目模板与协作任务统一控制器。
 */
@RestController
@RequiredArgsConstructor
public class ProjectController {

    private final IOaProjectService oaProjectService;
    private final OaProjectTemplateService projectTemplateService;
    private final IWorkTaskService workTaskService;
    private final com.cloudflow.oa.service.impl.OaProjectGanttService projectGanttService;

    @GetMapping("/project/list")
    @SaCheckPermission("oa:project:list")
    public R<PageResult<ProjectVO>> list(ProjectRequest query, PageQuery pageQuery) {
        boolean canViewCost = canViewCost();
        PageResult<OaProject> page = oaProjectService.queryPage(query == null ? new OaProject() : query.toEntity(), pageQuery);
        List<ProjectVO> items = page.getItems() == null
                ? List.of()
                : page.getItems().stream().map(item -> ProjectVO.from(item, canViewCost)).toList();
        return R.ok(new PageResult<>(items, page.getTotal(), page.getPageNum(), page.getPageSize()));
    }

    @GetMapping("/project/{id}")
    @SaCheckPermission("oa:project:list")
    public R<ProjectVO> getInfo(@PathVariable("id") Long id) {
        OaProject project = oaProjectService.getById(id);
        if (project == null || !Integer.valueOf(0).equals(project.getDeleted())) {
            return R.fail(404, "项目不存在");
        }
        return R.ok(ProjectVO.from(project, canViewCost()));
    }

    @GetMapping("/project/{id}/detail")
    @SaCheckPermission("oa:project:list")
    public R<ProjectWorkspaceVO> getDetail(@PathVariable("id") Long id) {
        return R.ok(ProjectWorkspaceVO.from(oaProjectService.getProjectDetail(id), canViewCost()));
    }

    @GetMapping("/project/{id}/workspace")
    @SaCheckPermission("oa:project:list")
    public R<ProjectWorkspaceVO> getWorkspace(@PathVariable("id") Long id) {
        return R.ok(ProjectWorkspaceVO.from(oaProjectService.getProjectDetail(id), canViewCost()));
    }

    @GetMapping("/project/{id}/members")
    @SaCheckPermission("oa:project:list")
    public R<List<ProjectMemberVO>> members(@PathVariable("id") Long id) {
        return R.ok(oaProjectService.listMembers(id).stream().map(ProjectMemberVO::from).toList());
    }

    @GetMapping("/project/{id}/milestones")
    @SaCheckPermission("oa:project:list")
    public R<List<ProjectTaskVO>> milestones(@PathVariable("id") Long id) {
        return R.ok(oaProjectService.listMilestones(id).stream().map(ProjectTaskVO::from).toList());
    }

    @GetMapping("/project/{id}/wbs")
    @SaCheckPermission("oa:project:list")
    public R<List<ProjectTaskVO>> wbs(@PathVariable("id") Long id) {
        return R.ok(oaProjectService.listWbsTasks(id).stream().map(ProjectTaskVO::from).toList());
    }

    @GetMapping("/project/{id}/dependency/list")
    @SaCheckPermission("oa:project:list")
    public R<List<ProjectDependencyVO>> dependencies(@PathVariable("id") Long id) {
        return R.ok(oaProjectService.listDependencies(id).stream().map(ProjectDependencyVO::from).toList());
    }

    @GetMapping("/project/{id}/gantt-cpm")
    @SaCheckPermission("oa:project:list")
    public R<com.cloudflow.oa.service.impl.OaProjectGanttService.ProjectGanttCpmVO> ganttCpm(@PathVariable("id") Long id) {
        return R.ok(projectGanttService.computeGanttCpm(id));
    }

    @GetMapping("/project/{id}/workload")
    @SaCheckPermission("oa:project:list")
    public R<com.cloudflow.oa.service.impl.OaProjectGanttService.ProjectWorkloadVO> workload(@PathVariable("id") Long id) {
        return R.ok(projectGanttService.computeWorkload(id));
    }

    @GetMapping("/project/{id}/risks")
    @SaCheckPermission("oa:project:list")
    public R<List<ProjectRiskVO>> risks(@PathVariable("id") Long id) {
        return R.ok(oaProjectService.listRisks(id).stream().map(ProjectRiskVO::from).toList());
    }

    @GetMapping("/project/{id}/cost-summary")
    @SaCheckPermission("oa:project:list")
    public R<ProjectCostSummaryVO> costSummary(@PathVariable("id") Long id) {
        return R.ok(ProjectWorkspaceVO.maskCostSummary(oaProjectService.getCostSummary(id), canViewCost()));
    }

    @SysLog("新增项目")
    @RepeatSubmit
    @PostMapping("/project")
    @SaCheckPermission("oa:project:add")
    public R<Long> add(@RequestBody ProjectRequest project) {
        return R.ok(oaProjectService.createProject(project == null ? null : project.toEntity()));
    }

    @SysLog("新增项目成员")
    @RepeatSubmit
    @PostMapping("/project/member")
    @SaCheckPermission("oa:project:edit")
    public R<Void> addMember(@RequestBody ProjectMemberRequest member) {
        return R.result(oaProjectService.addMember(member == null ? null : member.toEntity()));
    }

    @SysLog("修改项目成员")
    @PutMapping("/project/member")
    @SaCheckPermission("oa:project:edit")
    public R<Void> editMember(@RequestBody ProjectMemberRequest member) {
        return R.result(oaProjectService.updateMember(member == null ? null : member.toEntity()));
    }

    @SysLog("删除项目成员")
    @DeleteMapping("/project/member/{ids}")
    @SaCheckPermission("oa:project:edit")
    public R<Void> removeMember(@PathVariable("ids") List<Long> ids) {
        return R.result(oaProjectService.removeMembers(ids));
    }

    @SysLog("新增项目里程碑")
    @RepeatSubmit
    @PostMapping("/project/milestone")
    @SaCheckPermission("oa:project:edit")
    public R<Void> addMilestone(@RequestBody ProjectTaskRequest milestone) {
        return R.result(oaProjectService.addMilestone(milestone == null ? null : milestone.toEntity()));
    }

    @SysLog("修改项目里程碑")
    @PutMapping("/project/milestone")
    @SaCheckPermission("oa:project:edit")
    public R<Void> editMilestone(@RequestBody ProjectTaskRequest milestone) {
        return R.result(oaProjectService.updateMilestone(milestone == null ? null : milestone.toEntity()));
    }

    @SysLog("删除项目里程碑")
    @DeleteMapping("/project/milestone/{ids}")
    @SaCheckPermission("oa:project:edit")
    public R<Void> removeMilestone(@PathVariable("ids") List<Long> ids) {
        return R.result(oaProjectService.removeMilestones(ids));
    }

    @SysLog("新增项目风险")
    @RepeatSubmit
    @PostMapping("/project/risk")
    @SaCheckPermission("oa:project:edit")
    public R<Void> addRisk(@RequestBody ProjectRiskRequest risk) {
        return R.result(oaProjectService.addRisk(risk == null ? null : risk.toEntity()));
    }

    @SysLog("修改项目风险")
    @PutMapping("/project/risk")
    @SaCheckPermission("oa:project:edit")
    public R<Void> editRisk(@RequestBody ProjectRiskRequest risk) {
        return R.result(oaProjectService.updateRisk(risk == null ? null : risk.toEntity()));
    }

    @SysLog("删除项目风险")
    @DeleteMapping("/project/risk/{ids}")
    @SaCheckPermission("oa:project:edit")
    public R<Void> removeRisk(@PathVariable("ids") List<Long> ids) {
        return R.result(oaProjectService.removeRisks(ids));
    }

    @SysLog("新增WBS任务")
    @RepeatSubmit
    @PostMapping("/project/wbs")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> addWbs(@RequestBody ProjectTaskRequest task) {
        return R.result(oaProjectService.addWbsTask(task == null ? null : task.toEntity()));
    }

    @SysLog("修改WBS任务")
    @PutMapping("/project/wbs")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> editWbs(@RequestBody ProjectTaskRequest task) {
        return R.result(oaProjectService.updateWbsTask(task == null ? null : task.toEntity()));
    }

    @SysLog("批量调整WBS树")
    @PutMapping("/project/wbs/tree")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> updateWbsTree(@RequestParam("projectId") Long projectId,
                                 @RequestBody List<ProjectWbsTreeNodeDTO> nodes) {
        return R.result(oaProjectService.updateWbsTree(projectId, nodes));
    }

    @SysLog("删除WBS任务")
    @DeleteMapping("/project/wbs/{ids}")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> removeWbs(@PathVariable("ids") List<Long> ids) {
        return R.result(oaProjectService.removeWbsTasks(ids));
    }

    @SysLog("新增项目依赖")
    @RepeatSubmit
    @PostMapping("/project/dependency")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> addDependency(@RequestBody ProjectDependencyRequest dependency) {
        return R.result(oaProjectService.addDependency(dependency == null ? null : dependency.toEntity()));
    }

    @SysLog("修改项目依赖")
    @PutMapping("/project/dependency")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> editDependency(@RequestBody ProjectDependencyRequest dependency) {
        return R.result(oaProjectService.updateDependency(dependency == null ? null : dependency.toEntity()));
    }

    @SysLog("删除项目依赖")
    @DeleteMapping("/project/dependency/{ids}")
    @SaCheckPermission("oa:project:wbs")
    public R<Void> removeDependency(@PathVariable("ids") List<Long> ids) {
        return R.result(oaProjectService.removeDependencies(ids));
    }

    @SysLog("修改项目")
    @PutMapping("/project")
    @SaCheckPermission("oa:project:edit")
    public R<Void> edit(@RequestBody ProjectRequest project) {
        return R.result(oaProjectService.updateProject(project == null ? null : project.toEntity()));
    }

    @SysLog("提交项目立项")
    @RepeatSubmit
    @PostMapping("/project/submit/{id}")
    @SaCheckPermission("oa:project:submit")
    public R<Void> submit(@PathVariable("id") Long id) {
        return R.result(oaProjectService.submitProject(id));
    }

    @SysLog("归档项目")
    @RepeatSubmit
    @PostMapping("/project/archive/{id}")
    @SaCheckPermission("oa:project:archive")
    public R<Void> archive(@PathVariable("id") Long id) {
        return R.result(oaProjectService.archiveProject(id));
    }

    @SysLog("项目基线快照")
    @RepeatSubmit
    @PostMapping("/project/{id}/baseline/snapshot")
    @SaCheckPermission("oa:project:baseline")
    public R<Void> snapshotBaseline(@PathVariable("id") Long id) {
        return R.result(oaProjectService.snapshotBaseline(id));
    }

    @SysLog("删除项目")
    @DeleteMapping("/project/{ids}")
    @SaCheckPermission("oa:project:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        for (Long id : ids) {
            OaProject project = new OaProject();
            project.setProjectId(id);
            project.setDeleted(1);
            oaProjectService.updateById(project);
        }
        return R.ok();
    }

    // ==================== 项目模板 ====================

    @GetMapping({"/project-templates", "/project/templates/list"})
    @SaCheckPermission("oa:project-template:list")
    public R<List<ProjectTemplateVO>> listTemplates() {
        return R.ok(projectTemplateService.list().stream().map(ProjectTemplateVO::from).toList());
    }

    @GetMapping({"/project-templates/{id}", "/project/templates/{id}"})
    @SaCheckPermission("oa:project-template:list")
    public R<ProjectTemplateDetailVO> templateDetail(@PathVariable("id") Long id) {
        return R.ok(ProjectTemplateDetailVO.from(projectTemplateService.detail(id)));
    }

    @PostMapping({"/project-templates", "/project/templates"})
    @SaCheckPermission("oa:project-template:edit")
    @RepeatSubmit
    @SysLog("保存项目模板")
    public R<Long> saveTemplate(@RequestBody ProjectTemplateSaveRequest request) {
        return R.ok(projectTemplateService.save(request == null ? null : request.toDto()));
    }

    @PostMapping({"/project-templates/{id}/apply/{projectId}", "/project/templates/{id}/apply/{projectId}"})
    @SaCheckPermission("oa:project:edit")
    @RepeatSubmit
    @SysLog("应用项目任务模板")
    public R<Void> applyTemplate(@PathVariable("id") Long id, @PathVariable("projectId") Long projectId) {
        projectTemplateService.applyTemplate(id, projectId);
        return R.ok();
    }

    @PostMapping({"/project-templates/from-project/{projectId}", "/project/templates/from-project/{projectId}"})
    @SaCheckPermission("oa:project-template:edit")
    @RepeatSubmit
    @SysLog("从项目保存任务模板")
    public R<Long> saveTemplateFromProject(@PathVariable("projectId") Long projectId,
                                           @RequestBody ProjectTemplateRequest template) {
        return R.ok(projectTemplateService.saveFromProject(projectId, template == null ? null : template.toEntity()));
    }

    // ==================== 协作任务 ====================

    @GetMapping("/work-task/list")
    @SaCheckPermission("oa:work-task:list")
    public R<List<WorkTaskVO>> listWorkTasks(@RequestParam(value = "status", required = false) String status) {
        Long userId = UserContext.getUserId();
        return R.ok(workTaskService.getMyTasks(userId, status).stream().map(WorkTaskVO::from).toList());
    }

    @GetMapping("/work-task/{taskId}")
    @SaCheckPermission("oa:work-task:view")
    public R<WorkTaskVO> getWorkTaskInfo(@PathVariable("taskId") Long taskId) {
        return R.ok(WorkTaskVO.from(workTaskService.getById(taskId)));
    }

    @SysLog("创建协作任务")
    @RepeatSubmit
    @PostMapping("/work-task")
    @SaCheckPermission("oa:work-task:add")
    public R<Boolean> addWorkTask(@RequestBody WorkTaskRequest request) {
        WorkTask workTask = request == null ? new WorkTask() : request.toEntity();
        workTask.setOwnerId(UserContext.getUserId());
        workTask.setDeptId(UserContext.getDeptId());
        workTask.setCreateBy(String.valueOf(UserContext.getUserId()));
        workTask.setCreateTime(LocalDateTime.now());
        if (workTask.getAssigneeId() == null) {
            workTask.setAssigneeId(UserContext.getUserId());
        }
        if (workTask.getStatus() == null) {
            workTask.setStatus("TODO");
        }
        return R.ok(workTaskService.save(workTask));
    }

    @SysLog("修改协作任务")
    @PutMapping("/work-task")
    @SaCheckPermission("oa:work-task:edit")
    public R<Boolean> editWorkTask(@RequestBody WorkTaskRequest request) {
        WorkTask workTask = request == null ? new WorkTask() : request.toEntity();
        workTask.setUpdateBy(String.valueOf(UserContext.getUserId()));
        workTask.setUpdateTime(LocalDateTime.now());
        return R.ok(workTaskService.updateById(workTask));
    }

    @SysLog("修改任务状态")
    @PutMapping("/work-task/status")
    @SaCheckPermission("oa:work-task:status")
    public R<Boolean> updateWorkTaskStatus(@RequestBody WorkTaskStatusDTO dto) {
        return R.ok(workTaskService.updateStatus(dto.getTaskId(), dto.getStatus()));
    }

    @SysLog("删除协作任务")
    @DeleteMapping("/work-task/{taskId}")
    @SaCheckPermission("oa:work-task:remove")
    public R<Boolean> removeWorkTask(@PathVariable("taskId") Long taskId) {
        return R.ok(workTaskService.removeById(taskId));
    }

    private static boolean canViewCost() {
        return StpUtil.hasPermission("oa:activity-cost:list");
    }
}

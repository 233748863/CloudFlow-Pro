package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.datascope.DataScopeUtils;
import com.cloudflow.oa.constant.OaBusinessTypes;
import com.cloudflow.oa.domain.KnowledgeDocument;
import com.cloudflow.oa.domain.KnowledgeRead;
import com.cloudflow.oa.domain.vo.ReadStatsVO;
import com.cloudflow.oa.domain.vo.ReadUserVO;
import com.cloudflow.oa.mapper.KnowledgeDocumentMapper;
import com.cloudflow.oa.mapper.KnowledgeReadMapper;
import com.cloudflow.oa.service.IKnowledgeService;
import com.cloudflow.oa.service.OaWorkflowBridgeService;
import com.cloudflow.oa.util.OaAttachmentUrlUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class KnowledgeServiceImpl extends ServiceImpl<KnowledgeDocumentMapper, KnowledgeDocument>
        implements IKnowledgeService {

    private final KnowledgeReadMapper readMapper;
    private final OaWorkflowBridgeService oaWorkflowBridgeService;
    private final OaRemoteReferenceService remoteReferenceService;

    public KnowledgeServiceImpl(KnowledgeReadMapper readMapper,
                                OaWorkflowBridgeService oaWorkflowBridgeService,
                                OaRemoteReferenceService remoteReferenceService) {
        this.readMapper = readMapper;
        this.oaWorkflowBridgeService = oaWorkflowBridgeService;
        this.remoteReferenceService = remoteReferenceService;
    }

    @Override
    public List<KnowledgeDocument> getMyReadableList(String keyword, String category, Boolean unreadOnly) {
        Set<String> roleIds = UserContext.getRoles();
        if (roleIds == null) {
            roleIds = new HashSet<>();
        }
        String deptId = String.valueOf(UserContext.getDeptId() != null ? UserContext.getDeptId() : -1L);
        return baseMapper.selectPublishedForUser(
                UserContext.getUserId(),
                deptId,
                roleIds,
                keyword,
                category,
                Boolean.TRUE.equals(unreadOnly)
        );
    }

    @Override
    public Page<KnowledgeDocument> getMySubmissions(String keyword, String category, String status,
                                                    Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeDocument::getSubmitterId, UserContext.getUserId())
                .eq(KnowledgeDocument::getDeleted, "0")
                .eq(StringUtils.hasText(category), KnowledgeDocument::getCategory, category)
                .eq(StringUtils.hasText(status), KnowledgeDocument::getStatus, status)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(KnowledgeDocument::getTitle, keyword)
                        .or()
                        .like(KnowledgeDocument::getSummary, keyword)
                        .or()
                        .like(KnowledgeDocument::getContent, keyword))
                .orderByDesc(KnowledgeDocument::getCreateTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public Page<KnowledgeDocument> getManageList(String keyword, String category, String status,
                                                 Integer pageNum, Integer pageSize) {
        LambdaQueryWrapper<KnowledgeDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeDocument::getDeleted, "0")
                .eq(StringUtils.hasText(category), KnowledgeDocument::getCategory, category)
                .eq(StringUtils.hasText(status), KnowledgeDocument::getStatus, status)
                .and(StringUtils.hasText(keyword), w -> w
                        .like(KnowledgeDocument::getTitle, keyword)
                        .or()
                        .like(KnowledgeDocument::getSummary, keyword)
                        .or()
                        .like(KnowledgeDocument::getContent, keyword))
                .orderByDesc(KnowledgeDocument::getCreateTime);
        return page(new Page<>(pageNum, pageSize), wrapper);
    }

    @Override
    public KnowledgeDocument getReadableDetail(Long documentId) {
        KnowledgeDocument document = getById(documentId);
        if (document == null || !Integer.valueOf(0).equals(document.getDeleted())) {
            throw new IllegalArgumentException("知识文档不存在");
        }
        if ("PUBLISHED".equals(document.getStatus()) && !isVisibleToCurrentUser(document) && !hasManageRole()) {
            throw new IllegalArgumentException("无权查看该知识文档");
        }
        if (!"PUBLISHED".equals(document.getStatus())
                && !isOwner(document)
                && !hasManageRole()) {
            throw new IllegalArgumentException("无权查看该知识文档");
        }
        document.setIsRead(hasRead(documentId));
        document.setReadCount(countReads(documentId));
        return document;
    }

    @Override
    @Audit(name = "创建知识库文档", spel = "#document")
    public boolean createDraft(KnowledgeDocument document) {
        normalizeDocument(document);
        LocalDateTime now = LocalDateTime.now();
        document.setDocumentId(null);
        document.setTenantId(UserContext.getTenantId());
        document.setSubmitterId(UserContext.getUserId());
        document.setSubmitterName(UserContext.getUserName());
        document.setDeptId(UserContext.getDeptId());
        document.setDeptName(UserContext.getDeptName());
        document.setStatus("DRAFT");
        document.setExternalVisibleFlag(0);
        document.setExternalVersionId(null);
        document.setExternalAttachmentFileIds(null);
        document.setDeleted(0);
        document.setCreateBy(UserContext.getUserName());
        document.setCreateTime(now);
        document.setUpdateBy(UserContext.getUserName());
        document.setUpdateTime(now);
        return save(document);
    }

    @Override
    @Audit(name = "修改知识库文档", spel = "#document")
    public boolean updateDraft(KnowledgeDocument document) {
        if (document == null || document.getDocumentId() == null) {
            throw new IllegalArgumentException("文档ID不能为空");
        }
        KnowledgeDocument old = requireDocument(document.getDocumentId());
        // M1-4: 所有权校验
        DataScopeUtils.assertOwnership(old, KnowledgeDocument::getSubmitterId, "知识文档");
        if (!"DRAFT".equals(old.getStatus()) && !"REJECTED".equals(old.getStatus())) {
            throw new IllegalArgumentException("只有草稿或已驳回文档可以修改");
        }
        normalizeDocument(document);
        document.setStatus(old.getStatus());
        document.setTenantId(old.getTenantId());
        document.setExternalVisibleFlag(null);
        document.setExternalVersionId(null);
        document.setExternalAttachmentFileIds(null);
        document.setSubmitterId(old.getSubmitterId());
        document.setSubmitterName(old.getSubmitterName());
        document.setDeptId(old.getDeptId());
        document.setDeptName(old.getDeptName());
        document.setInstanceId(old.getInstanceId());
        document.setSubmitTime(old.getSubmitTime());
        document.setPublishTime(old.getPublishTime());
        document.setDeleted(0);
        document.setUpdateBy(UserContext.getUserName());
        document.setUpdateTime(LocalDateTime.now());
        return updateById(document);
    }

    @Override
    @Audit(name = "提交知识库发布审批", spel = "#documentId")
    @Transactional(rollbackFor = Exception.class)
    public boolean submit(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        DataScopeUtils.assertOwnership(document, KnowledgeDocument::getSubmitterId, "知识文档");
        if (!"DRAFT".equals(document.getStatus()) && !"REJECTED".equals(document.getStatus())) {
            throw new IllegalArgumentException("只有草稿或已驳回文档可以提交审批");
        }
        normalizeDocument(document);
        String reservation = oaWorkflowBridgeService.submitApproval(
                OaBusinessTypes.KNOWLEDGE_DOCUMENT,
                document.getDocumentId(),
                document.getTitle(),
                "knowledge_publish",
                workflowVariables(document));
        LocalDateTime now = LocalDateTime.now();
        document.setStatus("APPROVING");
        document.setSubmitTime(now);
        document.setInstanceId(reservation);
        document.setUpdateBy(UserContext.getUserName());
        document.setUpdateTime(now);
        return updateById(document);
    }

    @Override
    @Audit(name = "撤回知识库发布审批", spel = "#documentId")
    @Transactional(rollbackFor = Exception.class)
    public boolean recall(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        DataScopeUtils.assertOwnership(document, KnowledgeDocument::getSubmitterId, "知识文档");
        if (!"APPROVING".equals(document.getStatus()) && !"PENDING".equals(document.getStatus())) {
            throw new IllegalArgumentException("只有审批中的文档可以撤回");
        }
        String instanceId = document.getInstanceId();
        document.setStatus("DRAFT");
        document.setInstanceId(null);
        document.setUpdateBy(UserContext.getUserName());
        document.setUpdateTime(LocalDateTime.now());
        boolean updated = updateById(document);
        if (updated) {
            oaWorkflowBridgeService.cancelWorkflow(
                    OaBusinessTypes.KNOWLEDGE_DOCUMENT,
                    document.getDocumentId(),
                    instanceId,
                    "申请人撤回知识库发布审批");
        }
        return updated;
    }

    static Map<String, Object> workflowVariables(KnowledgeDocument document) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("documentId", document.getDocumentId());
        variables.put("title", document.getTitle());
        variables.put("documentTitle", document.getTitle());
        variables.put("category", document.getCategory());
        variables.put("categoryName", document.getCategory());
        variables.put("summary", document.getSummary());
        variables.put("scopeType", document.getScopeType());
        variables.put("publishScope", switch (document.getScopeType()) {
            case "ALL" -> "全员";
            case "DEPT" -> "部门";
            case "ROLE" -> "指定角色";
            default -> throw new IllegalArgumentException("知识文档可见范围无效");
        });
        variables.put("scopeValue", document.getScopeValue());
        variables.put("submitterId", document.getSubmitterId());
        variables.put("submitterName", document.getSubmitterName());
        variables.put("deptName", document.getDeptName());
        return variables;
    }

    @Override
    @Audit(name = "删除知识库文档", spel = "#documentId", diff = true, highRisk = true)
    public boolean removeDocument(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        if (!isOwner(document) && !hasManageRole()) {
            throw new IllegalArgumentException("无权删除该知识文档");
        }
        if ("APPROVING".equals(document.getStatus()) || "PENDING".equals(document.getStatus())) {
            throw new IllegalArgumentException("审批中的文档不能删除");
        }
        return update(new LambdaUpdateWrapper<KnowledgeDocument>()
                .eq(KnowledgeDocument::getTenantId, document.getTenantId())
                .eq(KnowledgeDocument::getDocumentId, documentId)
                .eq(KnowledgeDocument::getVersion, document.getVersion())
                .eq(KnowledgeDocument::getDeleted, 0)
                .notIn(KnowledgeDocument::getStatus, List.of("APPROVING", "PENDING"))
                .set(KnowledgeDocument::getDeleted, 1)
                .set(KnowledgeDocument::getExternalVisibleFlag, 0)
                .set(KnowledgeDocument::getExternalVersionId, null)
                .set(KnowledgeDocument::getExternalAttachmentFileIds, null)
                .set(KnowledgeDocument::getVersion, Math.addExact(document.getVersion(), 1))
                .set(KnowledgeDocument::getUpdateBy, UserContext.getUserName())
                .set(KnowledgeDocument::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    @Transactional
    public boolean read(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        if (!"PUBLISHED".equals(document.getStatus()) || !isVisibleToCurrentUser(document)) {
            throw new IllegalArgumentException("无权阅读该知识文档");
        }
        if (hasRead(documentId)) {
            return true;
        }
        try {
            KnowledgeRead read = new KnowledgeRead();
            read.setTenantId(UserContext.getTenantId() != null ? UserContext.getTenantId() : document.getTenantId());
            read.setDocumentId(documentId);
            read.setUserId(UserContext.getUserId());
            read.setUserName(UserContext.getUserName());
            read.setReadTime(LocalDateTime.now());
            readMapper.insert(read);
            return true;
        } catch (Exception e) {
            return true;
        }
    }

    @Override
    public ReadStatsVO getReadStats(Long documentId) {
        KnowledgeDocument document = requireDocument(documentId);
        LambdaQueryWrapper<KnowledgeRead> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeRead::getDocumentId, documentId)
                .orderByDesc(KnowledgeRead::getReadTime);
        List<KnowledgeRead> reads = readMapper.selectList(wrapper);
        List<Map<String, Object>> expectedUsers = selectExpectedReaders(document);
        Map<Long, Map<String, Object>> expectedByUserId = expectedUsers.stream()
                .filter(row -> mapUserId(row) != null)
                .collect(Collectors.toMap(
                        row -> Objects.requireNonNull(mapUserId(row)),
                        row -> row,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
        Set<Long> readUserIds = new LinkedHashSet<>();
        List<ReadUserVO> readUsers = new ArrayList<>();
        for (KnowledgeRead readRecord : reads) {
            Long userId = readRecord.getUserId();
            if (userId == null || !readUserIds.add(userId)) {
                continue;
            }
            Map<String, Object> row = expectedByUserId.get(userId);
            ReadUserVO userVO = new ReadUserVO();
            userVO.setUserId(userId);
            String expectedUserName = row == null ? "" : stringValue(row.get("userName"));
            userVO.setUserName(StringUtils.hasText(expectedUserName) ? expectedUserName : stringValue(readRecord.getUserName()));
            userVO.setNickName(row == null ? "" : stringValue(row.get("nickName")));
            userVO.setDeptName(row == null ? "" : stringValue(row.get("deptName")));
            userVO.setReadTime(readRecord.getReadTime());
            readUsers.add(userVO);
        }
        List<ReadUserVO> unreadUsers = new ArrayList<>();
        for (Map<String, Object> row : expectedUsers) {
            Long userId = mapUserId(row);
            if (userId == null || readUserIds.contains(userId)) {
                continue;
            }
            ReadUserVO userVO = new ReadUserVO();
            userVO.setUserId(userId);
            userVO.setUserName(stringValue(row.get("userName")));
            userVO.setNickName(stringValue(row.get("nickName")));
            userVO.setDeptName(stringValue(row.get("deptName")));
            unreadUsers.add(userVO);
        }
        ReadStatsVO stats = new ReadStatsVO();
        stats.setReadCount(readUsers.size());
        stats.setExpectedCount(expectedUsers.size());
        stats.setUnreadCount(unreadUsers.size());
        stats.setReadUsers(readUsers);
        stats.setUnreadUsers(unreadUsers);
        return stats;
    }

    private KnowledgeDocument requireDocument(Long documentId) {
        KnowledgeDocument document = getById(documentId);
        if (document == null || !Integer.valueOf(0).equals(document.getDeleted())) {
            throw new IllegalArgumentException("知识文档不存在");
        }
        return document;
    }

    private void normalizeDocument(KnowledgeDocument document) {
        if (document == null) {
            throw new IllegalArgumentException("知识文档不能为空");
        }
        if (!StringUtils.hasText(document.getTitle())) {
            throw new IllegalArgumentException("标题不能为空");
        }
        if (!StringUtils.hasText(document.getCategory())) {
            throw new IllegalArgumentException("分类不能为空");
        }
        if (!StringUtils.hasText(document.getContent())) {
            throw new IllegalArgumentException("正文不能为空");
        }
        if (!StringUtils.hasText(document.getScopeType())) {
            document.setScopeType("ALL");
        }
        if (!"ALL".equals(document.getScopeType())
                && !"DEPT".equals(document.getScopeType())
                && !"ROLE".equals(document.getScopeType())) {
            throw new IllegalArgumentException("可见范围只能是 ALL、DEPT 或 ROLE");
        }
        if (!"ALL".equals(document.getScopeType()) && !StringUtils.hasText(document.getScopeValue())) {
            throw new IllegalArgumentException("定向可见范围值不能为空");
        }
        if ("ALL".equals(document.getScopeType())) {
            document.setScopeValue(null);
        } else {
            List<String> scopeValues = parseScopeValues(document.getScopeValue());
            if (scopeValues.isEmpty()) {
                throw new IllegalArgumentException("定向可见范围值不能为空");
            }
            document.setScopeValue(String.join(",", scopeValues));
        }
        document.setAttachmentUrl(
                OaAttachmentUrlUtils.normalizeMultiAttachmentUrls(document.getAttachmentUrl(), "知识库附件")
        );
    }

    private boolean isOwner(KnowledgeDocument document) {
        return Objects.equals(document.getSubmitterId(), UserContext.getUserId());
    }

    private boolean hasManageRole() {
        Set<String> roles = UserContext.getRoles();
        if (roles == null) {
            return false;
        }
        return roles.stream()
                .filter(Objects::nonNull)
                .map(String::toLowerCase)
                .anyMatch(role -> "admin".equals(role) || "hr".equals(role) || "role_admin".equals(role) || "role_hr".equals(role));
    }

    private boolean isVisibleToCurrentUser(KnowledgeDocument document) {
        if ("ALL".equals(document.getScopeType())) {
            return true;
        }
        List<String> scopeValues = parseScopeValues(document.getScopeValue());
        if ("DEPT".equals(document.getScopeType())) {
            return UserContext.getDeptId() != null && scopeValues.contains(String.valueOf(UserContext.getDeptId()));
        }
        if ("ROLE".equals(document.getScopeType())) {
            Set<String> roles = UserContext.getRoles();
            return roles != null && roles.stream()
                    .filter(Objects::nonNull)
                    .anyMatch(scopeValues::contains);
        }
        return false;
    }

    private boolean hasRead(Long documentId) {
        LambdaQueryWrapper<KnowledgeRead> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeRead::getDocumentId, documentId)
                .eq(KnowledgeRead::getUserId, UserContext.getUserId());
        return !readMapper.selectPage(new Page<>(1, 1, false), wrapper).getRecords().isEmpty();
    }

    private int countReads(Long documentId) {
        LambdaQueryWrapper<KnowledgeRead> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(KnowledgeRead::getDocumentId, documentId);
        return Math.toIntExact(readMapper.selectCount(wrapper));
    }


    private List<String> parseScopeValues(String scopeValue) {
        if (!StringUtils.hasText(scopeValue)) {
            return Collections.emptyList();
        }
        Set<String> values = new LinkedHashSet<>();
        for (String value : scopeValue.split(",")) {
            if (StringUtils.hasText(value)) {
                values.add(value.trim());
            }
        }
        return new ArrayList<>(values);
    }

    private List<Map<String, Object>> selectExpectedReaders(KnowledgeDocument document) {
        List<String> scopeValues = parseScopeValues(document.getScopeValue());
        if (!"ALL".equals(document.getScopeType()) && scopeValues.isEmpty()) {
            return Collections.emptyList();
        }
        return normalizeUserRows(remoteReferenceService.selectExpectedReaders(
                document.getTenantId(),
                document.getScopeType(),
                scopeValues,
                false
        ));
    }

    private List<Map<String, Object>> normalizeUserRows(List<Map<String, Object>> rows) {
        List<Map<String, Object>> result = new ArrayList<>();
        Set<Long> seenUserIds = new LinkedHashSet<>();
        for (Map<String, Object> row : rows) {
            Long userId = mapUserId(row);
            if (userId == null || !seenUserIds.add(userId)) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("userId", userId);
            item.put("userName", stringValue(rowValue(row, "userName", "user_name", "USER_NAME")));
            item.put("deptName", stringValue(rowValue(row, "deptName", "dept_name", "DEPT_NAME")));
            result.add(item);
        }
        return result;
    }

    private Long mapUserId(Map<String, Object> row) {
        Object value = rowValue(row, "userId", "user_id", "USER_ID");
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        if (value != null && StringUtils.hasText(String.valueOf(value))) {
            return Long.valueOf(String.valueOf(value));
        }
        return null;
    }

    private Object rowValue(Map<String, Object> row, String... keys) {
        for (String key : keys) {
            if (row.containsKey(key)) {
                return row.get(key);
            }
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            for (String key : keys) {
                if (entry.getKey().equalsIgnoreCase(key)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private String stringValue(Object value) {
        return value != null ? String.valueOf(value) : "";
    }
}

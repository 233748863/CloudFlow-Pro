package com.cloudflow.workflow.domain.dto;

import com.cloudflow.common.core.domain.PageQuery;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 流程引擎旧接口分页过滤适配对象（仅过渡承载历史 params 查询参数，阶段 3 工作流重构后下线）。
 */
@Deprecated
@Data
@EqualsAndHashCode(callSuper = true)
public class WorkflowFilterPageQuery extends PageQuery {

    private static final long serialVersionUID = 1L;

    private Map<String, Object> params = new HashMap<>();

    public static Map<String, Object> extractParams(PageQuery query) {
        if (query instanceof WorkflowFilterPageQuery filterQuery && filterQuery.getParams() != null) {
            return filterQuery.getParams();
        }
        return Collections.emptyMap();
    }
}

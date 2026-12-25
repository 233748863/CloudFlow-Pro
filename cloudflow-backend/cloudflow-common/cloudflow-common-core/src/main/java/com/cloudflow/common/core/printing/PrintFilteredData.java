package com.cloudflow.common.core.printing;

import java.util.Map;

/** 工作流字段权限过滤后的打印数据载荷。 */
public record PrintFilteredData(Map<String, Object> values) { }

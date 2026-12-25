package com.cloudflow.common.core.web;

import com.cloudflow.common.core.domain.PageResult;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Controller 层 DTO ↔ Map ↔ VO / PageResult 转换工具（阶段 2-6 过渡适配，严禁新接口使用）。
 */
@Deprecated
public final class MapConverters {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private MapConverters() {
    }

    public static Map<String, Object> toMap(Object dto, ObjectMapper objectMapper) {
        if (dto == null) {
            return new LinkedHashMap<>();
        }
        return objectMapper.convertValue(dto, MAP_TYPE);
    }

    public static Map<String, Object> toServiceQuery(Object query, ObjectMapper objectMapper) {
        Map<String, Object> map = toMap(query, objectMapper);
        map.remove("params");
        return map;
    }

    public static <V> PageResult<V> toPageResult(Map<String, Object> raw, Class<V> voType, ObjectMapper mapper) {
        PageResult<V> result = new PageResult<>();
        if (raw == null) {
            result.setItems(Collections.emptyList());
            result.setTotal(0L);
            return result;
        }
        Object rowsObj = raw.get("items");
        if (rowsObj == null) {
            rowsObj = raw.get("rows");
        }
        if (rowsObj == null) {
            rowsObj = raw.get("list");
        }
        List<V> items = new ArrayList<>();
        if (rowsObj instanceof List<?> list) {
            for (Object row : list) {
                if (row instanceof Map<?, ?> m) {
                    items.add(mapper.convertValue(m, voType));
                } else if (row != null) {
                    items.add(mapper.convertValue(row, voType));
                }
            }
        }
        result.setItems(items);
        Object total = raw.get("total");
        result.setTotal(total instanceof Number n ? n.longValue() : 0L);
        Object pageNum = raw.get("pageNum");
        if (pageNum == null) {
            pageNum = raw.get("current");
        }
        Object pageSize = raw.get("pageSize");
        if (pageSize == null) {
            pageSize = raw.get("size");
        }
        result.setPageNum(pageNum instanceof Number n ? n.intValue() : 1);
        result.setPageSize(pageSize instanceof Number n ? n.intValue() : items.size());
        return result;
    }

    public static List<?> extractRows(Map<String, Object> raw) {
        if (raw == null) {
            return Collections.emptyList();
        }
        Object rows = raw.get("items");
        if (rows == null) {
            rows = raw.get("rows");
        }
        if (rows == null) {
            rows = raw.get("list");
        }
        return rows instanceof List<?> list ? list : Collections.emptyList();
    }

    public static <V> V toVO(Map<String, Object> raw, Class<V> voType, ObjectMapper mapper) {
        if (raw == null) {
            return null;
        }
        return mapper.convertValue(raw, voType);
    }

    public static <V> List<V> toVOList(List<?> rows, Class<V> voType, ObjectMapper mapper) {
        if (rows == null || rows.isEmpty()) {
            return Collections.emptyList();
        }
        List<V> result = new ArrayList<>(rows.size());
        for (Object row : rows) {
            if (row != null) {
                result.add(mapper.convertValue(row, voType));
            }
        }
        return result;
    }
}

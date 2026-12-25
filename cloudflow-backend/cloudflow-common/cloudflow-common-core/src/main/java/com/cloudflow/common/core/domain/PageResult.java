package com.cloudflow.common.core.domain;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 全站唯一分页响应结构（统一契约：items + total + pageNum + pageSize）。
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class PageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> items;
    private long total;
    private int pageNum;
    private int pageSize;

    public PageResult() {
        this.items = Collections.emptyList();
        this.pageNum = 1;
        this.pageSize = 20;
    }

    public PageResult(List<T> items, long total, int pageNum, int pageSize) {
        this.items = items == null ? Collections.emptyList() : items;
        this.total = total;
        this.pageNum = Math.max(1, pageNum);
        this.pageSize = Math.max(0, pageSize);
    }

    public PageResult(List<T> items, long total, long pageNum, long pageSize) {
        this(items, total, toSafeInt(pageNum, 1), toSafeInt(pageSize, 0));
    }

    public static <T> PageResult<T> of(List<T> items, long total, int pageNum, int pageSize) {
        return new PageResult<>(items, total, pageNum, pageSize);
    }

    public static <T> PageResult<T> of(List<T> items, long total, long pageNum, long pageSize) {
        return new PageResult<>(items, total, pageNum, pageSize);
    }

    public static <T> PageResult<T> empty(int pageNum, int pageSize) {
        return new PageResult<>(Collections.emptyList(), 0L, pageNum, pageSize);
    }

    /**
     * 从 MyBatis-Plus 分页结果构建全站唯一 PageResult
     */
    public static <T> PageResult<T> build(IPage<T> page) {
        if (page == null) {
            return empty(1, 20);
        }
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    private static int toSafeInt(long value, int fallback) {
        if (value < 0L) {
            return fallback;
        }
        return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
    }
}

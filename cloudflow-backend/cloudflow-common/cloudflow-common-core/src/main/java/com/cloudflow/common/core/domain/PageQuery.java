package com.cloudflow.common.core.domain;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serializable;

/**
 * 全站唯一分页查询入参基类（移除弱类型 Map<String, Object> params，统一分页与排序契约）。
 */
@Data
public class PageQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNum = 1;

    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 100, message = "每页条数最大为 100")
    private Integer pageSize = 20;

    /** 排序字段名（仅由 Mapper 白名单映射后生效，严禁直拼 SQL） */
    private String orderBy;

    /** 排序方向（ASC / DESC） */
    private String orderDirection;

    /**
     * 构建 MyBatis-Plus 分页对象（内置页码 >= 1 与单页上限 100 条保护）。
     */
    public <T> Page<T> build() {
        int current = (pageNum == null || pageNum < 1) ? 1 : pageNum;
        int size = (pageSize == null || pageSize <= 0) ? 20 : Math.min(pageSize, 100);
        return new Page<>(current, size);
    }
}

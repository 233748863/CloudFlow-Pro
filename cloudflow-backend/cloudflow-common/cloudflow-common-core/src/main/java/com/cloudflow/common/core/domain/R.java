package com.cloudflow.common.core.domain;

import com.cloudflow.common.core.context.TraceContext;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import org.slf4j.MDC;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class R<T> implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final int SUCCESS = 200;
    public static final int FAIL = 500;

    private int code;
    private String msg;
    private T data;
    private String traceId;

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    private List<RuleWarningVO> warnings;

    public static <T> R<T> ok() {
        return restResult(null, SUCCESS, "操作成功");
    }

    public static <T> R<T> ok(T data) {
        return restResult(data, SUCCESS, "操作成功");
    }

    public static <T> R<T> fail() {
        return restResult(null, FAIL, "操作失败");
    }

    public static <T> R<T> fail(String msg) {
        return restResult(null, FAIL, msg);
    }

    public static <T> R<T> fail(int code, String msg) {
        return restResult(null, code, msg);
    }

    /**
     * 根据布尔值返回成功或失败结果
     */
    public static R<Void> result(boolean flag) {
        return flag ? ok() : fail();
    }

    /**
     * 判断是否成功
     */
    public boolean isSuccess() {
        return this.code == SUCCESS;
    }

    /**
     * 追加单条业务规则告警（不篡改 msg 文本）
     */
    public R<T> addWarning(RuleWarningVO warning) {
        if (warning == null) {
            return this;
        }
        if (this.warnings == null) {
            this.warnings = new ArrayList<>();
        }
        this.warnings.add(warning);
        return this;
    }

    /**
     * 批量追加业务规则告警（不篡改 msg 文本）
     */
    public R<T> addWarnings(List<RuleWarningVO> items) {
        if (items == null || items.isEmpty()) {
            return this;
        }
        if (this.warnings == null) {
            this.warnings = new ArrayList<>(items.size());
        }
        this.warnings.addAll(items);
        return this;
    }

    private static <T> R<T> restResult(T data, int code, String msg) {
        R<T> apiResult = new R<>();
        apiResult.setCode(code);
        apiResult.setData(data);
        apiResult.setMsg(msg);
        apiResult.setTraceId(MDC.get(TraceContext.MDC_KEY));
        return apiResult;
    }
}

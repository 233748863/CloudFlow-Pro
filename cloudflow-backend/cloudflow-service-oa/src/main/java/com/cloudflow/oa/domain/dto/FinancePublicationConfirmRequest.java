package com.cloudflow.oa.domain.dto;

import com.cloudflow.common.core.exception.ServiceException;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;

import java.io.Serializable;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * 财务公开状态确认请求对象（严格校验 version / publish / fileIds 类型并拒绝未知字段）
 */
public class FinancePublicationConfirmRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer version;
    private Boolean publish;
    private List<String> fileIds;

    public Integer getVersion() {
        return version;
    }

    @JsonIgnore
    public void setVersion(Integer version) {
        this.version = version;
    }

    @JsonSetter("version")
    public void setVersionFromJson(Object raw) {
        if (raw instanceof Integer integerValue) {
            if (integerValue < 0) {
                throw invalid();
            }
            this.version = integerValue;
            return;
        }
        if (raw instanceof Long longValue) {
            if (longValue < 0L || longValue > Integer.MAX_VALUE) {
                throw invalid();
            }
            this.version = longValue.intValue();
            return;
        }
        if (raw instanceof Short shortValue) {
            if (shortValue < 0) {
                throw invalid();
            }
            this.version = shortValue.intValue();
            return;
        }
        if (raw instanceof Byte byteValue) {
            if (byteValue < 0) {
                throw invalid();
            }
            this.version = byteValue.intValue();
            return;
        }
        if (raw instanceof BigInteger bigInteger) {
            if (bigInteger.signum() < 0 || bigInteger.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) > 0) {
                throw invalid();
            }
            this.version = bigInteger.intValue();
            return;
        }
        throw invalid();
    }

    public Boolean getPublish() {
        return publish;
    }

    @JsonIgnore
    public void setPublish(Boolean publish) {
        this.publish = publish;
    }

    @JsonSetter("publish")
    public void setPublishFromJson(Object raw) {
        if (!(raw instanceof Boolean boolValue)) {
            throw invalid();
        }
        this.publish = boolValue;
    }

    public List<String> getFileIds() {
        return fileIds;
    }

    @JsonIgnore
    public void setFileIds(List<String> fileIds) {
        this.fileIds = fileIds;
    }

    @JsonSetter("fileIds")
    public void setFileIdsFromJson(Object raw) {
        if (!(raw instanceof List<?> items)) {
            throw invalid();
        }
        List<String> normalized = new ArrayList<>(items.size());
        for (Object item : items) {
            if (item instanceof String text) {
                normalized.add(text);
            } else if (item instanceof Integer || item instanceof Long || item instanceof Short
                    || item instanceof Byte || item instanceof BigInteger) {
                normalized.add(String.valueOf(item));
            } else {
                throw invalid();
            }
        }
        this.fileIds = normalized;
    }

    @JsonAnySetter
    public void rejectUnknownField(String name, Object value) {
        throw invalid();
    }

    private static ServiceException invalid() {
        return new ServiceException("公开确认内容无效，请重新核对版本与所选票据", 400);
    }
}

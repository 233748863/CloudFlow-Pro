package com.cloudflow.oa.domain.vo;

import com.cloudflow.oa.domain.SysAssetLog;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import org.springframework.beans.BeanUtils;

import java.time.LocalDateTime;

/**
 * 资产变动日志视图对象
 */
@Data
public class AssetLogVO {

    private Long logId;
    private Long tenantId;
    private Long refId;
    private String refType;
    private String type;
    private Integer quantityChange;
    private Long operatorId;
    private Long targetId;
    private String remark;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static AssetLogVO from(SysAssetLog entity) {
        if (entity == null) {
            return null;
        }
        AssetLogVO vo = new AssetLogVO();
        BeanUtils.copyProperties(entity, vo);
        return vo;
    }
}

package com.cloudflow.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.hr.domain.entity.HrMallItem;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

public interface HrMallItemMapper extends BaseMapper<HrMallItem> {

    int deductStock(@Param("itemId") Long itemId,
                    @Param("tenantId") Long tenantId,
                    @Param("quantity") Integer quantity);

    int restoreStock(@Param("itemId") Long itemId,
                     @Param("tenantId") Long tenantId,
                     @Param("quantity") Integer quantity);

    IPage<HrMallItem> selectItemPage(Page<HrMallItem> page,
                                     @Param("tenantId") Long tenantId,
                                     @Param("itemName") String itemName,
                                     @Param("category") String category,
                                     @Param("status") String status);

    int updateShelfStatus(@Param("tenantId") Long tenantId,
                          @Param("id") Long id,
                          @Param("status") String status,
                          @Param("updateBy") String updateBy,
                          @Param("updateTime") LocalDateTime updateTime);
}

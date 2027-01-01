package com.cloudflow.auth.automation.mapper;

import com.cloudflow.auth.automation.entity.SysDomainEventCatalog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 平台标准领域事件目录 Mapper（SQL 全部位于 XML）。
 */
@Mapper
public interface SysDomainEventCatalogMapper {

    List<SysDomainEventCatalog> selectActiveCatalog(
            @Param("module") String module,
            @Param("allowAutomationOnly") Boolean allowAutomationOnly,
            @Param("allowWebhookOnly") Boolean allowWebhookOnly);

    SysDomainEventCatalog selectByEventType(@Param("eventType") String eventType);
}

package com.cloudflow.crm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.crm.domain.CrmTargetListMember;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CrmTargetListMemberMapper extends BaseMapper<CrmTargetListMember> {
    List<CrmTargetListMember> selectByListId(@Param("listId") Long listId);
    int deactivateChildren(@Param("parentId") Long parentId);
    int upsert(@Param("entity") CrmTargetListMember entity);
}

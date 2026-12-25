package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.dto.SysApiRatelimitRuleSaveDTO;
import com.cloudflow.auth.domain.vo.SysApiRatelimitRuleVO;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

public interface ISysApiRatelimitRuleService {

    PageResult<SysApiRatelimitRuleVO> page(String keyword, String status, String dimension, Integer pageNum, Integer pageSize);

    SysApiRatelimitRuleVO getById(Long id);

    boolean save(SysApiRatelimitRuleSaveDTO dto);

    boolean update(SysApiRatelimitRuleSaveDTO dto);

    boolean remove(Long id);

    boolean toggleStatus(Long id, String status);

    List<SysApiRatelimitRuleVO> listActive();

    void publishAllToGateway();
}

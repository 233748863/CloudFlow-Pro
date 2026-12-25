package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.dto.SysIpAclSaveDTO;
import com.cloudflow.auth.domain.vo.SysIpAclVO;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

public interface ISysIpAclService {

    PageResult<SysIpAclVO> page(String keyword, String mode, String status, Integer pageNum, Integer pageSize);

    SysIpAclVO getById(Long id);

    boolean save(SysIpAclSaveDTO dto);

    boolean update(SysIpAclSaveDTO dto);

    boolean remove(Long id);

    boolean toggleStatus(Long id, String status);

    List<SysIpAclVO> listActive();

    void publishAllToGateway();
}

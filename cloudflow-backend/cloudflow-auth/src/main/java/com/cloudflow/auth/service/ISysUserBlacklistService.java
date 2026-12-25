package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.dto.SysUserBlacklistSaveDTO;
import com.cloudflow.auth.domain.vo.SysUserBlacklistVO;
import com.cloudflow.common.core.domain.PageResult;

public interface ISysUserBlacklistService {

    PageResult<SysUserBlacklistVO> page(String keyword, String status, Integer pageNum, Integer pageSize);

    SysUserBlacklistVO getById(Long id);

    boolean ban(SysUserBlacklistSaveDTO dto);

    boolean update(SysUserBlacklistSaveDTO dto);

    boolean remove(Long id);

    boolean unban(Long id);

    boolean isBanned(Long userId);
}

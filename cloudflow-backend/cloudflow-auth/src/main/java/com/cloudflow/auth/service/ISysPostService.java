package com.cloudflow.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.auth.domain.SysPost;
import com.cloudflow.auth.domain.vo.SysPostVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

/**
 * 岗位信息 Service 接口
 */
public interface ISysPostService extends IService<SysPost> {

    boolean checkPostCodeUnique(SysPost post);

    PageResult<SysPostVO> selectPostPage(String postCode, String postName, String status, PageQuery pageQuery);

    List<SysPostVO> selectActivePostOptions();

    List<SysPost> selectAllOrdered();
}

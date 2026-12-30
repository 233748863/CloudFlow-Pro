package com.cloudflow.auth.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.auth.domain.SysPost;
import com.cloudflow.auth.domain.vo.SysPostVO;
import com.cloudflow.auth.mapper.SysPostMapper;
import com.cloudflow.auth.service.ISysPostService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 岗位信息 Service 实现
 */
@Service
@RequiredArgsConstructor
public class SysPostServiceImpl extends ServiceImpl<SysPostMapper, SysPost> implements ISysPostService {

    @Override
    public boolean checkPostCodeUnique(SysPost post) {
        return baseMapper.countByPostCode(post.getPostCode(), post.getPostId()) == 0;
    }

    @Override
    public PageResult<SysPostVO> selectPostPage(String postCode, String postName, String status, PageQuery pageQuery) {
        int pageNum = pageQuery != null ? pageQuery.getPageNum() : 1;
        int pageSize = pageQuery != null ? pageQuery.getPageSize() : 20;
        Page<SysPostVO> page = baseMapper.selectPostPage(new Page<>(pageNum, pageSize), postCode, postName, status);
        return PageResult.of(page.getRecords(), page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }

    @Override
    public List<SysPostVO> selectActivePostOptions() {
        return baseMapper.selectActivePostOptions();
    }

    @Override
    public List<SysPost> selectAllOrdered() {
        return baseMapper.selectAllOrdered();
    }
}

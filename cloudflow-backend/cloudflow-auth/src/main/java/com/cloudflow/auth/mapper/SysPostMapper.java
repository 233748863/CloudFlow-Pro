package com.cloudflow.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.SysPost;
import com.cloudflow.auth.domain.vo.SysPostVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SysPostMapper extends BaseMapper<SysPost> {

    Page<SysPostVO> selectPostPage(Page<SysPostVO> page,
                                   @Param("postCode") String postCode,
                                   @Param("postName") String postName,
                                   @Param("status") String status);

    List<SysPostVO> selectActivePostOptions();

    List<SysPost> selectAllOrdered();

    long countByPostCode(@Param("postCode") String postCode, @Param("excludePostId") Long excludePostId);
}

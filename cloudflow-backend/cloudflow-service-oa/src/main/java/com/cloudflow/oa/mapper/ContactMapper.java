package com.cloudflow.oa.mapper;

import com.cloudflow.oa.domain.vo.DirectoryDeptVO;
import com.cloudflow.oa.domain.vo.DirectoryEmployeeVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 通讯录 Mapper 接口。
 */
@Mapper
public interface ContactMapper {

    int countContacts(@Param("keyword") String keyword, @Param("deptId") Long deptId);

    List<DirectoryEmployeeVO> selectContacts(@Param("keyword") String keyword,
                                             @Param("deptId") Long deptId,
                                             @Param("offset") int offset,
                                             @Param("pageSize") int pageSize);

    List<DirectoryDeptVO> selectDeptTree();

    DirectoryEmployeeVO selectUserDetail(@Param("userId") Long userId);
}

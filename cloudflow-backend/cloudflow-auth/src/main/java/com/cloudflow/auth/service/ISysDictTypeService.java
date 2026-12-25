package com.cloudflow.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.auth.domain.SysDictData;
import com.cloudflow.auth.domain.SysDictType;
import com.cloudflow.auth.domain.SysDictVersion;
import com.cloudflow.auth.domain.dto.DictChangeResult;
import com.cloudflow.auth.domain.vo.DictChangeApprovalDetailVO;
import com.cloudflow.auth.domain.vo.DictChangeApprovalSummaryVO;
import com.cloudflow.auth.domain.vo.SysDictDataVO;
import com.cloudflow.auth.domain.vo.SysDictTypeVO;
import com.cloudflow.auth.domain.vo.SysDictVersionVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

/**
 * 字典类型 Service 接口
 */
public interface ISysDictTypeService extends IService<SysDictType> {

    PageResult<SysDictTypeVO> selectDictTypePage(String dictName, String dictType, String status, PageQuery pageQuery);

    SysDictTypeVO selectDictTypeVOById(Long dictId);

    List<SysDictTypeVO> selectDictTypeOptionVOList();

    List<SysDictDataVO> selectDictDataListForAdmin(String dictType);

    SysDictDataVO selectDictDataVOById(Long dictCode);

    List<SysDictVersionVO> listDictVersionVOs(String dictType);

    List<SysDictType> selectDictTypeAll();

    List<SysDictData> selectDictDataByType(String dictType);

    boolean checkDictTypeUnique(SysDictType dictType);

    boolean insertDictType(SysDictType dictType);

    boolean updateDictType(SysDictType dictType);

    void deleteDictTypeByIds(Long[] dictIds);

    DictChangeResult deleteDictDataByIds(Long[] dictCodes);

    void refreshDictCache(String dictType);

    DictChangeResult saveDictData(SysDictData dictData);

    DictChangeResult updateDictData(SysDictData dictData);

    List<SysDictVersion> listDictVersions(String dictType);

    void rollbackDictVersion(Long versionId);

    List<DictChangeApprovalSummaryVO> listDictChangeApprovals(String dictType);

    DictChangeApprovalDetailVO getDictChangeApprovalDetail(Long approvalId);
}

package com.cloudflow.workflow.service;

import com.cloudflow.workflow.domain.WfProcessCategory;
import com.cloudflow.workflow.domain.vo.ProcessCategoryVO;
import java.util.List;

/**
 * 流程分类服务接口。
 */
public interface IProcessCategoryService {

    List<ProcessCategoryVO> listCategoryTree();

    List<ProcessCategoryVO> listAll();

    ProcessCategoryVO getById(Long categoryId);

    void add(WfProcessCategory category);

    void update(WfProcessCategory category);

    void delete(Long categoryId);

    boolean checkCodeUnique(WfProcessCategory category);
}

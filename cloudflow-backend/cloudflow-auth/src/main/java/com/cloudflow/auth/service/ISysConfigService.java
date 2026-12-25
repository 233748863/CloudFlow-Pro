package com.cloudflow.auth.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.auth.domain.SysConfig;
import com.cloudflow.auth.domain.vo.SysConfigVO;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;

/**
 * 系统参数配置 Service 接口
 */
public interface ISysConfigService extends IService<SysConfig> {

    PageResult<SysConfigVO> selectConfigPage(String configName, String configKey, String configType, PageQuery pageQuery);

    SysConfigVO selectConfigDetailVO(Long configId);

    String selectConfigByKey(String configKey);

    boolean checkConfigKeyUnique(SysConfig config);
}

package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.SysMessageTemplate;
import com.cloudflow.auth.domain.dto.MessageTemplateDTO;
import com.cloudflow.auth.domain.dto.MessageTemplatePreviewDTO;
import com.cloudflow.auth.domain.vo.MessageTemplatePreviewVO;
import com.cloudflow.auth.domain.vo.SysMessageTemplateVO;
import com.cloudflow.common.core.domain.PageResult;

import java.util.List;

public interface MessageTemplateService {
    PageResult<SysMessageTemplateVO> list(String templateCode, String channelType, String status,
                                          int pageNum, int pageSize);
    SysMessageTemplateVO getVO(Long id);
    SysMessageTemplate get(Long id);
    void add(MessageTemplateDTO dto);
    void edit(MessageTemplateDTO dto);
    void remove(List<Long> ids);
    MessageTemplatePreviewVO preview(MessageTemplatePreviewDTO dto);
    SysMessageTemplate findEnabled(String code, String channelType);
}

package com.cloudflow.crm.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.crm.domain.CrmServiceTicket;
import com.cloudflow.crm.domain.dto.CrmServiceTicketQueryDTO;

public interface ICrmServiceTicketService extends IService<CrmServiceTicket> {

    PageResult<CrmServiceTicket> queryPage(CrmServiceTicketQueryDTO query, PageQuery pageQuery);

    CrmServiceTicket getAccessibleTicket(Long ticketId);

    boolean createTicket(CrmServiceTicket ticket);

    boolean updateTicket(CrmServiceTicket ticket);

    boolean resolveTicket(Long ticketId, String solution);

    boolean resolveTicket(Long ticketId, String solution, boolean syncToPortal);

    boolean closeTicket(Long ticketId);

    boolean respondTicket(Long ticketId);

    com.cloudflow.crm.domain.CrmActivity addTicketNote(Long ticketId, String content, boolean internalOnly);

    java.util.List<com.cloudflow.crm.domain.CrmActivity> listTicketNotes(Long ticketId);

    CrmServiceTicket recordCsat(Long ticketId, Integer score, String comment);
}

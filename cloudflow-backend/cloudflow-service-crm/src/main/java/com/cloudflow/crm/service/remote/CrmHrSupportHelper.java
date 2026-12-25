package com.cloudflow.crm.service.remote;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.crm.exception.CrmBusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * CRM 调用 HR 内部接口的强类型适配器，彻底替代跨库直查 hr_* 表。
 */
@Service
@RequiredArgsConstructor
public class CrmHrSupportHelper {

    private final RemoteHrCrmClient hrClient;

    public List<RemoteHrCrmClient.PayrollPeriodVO> listPayrollPeriods(String status) {
        R<List<RemoteHrCrmClient.PayrollPeriodVO>> res = hrClient.listPayrollPeriods(status);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("HR 薪资周期服务暂时不可用");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteHrCrmClient.CompComponentVO> listCompComponents(String status, String componentType, Integer taxable) {
        R<List<RemoteHrCrmClient.CompComponentVO>> res = hrClient.listCompComponents(status, componentType, taxable);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("HR 薪资项目服务暂时不可用");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteHrCrmClient.CompChangeVO> listCompChangesByIds(List<Long> compChangeIds) {
        if (compChangeIds == null || compChangeIds.isEmpty()) {
            return List.of();
        }
        R<List<RemoteHrCrmClient.CompChangeVO>> res = hrClient.listCompChangesByIds(compChangeIds);
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("HR 调薪/提成发放状态服务暂时不可用");
        }
        return res.getData() == null ? List.of() : res.getData();
    }

    public List<RemoteHrCrmClient.ActiveOwnerVO> listActiveOwners() {
        R<List<RemoteHrCrmClient.ActiveOwnerVO>> res = hrClient.listActiveOwners();
        if (res == null || !res.isSuccess()) {
            throw new CrmBusinessException("HR 在职员工服务暂时不可用");
        }
        return res.getData() == null ? List.of() : res.getData();
    }
}

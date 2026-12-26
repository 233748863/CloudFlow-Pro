package com.cloudflow.oa.mapper;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.oa.domain.vo.DirectoryDeptVO;
import com.cloudflow.oa.domain.vo.DirectoryEmployeeVO;
import com.cloudflow.oa.service.remote.OaAuthReferenceClient;
import com.cloudflow.oa.service.remote.dto.OaRemoteModels;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 通讯录远端查询适配器（已解耦跨库直查 sys_user/sys_dept/sys_post，统一经由 cloudflow-auth 内部接口查询）。
 */
@Component
@RequiredArgsConstructor
public class ContactMapper {

    private final OaAuthReferenceClient authClient;

    public int countContacts(String keyword, Long deptId) {
        OaRemoteModels.ContactSearchReq req = new OaRemoteModels.ContactSearchReq();
        req.setTenantId(UserContext.getTenantId());
        req.setKeyword(keyword);
        req.setDeptId(deptId);
        req.setOffset(0);
        req.setLimit(1);
        R<OaRemoteModels.ContactPageVO> res = authClient.searchContacts(req);
        if (res == null || !res.isSuccess() || res.getData() == null || res.getData().getTotal() == null) {
            return 0;
        }
        return Math.toIntExact(res.getData().getTotal());
    }

    public List<DirectoryEmployeeVO> selectContacts(String keyword, Long deptId, int offset, int pageSize) {
        OaRemoteModels.ContactSearchReq req = new OaRemoteModels.ContactSearchReq();
        req.setTenantId(UserContext.getTenantId());
        req.setKeyword(keyword);
        req.setDeptId(deptId);
        req.setOffset(offset);
        req.setLimit(pageSize);
        R<OaRemoteModels.ContactPageVO> res = authClient.searchContacts(req);
        if (res == null || !res.isSuccess() || res.getData() == null || res.getData().getRecords() == null) {
            return Collections.emptyList();
        }
        return res.getData().getRecords().stream().map(this::toEmployeeVO).toList();
    }

    public List<DirectoryDeptVO> selectDeptTree() {
        OaRemoteModels.DeptQueryReq req = new OaRemoteModels.DeptQueryReq();
        req.setTenantId(UserContext.getTenantId());
        req.setOnlyActive(true);
        R<List<OaRemoteModels.DeptDetailVO>> res = authClient.listDepts(req);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return Collections.emptyList();
        }
        return res.getData().stream().map(this::toDeptVO).toList();
    }

    public DirectoryEmployeeVO selectUserDetail(Long userId) {
        if (userId == null) {
            return null;
        }
        R<OaRemoteModels.ContactRowVO> res = authClient.getContactDetail(UserContext.getTenantId(), userId);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return null;
        }
        return toEmployeeVO(res.getData());
    }

    public DirectoryEmployeeVO selectUserDetailPlaintext(Long userId) {
        if (userId == null) {
            return null;
        }
        R<OaRemoteModels.ContactRowVO> res = authClient.getContactDetailPlaintext(UserContext.getTenantId(), userId);
        if (res == null || !res.isSuccess() || res.getData() == null) {
            return null;
        }
        return toEmployeeVO(res.getData());
    }

    private DirectoryEmployeeVO toEmployeeVO(OaRemoteModels.ContactRowVO row) {
        DirectoryEmployeeVO vo = new DirectoryEmployeeVO();
        vo.setUserId(row.getUserId());
        vo.setNickName(row.getNickName());
        vo.setUserName(row.getUserName());
        vo.setEmail(row.getEmail());
        vo.setPhonenumber(row.getPhonenumber());
        vo.setSex(row.getSex());
        vo.setAvatar(row.getAvatar());
        vo.setStatus(row.getStatus());
        vo.setRemark(row.getRemark());
        vo.setDeptId(row.getDeptId());
        vo.setDeptName(row.getDeptName());
        vo.setPostName(row.getPostNames());
        return vo;
    }

    private DirectoryDeptVO toDeptVO(OaRemoteModels.DeptDetailVO row) {
        DirectoryDeptVO vo = new DirectoryDeptVO();
        vo.setDeptId(row.getDeptId());
        vo.setParentId(row.getParentId());
        vo.setDeptName(row.getDeptName());
        vo.setOrderNum(row.getOrderNum());
        vo.setLeaderUserId(row.getLeaderUserId());
        vo.setLeaderName(row.getLeaderName());
        vo.setPhone(row.getPhone());
        vo.setEmail(row.getEmail());
        return vo;
    }
}

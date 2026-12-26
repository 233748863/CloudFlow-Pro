package com.cloudflow.oa.domain.vo;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import lombok.Data;

import java.io.Serializable;

/**
 * 企业通讯录联系方式受控明文视图对象。
 */
@Data
public class DirectoryEmployeeSensitiveVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;
    @Sensitive(type = SensitiveType.PHONE)
    private String phonenumber;
    @Sensitive(type = SensitiveType.EMAIL)
    private String email;
}

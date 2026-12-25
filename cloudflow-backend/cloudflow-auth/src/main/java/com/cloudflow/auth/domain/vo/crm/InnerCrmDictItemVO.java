package com.cloudflow.auth.domain.vo.crm;

import java.io.Serializable;
import lombok.Data;

/**
 * 供 CRM 内部调用的字典项视图。
 */
@Data
public class InnerCrmDictItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String dictValue;
    private String dictLabel;
}

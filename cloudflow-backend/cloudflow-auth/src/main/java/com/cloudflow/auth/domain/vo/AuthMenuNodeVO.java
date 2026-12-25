package com.cloudflow.auth.domain.vo;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/**
 * 前端路由菜单树强类型节点 VO
 */
@Data
public class AuthMenuNodeVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long menuId;
    private Long parentId;
    private String menuName;
    private Integer orderNum;
    private String path;
    private String component;
    private String query;
    private String menuType;
    private String visible;
    private String status;
    private String perms;
    private String icon;
    private List<AuthMenuNodeVO> children = new ArrayList<>();
}

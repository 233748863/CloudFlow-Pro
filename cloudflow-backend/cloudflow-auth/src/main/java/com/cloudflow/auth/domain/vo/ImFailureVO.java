package com.cloudflow.auth.domain.vo;

/**
 * 企业 IM 登录与绑定失败响应对象。
 */
public record ImFailureVO(int code, String msg, String reasonCode) {
}

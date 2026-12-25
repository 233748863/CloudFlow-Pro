package com.cloudflow.auth.domain.vo;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 滑块验证码校验通过令牌视图。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CaptchaCheckVO {
    @Sensitive(type = SensitiveType.NONE)
    private String passToken;
}

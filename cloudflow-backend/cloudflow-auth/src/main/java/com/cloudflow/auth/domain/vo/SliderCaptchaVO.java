package com.cloudflow.auth.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 滑块验证码生成响应视图。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SliderCaptchaVO {
    private String uuid;
    private String bgImage;
    private String sliderImage;
    private Integer y;
    private Integer sliderWidth;
    private Integer sliderHeight;
}

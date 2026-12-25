package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import com.cloudflow.auth.domain.dto.CaptchaCheckDTO;
import com.cloudflow.auth.domain.vo.CaptchaCheckVO;
import com.cloudflow.auth.domain.vo.SliderCaptchaVO;
import com.cloudflow.auth.service.CaptchaService;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.utils.IpUtils;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/captcha")
@RequiredArgsConstructor
public class CaptchaController {

    private final CaptchaService captchaService;

    @GetMapping("/slider")
    @SaIgnore
    @RateLimiter(key = "auth:captcha-slider", time = 60, count = 20, limitType = LimitType.IP, message = "验证码请求过于频繁，请稍后再试")
    public R<SliderCaptchaVO> getSliderCaptcha(HttpServletRequest request) {
        try {
            String ip = IpUtils.getIpAddr(request);
            return R.ok(captchaService.generateCaptcha(ip));
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/slider")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:captcha-slider-post", time = 60, count = 20, limitType = LimitType.IP, message = "验证码请求过于频繁，请稍后再试")
    public R<SliderCaptchaVO> generateSliderCaptcha(HttpServletRequest request) {
        return getSliderCaptcha(request);
    }

    @PostMapping("/check")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:captcha-check", time = 60, count = 30, limitType = LimitType.IP, message = "验证码校验过于频繁，请稍后再试")
    public R<CaptchaCheckVO> checkCaptcha(@RequestBody CaptchaCheckDTO dto, HttpServletRequest request) {
        try {
            String ip = IpUtils.getIpAddr(request);
            String passToken = captchaService.verifyCaptcha(dto.getUuid(), dto.getX(), ip);
            return R.ok(new CaptchaCheckVO(passToken));
        } catch (Exception e) {
            return R.fail(e.getMessage());
        }
    }
}

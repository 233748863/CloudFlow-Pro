package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.vo.SliderCaptchaVO;
import com.cloudflow.auth.utils.SliderPuzzleUtil;
import com.cloudflow.common.core.utils.IdUtils;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.redis.core.SysConfigHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class CaptchaService {

    private static final Logger log = LoggerFactory.getLogger(CaptchaService.class);

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private SysConfigHelper sysConfigHelper;

    /**
     * 滑块验证码校验开关（默认开启，仅允许测试环境按配置显式关闭用于自动化回归）。
     */
    @Value("${cloudflow.auth.captcha.enabled:true}")
    private boolean captchaEnabled = true;

    public boolean isCaptchaEnabled() {
        return captchaEnabled;
    }

    private static final int DEFAULT_TOLERANCE = 8;
    private static final int DEFAULT_TTL = 300;
    private static final int DEFAULT_DAILY_LIMIT = 100;
    private static final int DEFAULT_PASS_TOKEN_TTL = 120;

    private int getTolerance() {
        return sysConfigHelper.getGlobalInt(SysConfigKeys.CAPTCHA_TOLERANCE, DEFAULT_TOLERANCE);
    }

    private int getTtl() {
        return sysConfigHelper.getGlobalInt(SysConfigKeys.CAPTCHA_TTL, DEFAULT_TTL);
    }

    private int getDailyLimit() {
        return sysConfigHelper.getGlobalInt(SysConfigKeys.CAPTCHA_DAILY_LIMIT, DEFAULT_DAILY_LIMIT);
    }

    private int getPassTokenTtl() {
        return sysConfigHelper.getGlobalInt(SysConfigKeys.CAPTCHA_PASS_TOKEN_TTL, DEFAULT_PASS_TOKEN_TTL);
    }

    private static final String CAPTCHA_KEY = "CAPTCHA:CODE:";
    private static final String PASS_TOKEN_KEY = "CAPTCHA:PASS:";
    private static final String LIMIT_KEY = "CAPTCHA:LIMIT:";
    private static final String PASS_TOKEN_VALUE_SEPARATOR = "|";

    public SliderCaptchaVO generateCaptcha(String ip) {
        String limitKey = LIMIT_KEY + ip;
        String countStr = redisTemplate.opsForValue().get(limitKey);
        int count = countStr == null ? 0 : Integer.parseInt(countStr);
        if (count >= getDailyLimit()) {
            throw new RuntimeException("今日验证次数已达上限");
        }

        SliderPuzzleUtil.CaptchaData data = SliderPuzzleUtil.createCaptcha();
        String uuid = IdUtils.simpleUUID();

        redisTemplate.opsForValue().set(CAPTCHA_KEY + uuid, String.valueOf(data.getX()), getTtl(), TimeUnit.SECONDS);

        return SliderCaptchaVO.builder()
                .uuid(uuid)
                .bgImage(data.getBgImage())
                .sliderImage(data.getSliderImage())
                .y(data.getY())
                .sliderWidth(data.getSliderWidth())
                .sliderHeight(data.getSliderHeight())
                .build();
    }

    public String verifyCaptcha(String uuid, int x, String ip) {
        String key = CAPTCHA_KEY + uuid;
        String storedX = redisTemplate.opsForValue().get(key);

        if (storedX == null) {
            throw new RuntimeException("验证码已过期");
        }

        redisTemplate.delete(key);

        int targetX = Integer.parseInt(storedX);
        if (Math.abs(x - targetX) <= getTolerance()) {
            String passToken = IdUtils.simpleUUID();
            redisTemplate.opsForValue().set(
                PASS_TOKEN_KEY + passToken,
                buildPassTokenValue(ip),
                getPassTokenTtl(),
                TimeUnit.SECONDS
            );

            String limitKey = LIMIT_KEY + ip;
            redisTemplate.opsForValue().increment(limitKey);
            redisTemplate.expire(limitKey, 24, TimeUnit.HOURS);

            return passToken;
        }
        throw new RuntimeException("验证失败");
    }

    public boolean validatePassToken(String passToken, String ip) {
        if (!captchaEnabled) {
            return true;
        }
        if (passToken == null || passToken.isEmpty() || ip == null || ip.isEmpty()) {
            log.warn("滑块通行令牌校验失败: reason=empty_input, hasToken={}, ip={}", passToken != null && !passToken.isEmpty(), ip);
            return false;
        }
        String key = PASS_TOKEN_KEY + passToken;
        String value = redisTemplate.opsForValue().get(key);
        if (value == null) {
            log.warn("滑块通行令牌校验失败: reason=token_not_found, tokenLen={}, ip={}", passToken.length(), ip);
            return false;
        }
        String expected = buildPassTokenValue(ip);
        if (!expected.equals(value)) {
            log.warn("滑块通行令牌校验失败: reason=ip_mismatch, expected={}, actual={}", expected, value);
            return false;
        }
        redisTemplate.delete(key);
        return true;
    }

    private String buildPassTokenValue(String ip) {
        return "VALID" + PASS_TOKEN_VALUE_SEPARATOR + ip;
    }
}

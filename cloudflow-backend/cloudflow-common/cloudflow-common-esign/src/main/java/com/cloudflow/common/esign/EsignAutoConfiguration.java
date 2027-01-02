package com.cloudflow.common.esign;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 通用电子签引擎自动装配。
 */
@AutoConfiguration
public class EsignAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public PdfCoordinateEsignEngine pdfCoordinateEsignEngine() {
        return new PdfCoordinateEsignEngine();
    }

    @Bean
    @ConditionalOnMissingBean
    public EsignOtpService esignOtpService(StringRedisTemplate stringRedisTemplate) {
        return new EsignOtpService(stringRedisTemplate);
    }
}

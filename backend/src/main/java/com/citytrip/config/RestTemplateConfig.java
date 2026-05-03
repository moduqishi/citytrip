package com.citytrip.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * HTTP 客户端配置，为高德 API 创建带超时设置的 RestTemplate。
 */
@Configuration
public class RestTemplateConfig {

    /**
     * 创建调用高德 API 的 RestTemplate，并设置连接和读取超时。
     */
    @Bean(name = "amapRestTemplate")
    public RestTemplate amapRestTemplate(RestTemplateBuilder builder, AmapProperties amapProperties) {
        return builder
                .setConnectTimeout(Duration.ofMillis(Math.max(amapProperties.getConnectTimeoutMs(), 100)))
                .setReadTimeout(Duration.ofMillis(Math.max(amapProperties.getReadTimeoutMs(), 100)))
                .build();
    }
}

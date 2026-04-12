package com.citytrip;

import com.citytrip.config.AlgorithmWeightsProperties;
import com.citytrip.config.AmapProperties;
import com.citytrip.config.JwtProperties;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Spring Boot 启动入口，加载 Controller、Service、Mapper 等组件并启动旅游路线后端服务。
 */
@SpringBootApplication
@MapperScan("com.citytrip.mapper")
@EnableConfigurationProperties({JwtProperties.class, AlgorithmWeightsProperties.class, AmapProperties.class})
public class CityTripApplication {
    /**
     * 启动 Spring Boot 应用，加载配置、扫描组件并启动内嵌 Web 容器。
     */
    public static void main(String[] args) {
        SpringApplication.run(CityTripApplication.class, args);
    }
}

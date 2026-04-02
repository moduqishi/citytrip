package com.citytrip.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * 线程池配置，为路线规划这类耗时任务提供独立 Executor。
 */
@Configuration
public class ExecutorConfig {

    /**
     * 创建路线规划线程池，避免耗时规划任务阻塞 Web 请求线程。
     */
    @Bean("itineraryPlanningExecutor")
    public Executor itineraryPlanningExecutor() {
        return Executors.newFixedThreadPool(2);
    }

}

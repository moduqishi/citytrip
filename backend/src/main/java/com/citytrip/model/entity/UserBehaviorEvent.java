package com.citytrip.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * user_behavior_event 表实体，记录请求来源、行程/POI 关联、耗时和客户端信息；字段映射依赖 MyBatis 驼峰配置。
 */
@Data
@TableName("user_behavior_event")
public class UserBehaviorEvent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String sessionId;
    private String requestId;
    private String eventType;
    private String eventSource;
    private Long itineraryId;
    private Long poiId;
    private String optionKey;
    private BigDecimal interactionWeight;
    private Integer successFlag;
    private Integer costMs;
    private String requestUri;
    private String httpMethod;
    private String clientIp;
    private String userAgent;
    private String referer;
    private String extraJson;
    private LocalDateTime eventTime;
}

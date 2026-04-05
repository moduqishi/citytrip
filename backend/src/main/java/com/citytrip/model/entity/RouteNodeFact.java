package com.citytrip.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * route_node_fact 表实体，记录行程节点顺序、到达离开时间、费用和推荐理由；字段映射依赖 MyBatis 驼峰配置。
 */
@Data
@TableName("route_node_fact")
public class RouteNodeFact {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long planFactId;
    private Long itineraryId;
    private Long userId;
    private String optionKey;
    private String routeSignature;
    private Integer stepOrder;
    private Long poiId;
    private String poiName;
    private String category;
    private String district;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer stayDuration;
    private Integer travelTime;
    private BigDecimal nodeCost;
    private String sysReason;
    private String operatingStatus;
    private String statusNote;
    private LocalDateTime createTime;
}

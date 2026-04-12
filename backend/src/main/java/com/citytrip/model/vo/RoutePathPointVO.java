package com.citytrip.model.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * RoutePathPointVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 latitude、longitude。
 */
@Data
public class RoutePathPointVO {
    private BigDecimal latitude;
    private BigDecimal longitude;
}

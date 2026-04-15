package com.citytrip.service.geo;

import java.math.BigDecimal;

/**
 * 地图轨迹坐标点，封装经纬度并提供有效性校验。
 */
public record GeoPoint(BigDecimal latitude, BigDecimal longitude) {

    /**
     * 校验经纬度是否落在合法范围内，避免前端地图绘制异常点。
     */
    public boolean valid() {
        if (latitude == null || longitude == null) {
            return false;
        }
        double lat = latitude.doubleValue();
        double lng = longitude.doubleValue();
        return Math.abs(lat) <= 90D && Math.abs(lng) <= 180D;
    }
}


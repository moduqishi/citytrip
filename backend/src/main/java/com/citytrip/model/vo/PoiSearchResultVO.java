package com.citytrip.model.vo;

import java.math.BigDecimal;

/**
 * PoiSearchResultVO 返回对象，封装后端返回给前端页面展示的数据。
 */
public record PoiSearchResultVO(
        String name,
        String address,
        String category,
        BigDecimal latitude,
        BigDecimal longitude,
        String cityName,
        String cityCode,
        String source
) {
}

package com.citytrip.model.query;

import lombok.Data;

/**
 * 用户 POI 偏好统计查询结果，承载按用户和 POI 聚合后的互动次数、权重和最近行为时间。
 */
@Data
public class UserPoiPreferenceStat {
    private Long userId;
    private Long poiId;
    private Double preferenceScore;
}

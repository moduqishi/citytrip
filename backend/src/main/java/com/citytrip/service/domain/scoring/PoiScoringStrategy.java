package com.citytrip.service.domain.scoring;

import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;

/**
 * POI 评分接口，定义单个 POI 在当前规划请求下的分值和分项解释。
 */
public interface PoiScoringStrategy {
    /**
     * 根据 request、poi 计算 POI 或路线评分，供候选排序使用。
     */
    ScoreBreakdown score(GenerateReqDTO request, Poi poi);
}

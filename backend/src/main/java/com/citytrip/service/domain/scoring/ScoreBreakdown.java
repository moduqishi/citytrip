package com.citytrip.service.domain.scoring;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * POI 分项评分结果，记录总分以及预算、天气、步行、同伴等组件分。
 */
public record ScoreBreakdown(double total, Map<String, Double> components) {

    public ScoreBreakdown {
        components = components == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(components));
    }

    /**
     * 按组件名读取分项分值，缺失组件按 0 分处理。
     */
    public double component(String name) {
        return components.getOrDefault(name, 0D);
    }
}

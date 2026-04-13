package com.citytrip.service.domain.scoring;

import com.citytrip.config.AlgorithmWeightsProperties;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 天气适配评分策略，根据雨天、室内外等标签判断 POI 是否适合当前天气。
 */
@Component
public class WeatherScoringStrategy implements PoiScoringStrategy {

    private final AlgorithmWeightProvider weightProvider;

    /**
     * 接收 weightProvider 权重依赖，后续按规划请求计算 POI 分项得分。
     */
    @Autowired
    public WeatherScoringStrategy(AlgorithmWeightProvider weightProvider) {
        this.weightProvider = weightProvider == null
                ? new DynamicAlgorithmWeightProvider(new AlgorithmWeightsProperties())
                : weightProvider;
    }

    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    public WeatherScoringStrategy() {
        this(null);
    }

    /**
     * 根据 request、poi 计算 POI 或路线评分，供候选排序使用。
     */
    @Override
    public ScoreBreakdown score(GenerateReqDTO request, Poi poi) {
        if (poi != null
                && request != null
                && Boolean.TRUE.equals(request.getIsRainy())
                && (Integer.valueOf(1).equals(poi.getIndoor()) || Integer.valueOf(1).equals(poi.getRainFriendly()))) {
            double score = weightProvider.current().rainFriendlyScore();
            return new ScoreBreakdown(score, Map.of("rain", score));
        }
        return new ScoreBreakdown(0D, Map.of());
    }

    /**
     * 判断 req、poi 是否满足当前业务匹配条件。
     */
    public boolean matchesWeatherConstraint(GenerateReqDTO req, Poi poi) {
        return req == null
                || !Boolean.TRUE.equals(req.getIsRainy())
                || (poi != null && (Integer.valueOf(1).equals(poi.getIndoor()) || Integer.valueOf(1).equals(poi.getRainFriendly())));
    }
}

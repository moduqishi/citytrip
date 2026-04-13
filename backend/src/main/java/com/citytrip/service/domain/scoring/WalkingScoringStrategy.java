package com.citytrip.service.domain.scoring;

import com.citytrip.config.AlgorithmWeightsProperties;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;

/**
 * 步行强度评分策略，根据用户可接受步行程度和 POI 推荐步行等级计算匹配分。
 */
@Component
public class WalkingScoringStrategy implements PoiScoringStrategy {

    private final AlgorithmWeightProvider weightProvider;

    /**
     * 接收 weightProvider 权重依赖，后续按规划请求计算 POI 分项得分。
     */
    @Autowired
    public WalkingScoringStrategy(AlgorithmWeightProvider weightProvider) {
        this.weightProvider = weightProvider == null
                ? new DynamicAlgorithmWeightProvider(new AlgorithmWeightsProperties())
                : weightProvider;
    }

    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    public WalkingScoringStrategy() {
        this(null);
    }

    /**
     * 根据 request、poi 计算 POI 或路线评分，供候选排序使用。
     */
    @Override
    public ScoreBreakdown score(GenerateReqDTO request, Poi poi) {
        if (poi != null && walkingRank(request == null ? null : request.getWalkingLevel()) >= walkingRank(poi.getWalkingLevel())) {
            double score = weightProvider.current().walkingFitScore();
            return new ScoreBreakdown(score, Map.of("walking", score));
        }
        return new ScoreBreakdown(0D, Map.of());
    }

    /**
     * 判断 req、poi 是否满足当前业务匹配条件。
     */
    public boolean matchesWalkingConstraint(GenerateReqDTO req, Poi poi) {
        return poi == null || walkingRank(req == null ? null : req.getWalkingLevel()) >= walkingRank(poi.getWalkingLevel()) - 1;
    }

    /**
     * 把步行强度文案转换为等级数字，用于比较用户偏好和 POI 推荐步行量。
     */
    public int walkingRank(String value) {
        if (!StringUtils.hasText(value)) {
            return 2;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("\u4f4e") || normalized.contains("low") || normalized.contains("light")) {
            return 1;
        }
        if (normalized.contains("\u9ad8") || normalized.contains("high") || normalized.contains("heavy")) {
            return 3;
        }
        return 2;
    }
}

package com.citytrip.service.domain.scoring;

import com.citytrip.config.AlgorithmWeightsProperties;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.Poi;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * 预算评分策略，根据用户预算和 POI 参考价格计算预算匹配分。
 */
@Component
public class BudgetScoringStrategy implements PoiScoringStrategy {

    private final AlgorithmWeightProvider weightProvider;

    /**
     * 接收 weightProvider 权重依赖，后续按规划请求计算 POI 分项得分。
     */
    @Autowired
    public BudgetScoringStrategy(AlgorithmWeightProvider weightProvider) {
        this.weightProvider = weightProvider == null
                ? new DynamicAlgorithmWeightProvider(new AlgorithmWeightsProperties())
                : weightProvider;
    }

    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    public BudgetScoringStrategy() {
        this(null);
    }

    /**
     * 根据 request、poi 计算 POI 或路线评分，供候选排序使用。
     */
    @Override
    public ScoreBreakdown score(GenerateReqDTO request, Poi poi) {
        double score = resolveBudgetScore(request, poi);
        return score == 0D
                ? new ScoreBreakdown(0D, Map.of())
                : new ScoreBreakdown(score, Map.of("budget", score));
    }

    /**
     * 根据 normalized、poi 推导业务值，缺失时使用系统默认规则兜底。
     */
    public double resolveBudgetScore(GenerateReqDTO normalized, Poi poi) {
        if (normalized == null || poi == null || !StringUtils.hasText(normalized.getBudgetLevel()) || poi.getAvgCost() == null) {
            return 0D;
        }
        AlgorithmWeightsSnapshot weights = weightProvider.current();
        double cost = poi.getAvgCost().doubleValue();
        String budget = normalized.getBudgetLevel();
        if (budget.contains("\u4f4e") || budget.equalsIgnoreCase("low")) {
            if (cost <= 20) {
                return weights.lowBudgetCheapScore();
            }
            if (cost > 100) {
                return -weights.lowBudgetExpensivePenalty();
            }
            if (cost > 50) {
                return -weights.lowBudgetMediumPenalty();
            }
        } else if (budget.contains("\u4e2d") || budget.equalsIgnoreCase("medium")) {
            if (cost > 300) {
                return -weights.mediumBudgetVeryExpensivePenalty();
            }
            if (cost > 150) {
                return -weights.mediumBudgetExpensivePenalty();
            }
        } else if (budget.contains("\u9ad8") || budget.equalsIgnoreCase("high")) {
            if (cost >= 100) {
                return weights.highBudgetPremiumScore();
            }
        }
        return 0D;
    }
}

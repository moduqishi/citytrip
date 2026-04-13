package com.citytrip.service.domain.scoring;

import com.citytrip.config.AlgorithmWeightsProperties;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 运行期算法权重提供器，支持后台调整权重并影响后续规划。
 */
@Component
public class DynamicAlgorithmWeightProvider implements AlgorithmWeightProvider {

    private final AlgorithmWeightsSnapshot defaults;
    private final AtomicReference<AlgorithmWeightsSnapshot> current;

    /**
     * 接收 properties 权重依赖，后续按规划请求计算 POI 分项得分。
     */
    public DynamicAlgorithmWeightProvider(AlgorithmWeightsProperties properties) {
        this.defaults = AlgorithmWeightsSnapshot.fromProperties(properties);
        this.current = new AtomicReference<>(defaults);
    }

    /**
     * 返回当前运行期权重快照，供后续 POI 评分使用。
     */
    @Override
    public AlgorithmWeightsSnapshot current() {
        return current.get();
    }

    /**
     * 根据 snapshot 更新已有业务记录，并返回最新状态。
     */
    public void update(AlgorithmWeightsSnapshot snapshot) {
        current.set(Objects.requireNonNull(snapshot, "snapshot"));
    }

    /**
     * 把运行期权重恢复为配置文件中的默认值。
     */
    public void resetToDefaults() {
        current.set(defaults);
    }
}

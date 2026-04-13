package com.citytrip.service.domain.scoring;

/**
 * 算法权重提供接口，使评分组件读取当前生效的权重快照。
 */
public interface AlgorithmWeightProvider {
    /**
     * 返回当前生效的算法权重快照，供评分策略读取。
     */
    AlgorithmWeightsSnapshot current();
}

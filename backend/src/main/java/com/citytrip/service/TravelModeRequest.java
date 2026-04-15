package com.citytrip.service;

import com.citytrip.common.BadRequestException;
import org.springframework.util.StringUtils;

import java.util.Arrays;

/**
 * 用户选择的出行方式枚举，前端传 code 后转换为步行、骑行、公交、打车或自动模式。
 */
public enum TravelModeRequest {
    AUTO("auto", null),
    WALK("walk", "\u6B65\u884C"),
    BIKE("bike", "\u9A91\u884C"),
    TRANSIT("transit", "\u516C\u4EA4+\u6B65\u884C"),
    TAXI("taxi", "\u6253\u8F66");

    private final String code;
    private final String label;

    /**
     * 接收 code 和 label，定义前端可选的出行方式及其展示文案。
     */
    TravelModeRequest(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 返回枚举对应的前端传参 code，例如 walk、bike、transit 或 taxi。
     */
    public String code() {
        return code;
    }

    /**
     * 返回出行方式的中文展示名称，写入行程节点给前端展示。
     */
    public String label() {
        return label;
    }

    /**
     * 根据 当前对象状态 判断当前业务条件是否成立。
     */
    public boolean isAuto() {
        return this == AUTO;
    }

    /**
     * 把前端传入的交通方式 code 转换为枚举，空值或非法值回落为 AUTO。
     */
    public static TravelModeRequest fromCode(String raw) {
        if (!StringUtils.hasText(raw)) {
            return AUTO;
        }
        return Arrays.stream(values())
                .filter(item -> item.code.equalsIgnoreCase(raw.trim()))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Unsupported travel mode: " + raw));
    }
}

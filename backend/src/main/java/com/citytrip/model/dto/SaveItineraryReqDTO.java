package com.citytrip.model.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 接收前端保存社区公开行程或复制行程请求，包含来源行程 ID 和展示元数据。
 */
@Data
public class SaveItineraryReqDTO {
    @NotNull(message = "sourceItineraryId must not be null")
    private Long sourceItineraryId;
    @Size(max = 64, message = "selectedOptionKey must be at most 64 characters")
    private String selectedOptionKey;
    @Size(max = 80, message = "title must be at most 80 characters")
    private String title;
}

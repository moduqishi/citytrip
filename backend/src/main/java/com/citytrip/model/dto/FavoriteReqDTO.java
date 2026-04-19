package com.citytrip.model.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 接收前端收藏行程时可选的标题、封面、主题和备注，用于覆盖收藏展示信息。
 */
@Data
public class FavoriteReqDTO {
    @Size(max = 64, message = "selectedOptionKey must be at most 64 characters")
    private String selectedOptionKey;
    @Size(max = 80, message = "title must be at most 80 characters")
    private String title;
}

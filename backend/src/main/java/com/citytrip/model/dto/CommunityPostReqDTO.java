package com.citytrip.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 接收前端社区帖子发布或编辑表单，包含标题、内容和关联行程信息。
 */
@Data
public class CommunityPostReqDTO {

    /** 关联行程ID（可选，纯文字帖不留） */
    private Long itineraryId;

    @NotBlank(message = "帖子标题不能为空")
    @Size(min = 2, max = 100, message = "帖子标题需在 2 到 100 字之间")
    private String title;

    @NotBlank(message = "帖子内容不能为空")
    @Size(min = 1, max = 5000, message = "帖子内容需在 1 到 5000 字之间")
    private String content;
}

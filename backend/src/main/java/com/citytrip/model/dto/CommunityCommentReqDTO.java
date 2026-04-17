package com.citytrip.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 接收前端社区评论表单，主要包含评论内容 content，提交后写入 community_comment 表。
 */
@Data
public class CommunityCommentReqDTO {
    private Long parentId;
    @NotBlank(message = "comment content must not be blank")
    @Size(max = 1000, message = "comment content must be at most 1000 characters")
    private String content;
}

package com.citytrip.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * community_comment 表实体，记录公开行程评论内容、作者、置顶状态和删除状态。
 */
@Data
@TableName("community_comment")
public class CommunityComment {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long itineraryId;
    private Long userId;
    private Long parentId;
    private String content;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

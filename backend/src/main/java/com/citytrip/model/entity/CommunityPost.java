package com.citytrip.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * community_post 表实体，记录用户发布的社区帖子、关联行程、置顶状态和软删除状态。
 */
@Data
@TableName("community_post")
public class CommunityPost {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String title;

    private String content;

    /** 关联的行程ID，可为空（纯文字帖不需要关联行程） */
    private Long itineraryId;

    private Integer viewCount;

    private Integer likeCount;

    /** 逻辑删除：0-正常  1-已删除 */
    private Integer isDeleted;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

package com.citytrip.model.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * CommunityPostVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 id、userId、authorNickname、title、content、itineraryId、viewCount、likeCount 等。
 */
@Data
public class CommunityPostVO {
    private Long id;
    private Long userId;
    private String authorNickname;
    private String title;
    private String content;
    private Long itineraryId;
    private Integer viewCount;
    private Integer likeCount;
    private Boolean mine;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

package com.citytrip.model.vo;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * CommunityCommentVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 id、itineraryId、parentId、userId、content、authorLabel、createTime、mine 等。
 */
@Data
public class CommunityCommentVO {
    private Long id;
    private Long itineraryId;
    private Long parentId;
    private Long userId;
    private String content;
    private String authorLabel;
    private LocalDateTime createTime;
    private Boolean mine;
    private Boolean pinned;
    private Boolean canPin;
    private List<CommunityCommentVO> replies = Collections.emptyList();
}

package com.citytrip.model.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * CommunityItineraryVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 id、title、cityName、tripDate、coverImageUrl、totalDuration、totalCost、nodeCount 等。
 */
@Data
public class CommunityItineraryVO {
    private Long id;
    private String title;
    private String cityName;
    private String tripDate;
    private String coverImageUrl;
    private Integer totalDuration;
    private BigDecimal totalCost;
    private Integer nodeCount;
    private String authorLabel;
    private String shareNote;
    private String routeSummary;
    private List<String> themes = Collections.emptyList();
    private List<String> highlights = Collections.emptyList();
    private Long likeCount;
    private Boolean liked;
    private Long commentCount;
    private Boolean globalPinned;
    private LocalDateTime globalPinnedAt;
    private LocalDateTime updatedAt;
}

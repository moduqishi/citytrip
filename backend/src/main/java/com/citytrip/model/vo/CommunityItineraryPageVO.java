package com.citytrip.model.vo;

import lombok.Data;

import java.util.Collections;
import java.util.List;

/**
 * CommunityItineraryPageVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 page、size、sort、total、pinnedRecords、records。
 */
@Data
public class CommunityItineraryPageVO {
    private Integer page;
    private Integer size;
    private String sort;
    private Long total;
    private List<CommunityItineraryVO> pinnedRecords = Collections.emptyList();
    private List<CommunityItineraryVO> records = Collections.emptyList();
}

package com.citytrip.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.PoiSearchResultVO;

import java.time.LocalDate;
import java.util.List;

/**
 * POI 查询服务接口，定义景点列表和高德实时搜索入口。
 */
public interface PoiService extends IService<Poi> {
    /**
     * 接收 POI 列表和游玩日期，批量补齐营业状态、状态说明和是否可访问。
     */
    List<Poi> enrichOperatingStatus(List<Poi> pois, LocalDate tripDate);

    /**
     * 接收关键词和城市，调用高德 Place 搜索并转换成 PoiSearchResultVO。
     */
    List<PoiSearchResultVO> searchLive(String keyword, String city, int limit);
}

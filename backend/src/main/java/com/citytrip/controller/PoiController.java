package com.citytrip.controller;

import com.citytrip.model.entity.Poi;
import com.citytrip.model.vo.PoiSearchResultVO;
import com.citytrip.service.PoiService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 景点查询接口，接收 POI 列表和关键词搜索请求，返回带营业状态的景点数据。
 */
@RestController
@RequestMapping("/api/pois")
public class PoiController {

    private final PoiService poiService;

    /**
     * 接收 poiService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public PoiController(PoiService poiService) {
        this.poiService = poiService;
    }

    /**
     * 接收列表筛选参数，调用对应服务查询数据并返回给前端。
     */
    @GetMapping
    public List<Poi> list(@RequestParam(value = "tripDate", required = false) String tripDate) {
        List<Poi> pois = poiService.list();
        poiService.enrichOperatingStatus(pois, parseTripDate(tripDate));
        return pois;
    }

    /**
     * 接收关键词、城市和 limit 参数，调用高德或本地搜索返回地点列表。
     */
    @GetMapping({"/search", "/search-results"})
    public List<PoiSearchResultVO> search(@RequestParam("keyword") String keyword,
                                          @RequestParam(value = "city", required = false) String city,
                                          @RequestParam(value = "limit", required = false, defaultValue = "8") int limit) {
        return poiService.searchLive(keyword, city, limit);
    }

    /**
     * 把前端 yyyy-MM-dd 日期字符串解析为 LocalDate，失败时返回 null 让服务层使用默认日期。
     */
    private LocalDate parseTripDate(String tripDate) {
        if (tripDate == null || tripDate.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(tripDate);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}

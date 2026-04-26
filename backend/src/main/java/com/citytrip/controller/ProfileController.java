package com.citytrip.controller;

import com.citytrip.annotation.LoginRequired;
import com.citytrip.common.BaseContext;
import com.citytrip.model.vo.ItinerarySummaryVO;
import com.citytrip.service.ItineraryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 个人中心接口，按当前登录用户查询个人行程摘要列表。
 */
@RestController
@RequestMapping("/api/user")
public class ProfileController {

    private final ItineraryService itineraryService;

    /**
     * 接收 itineraryService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public ProfileController(ItineraryService itineraryService) {
        this.itineraryService = itineraryService;
    }

    /**
     * 读取当前登录用户 ID，返回个人中心行程摘要列表。
     */
    @LoginRequired
    @GetMapping("/itineraries")
    public List<ItinerarySummaryVO> listUserItineraries(
            @RequestParam(value = "type", defaultValue = "generated") String type,
            @RequestParam(value = "limit", required = false) Integer limit) {
        return itineraryService.listProfileItineraries(BaseContext.getCurrentUserId(), type, limit);
    }
}

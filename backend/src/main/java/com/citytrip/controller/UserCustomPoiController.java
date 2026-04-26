package com.citytrip.controller;

import com.citytrip.annotation.LoginRequired;
import com.citytrip.common.BaseContext;
import com.citytrip.model.entity.UserCustomPoi;
import com.citytrip.service.application.itinerary.UserCustomPoiRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户自定义 POI 接口，查询当前用户保存的自定义出发点或必去点。
 */
@RestController
@RequestMapping("/api/custom-pois")
public class UserCustomPoiController {

    private final UserCustomPoiRepository userCustomPoiRepository;

    /**
     * 接收 userCustomPoiRepository 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public UserCustomPoiController(UserCustomPoiRepository userCustomPoiRepository) {
        this.userCustomPoiRepository = userCustomPoiRepository;
    }

    /**
     * 接收列表筛选参数，调用对应服务查询数据并返回给前端。
     */
    @LoginRequired
    @GetMapping
    public List<UserCustomPoi> list() {
        return userCustomPoiRepository.listOwned(BaseContext.getCurrentUserId());
    }
}

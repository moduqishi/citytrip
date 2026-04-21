package com.citytrip.service.application.itinerary;

import com.citytrip.assembler.ItinerarySummaryAssembler;
import com.citytrip.common.BadRequestException;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.vo.ItinerarySummaryVO;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.persistence.itinerary.SavedItineraryCodec;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 行程查询应用服务，从保存仓库读取当前用户行程并转换为详情或摘要 VO。
 */
@Service
public class ItineraryQueryService {

    private final SavedItineraryRepository savedItineraryRepository;
    private final SavedItineraryCodec savedItineraryCodec;
    private final ItinerarySummaryAssembler itinerarySummaryAssembler;

    /**
     * 接收 savedItineraryRepository、savedItineraryCodec、itinerarySummaryAssembler 应用服务依赖，后续用来读取行程、写入状态并组装返回对象。
     */
    public ItineraryQueryService(SavedItineraryRepository savedItineraryRepository,
                                 SavedItineraryCodec savedItineraryCodec,
                                 ItinerarySummaryAssembler itinerarySummaryAssembler) {
        this.savedItineraryRepository = savedItineraryRepository;
        this.savedItineraryCodec = savedItineraryCodec;
        this.itinerarySummaryAssembler = itinerarySummaryAssembler;
    }

    /**
     * 根据 userId 读取业务数据，返回给调用方继续组装页面结果。
     */
    public ItineraryVO getLatest(Long userId) {
        SavedItinerary entity = savedItineraryRepository.findLatestOwned(userId);
        return entity == null ? null : savedItineraryCodec.deserialize(entity);
    }

    /**
     * 根据 userId、itineraryId 读取业务数据，返回给调用方继续组装页面结果。
     */
    public ItineraryVO get(Long userId, Long itineraryId) {
        return savedItineraryCodec.deserialize(savedItineraryRepository.requireOwned(userId, itineraryId));
    }

    /**
     * 根据 userId、favoriteOnly、limit 查询列表数据，并按业务需要排序或分页。
     */
    public List<ItinerarySummaryVO> list(Long userId, boolean favoriteOnly, Integer limit) {
        List<SavedItinerary> entities = savedItineraryRepository.listOwned(userId, favoriteOnly, limit);
        List<ItinerarySummaryVO> result = new ArrayList<>(entities.size());
        for (SavedItinerary entity : entities) {
            result.add(toSummary(entity));
        }
        return result;
    }

    /**
     * 根据 userId、type、limit 查询列表数据，并按业务需要排序或分页。
     */
    public List<ItinerarySummaryVO> listProfile(Long userId, String type, Integer limit) {
        String normalizedType = type == null ? "generated" : type.trim().toLowerCase();
        return switch (normalizedType) {
            case "generated" -> list(userId, false, limit);
            case "saved", "favorite", "favorited" -> list(userId, true, limit);
            default -> throw new BadRequestException("不支持的行程类型，只允许 generated 或 saved");
        };
    }

    /**
     * 把 entity 转换成 Controller 或前端需要的返回对象。
     */
    private ItinerarySummaryVO toSummary(SavedItinerary entity) {
        try {
            GenerateReqDTO req = savedItineraryCodec.readRequest(entity);
            ItineraryVO itinerary = savedItineraryCodec.readItinerary(entity);
            return itinerarySummaryAssembler.toSummary(entity, req, itinerary);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("Failed to deserialize itinerary summary", ex);
        }
    }
}

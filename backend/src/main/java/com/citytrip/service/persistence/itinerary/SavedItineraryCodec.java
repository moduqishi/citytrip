package com.citytrip.service.persistence.itinerary;

import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.vo.ItineraryNodeVO;
import com.citytrip.model.vo.ItineraryOptionVO;
import com.citytrip.model.vo.ItineraryVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 行程 JSON 编解码器，负责把数据库中的 itinerary_json 转回 ItineraryVO 并补齐元数据。
 */
@Component
public class SavedItineraryCodec {

    private final ObjectMapper objectMapper;

    /**
     * 接收 objectMapper 持久化依赖，后续用于行程 JSON 编解码或 saved_itinerary 表访问。
     */
    public SavedItineraryCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 把 saved_itinerary.itinerary_json 反序列化为 ItineraryVO，并补齐数据库实体元数据。
     */
    public ItineraryVO deserialize(SavedItinerary entity) {
        try {
            ItineraryVO itinerary = normalizeNodeKeys(readItinerary(entity));
            GenerateReqDTO req = readRequest(entity);
            itinerary.setId(entity.getId());
            itinerary.setCustomTitle(entity.getCustomTitle());
            itinerary.setShareNote(entity.getShareNote());
            itinerary.setOriginalReq(req);
            itinerary.setFavorited(entity.getFavorited() != null && entity.getFavorited() == 1);
            itinerary.setFavoriteTime(entity.getFavoriteTime());
            itinerary.setIsPublic(entity.getIsPublic() != null && entity.getIsPublic() == 1);
            itinerary.setLastSavedAt(entity.getUpdateTime());
            return itinerary;
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("反序列化行程失败", ex);
        }
    }

    /**
     * 从 SavedItinerary 的 request_json 读取原始规划请求，供复制和重算使用。
     */
    public GenerateReqDTO readRequest(SavedItinerary entity) throws JsonProcessingException {
        return objectMapper.readValue(entity.getRequestJson(), GenerateReqDTO.class);
    }

    /**
     * 把 request_json 字符串反序列化为 GenerateReqDTO。
     */
    public GenerateReqDTO readRequestJson(String json) throws JsonProcessingException {
        return objectMapper.readValue(json, GenerateReqDTO.class);
    }

    /**
     * 从 SavedItinerary 的 itinerary_json 读取完整行程详情。
     */
    public ItineraryVO readItinerary(SavedItinerary entity) throws JsonProcessingException {
        return normalizeNodeKeys(objectMapper.readValue(entity.getItineraryJson(), ItineraryVO.class));
    }

    /**
     * 把 itinerary_json 字符串反序列化为 ItineraryVO。
     */
    public ItineraryVO readItineraryJson(String json) throws JsonProcessingException {
        return normalizeNodeKeys(objectMapper.readValue(json, ItineraryVO.class));
    }

    /**
     * 把 ItineraryVO 序列化为 JSON 字符串保存到数据库。
     */
    public String writeJson(Object value) {
        try {
            if (value instanceof ItineraryVO itinerary) {
                return objectMapper.writeValueAsString(normalizeNodeKeys(itinerary));
            }
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("序列化行程失败", ex);
        }
    }

    /**
     * 根据行程节点和关键元数据生成稳定签名，用于判断行程内容是否变化。
     */
    public String signature(ItineraryVO itinerary) {
        if (itinerary.getNodes() == null || itinerary.getNodes().isEmpty()) {
            return "";
        }
        return itinerary.getNodes().stream()
                .map(ItineraryNodeVO::getPoiId)
                .map(String::valueOf)
                .reduce((left, right) -> left + "-" + right)
                .orElse("");
    }

    /**
     * 根据前端选中的 optionKey 切换当前展示路线，并同步节点列表。
     */
    public ItineraryVO selectOptionInPlace(ItineraryVO itinerary, String selectedOptionKey) {
        if (itinerary == null) {
            return null;
        }
        normalizeNodeKeys(itinerary);
        if (itinerary.getOptions() == null || itinerary.getOptions().isEmpty()) {
            itinerary.setSelectedOptionKey(null);
            return itinerary;
        }

        ItineraryOptionVO selected = itinerary.getOptions().stream()
                .filter(option -> Objects.equals(option.getOptionKey(), selectedOptionKey))
                .findFirst()
                .orElse(itinerary.getOptions().get(0));

        itinerary.setSelectedOptionKey(selected.getOptionKey());
        itinerary.setNodes(selected.getNodes());
        itinerary.setTotalDuration(selected.getTotalDuration());
        itinerary.setTotalCost(selected.getTotalCost());
        itinerary.setRecommendReason(selected.getRecommendReason());
        itinerary.setRecommendationSource(selected.getRecommendationSource());
        itinerary.setAiDecorated(selected.getAiDecorated());
        itinerary.setAlerts(selected.getAlerts());
        return normalizeNodeKeys(itinerary);
    }

    /**
     * 把数据库实体中的 ID、公开、收藏和展示字段写回 ItineraryVO。
     */
    public ItineraryVO applyEntityMetadata(ItineraryVO itinerary, SavedItinerary entity) {
        if (itinerary == null || entity == null) {
            return itinerary;
        }
        normalizeNodeKeys(itinerary);
        itinerary.setId(entity.getId());
        itinerary.setCustomTitle(entity.getCustomTitle());
        itinerary.setShareNote(entity.getShareNote());
        itinerary.setFavorited(entity.getFavorited() != null && entity.getFavorited() == 1);
        itinerary.setFavoriteTime(entity.getFavoriteTime());
        itinerary.setIsPublic(entity.getIsPublic() != null && entity.getIsPublic() == 1);
        itinerary.setLastSavedAt(entity.getUpdateTime() == null ? LocalDateTime.now() : entity.getUpdateTime());
        return itinerary;
    }

    /**
     * 规范化 itinerary，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private ItineraryVO normalizeNodeKeys(ItineraryVO itinerary) {
        if (itinerary == null) {
            return null;
        }
        normalizeNodeKeys(itinerary.getNodes());

        return itinerary;
    }

    /**
     * 规范化 nodes，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private void normalizeNodeKeys(List<ItineraryNodeVO> nodes) {
        if (nodes == null) {
            return;
        }
        for (int i = 0; i < nodes.size(); i++) {
            ItineraryNodeVO node = nodes.get(i);
            if (node == null || hasText(node.getNodeKey())) {
                continue;
            }
            int dayNo = node.getDayNo() == null ? 0 : node.getDayNo();
            int stepOrder = node.getStepOrder() == null ? (i + 1) : node.getStepOrder();
            String poiPart = node.getPoiId() == null ? "x" : String.valueOf(node.getPoiId());
            node.setNodeKey("node-" + dayNo + "-" + stepOrder + "-" + poiPart);
        }
    }

    /**
     * 根据 value 判断目标数据是否具备所需状态或字段。
     */
    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}

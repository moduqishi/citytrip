package com.citytrip.service.application.itinerary;

import com.citytrip.common.BadRequestException;
import com.citytrip.model.dto.FavoriteReqDTO;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.dto.PublicStatusReqDTO;
import com.citytrip.model.dto.SaveItineraryReqDTO;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.persistence.itinerary.SavedItineraryCodec;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * 行程写操作服务，处理收藏、取消收藏、保存社区行程和公开状态更新。
 */
@Service
public class SavedItineraryCommandService {

    private final SavedItineraryRepository savedItineraryRepository;
    private final SavedItineraryCodec savedItineraryCodec;

    /**
     * 接收 savedItineraryRepository、savedItineraryCodec 应用服务依赖，后续用来读取行程、写入状态并组装返回对象。
     */
    public SavedItineraryCommandService(SavedItineraryRepository savedItineraryRepository,
                                        SavedItineraryCodec savedItineraryCodec) {
        this.savedItineraryRepository = savedItineraryRepository;
        this.savedItineraryCodec = savedItineraryCodec;
    }

    /**
     * 保存 userId、itineraryId、req、itinerary 对应的业务数据，并返回持久化后的结果。
     */
    @Transactional
    public ItineraryVO save(Long userId, Long itineraryId, GenerateReqDTO req, ItineraryVO itinerary) {
        if (itinerary == null) {
            return null;
        }
        itinerary.setOriginalReq(req);
        if (userId == null) {
            return itinerary;
        }

        SavedItinerary entity = savedItineraryRepository.findOwnedForUpdate(userId, itineraryId);
        if (entity == null) {
            entity = new SavedItinerary();
            entity.setUserId(userId);
            entity.setFavorited(0);
            entity.setIsPublic(0);
            entity.setIsDeleted(0);
            entity.setIsGlobalPinned(0);
        }

        preserveStoredMetadata(entity, itinerary);
        applyRequestAndItinerary(entity, req, itinerary);
        savedItineraryRepository.saveOrUpdate(entity);
        return savedItineraryCodec.applyEntityMetadata(itinerary, entity);
    }

    /**
     * 根据 userId、itineraryId、req 把行程标记为收藏并保存展示元数据。
     */
    @Transactional
    public ItineraryVO favorite(Long userId, Long itineraryId, FavoriteReqDTO req) {
        SavedItinerary entity = savedItineraryRepository.requireOwnedForUpdate(userId, itineraryId);
        ItineraryVO itinerary = savedItineraryCodec.deserialize(entity);
        ItineraryVO selected = savedItineraryCodec.selectOptionInPlace(
                itinerary,
                req == null ? null : req.getSelectedOptionKey()
        );

        String customTitle = normalizeTitle(req == null ? null : req.getTitle());
        selected.setCustomTitle(customTitle);
        entity.setCustomTitle(customTitle);
        entity.setFavorited(1);
        entity.setFavoriteTime(LocalDateTime.now());

        applyItineraryOnly(entity, selected);
        savedItineraryRepository.saveOrUpdate(entity);
        return savedItineraryCodec.applyEntityMetadata(selected, entity);
    }

    /**
     * 保存 userId、req 对应的业务数据，并返回持久化后的结果。
     */
    @Transactional
    public ItineraryVO saveFromPublic(Long userId, SaveItineraryReqDTO req) {
        if (userId == null) {
            throw new BadRequestException("Please login before saving a community route");
        }
        if (req == null || req.getSourceItineraryId() == null) {
            throw new BadRequestException("sourceItineraryId is required");
        }

        SavedItinerary source = savedItineraryRepository.requirePublic(req.getSourceItineraryId());
        GenerateReqDTO sourceRequest;
        ItineraryVO sourceItinerary;
        try {
            sourceRequest = savedItineraryCodec.readRequest(source);
            sourceItinerary = savedItineraryCodec.readItinerary(source);
        } catch (JsonProcessingException ex) {
            throw new BadRequestException("The community route is corrupted and cannot be saved right now");
        }

        String selectedOptionKey = StringUtils.hasText(req.getSelectedOptionKey())
                ? req.getSelectedOptionKey().trim()
                : sourceItinerary.getSelectedOptionKey();

        ItineraryVO selected = savedItineraryCodec.selectOptionInPlace(sourceItinerary, selectedOptionKey);

        SavedItinerary entity = new SavedItinerary();
        entity.setUserId(userId);
        entity.setFavorited(1);
        entity.setFavoriteTime(LocalDateTime.now());
        entity.setIsPublic(0);
        entity.setIsDeleted(0);
        entity.setIsGlobalPinned(0);

        String customTitle = normalizeTitle(req.getTitle());
        if (!StringUtils.hasText(customTitle)) {
            customTitle = normalizeTitle(source.getCustomTitle());
        }

        selected.setCustomTitle(customTitle);
        selected.setShareNote(source.getShareNote());
        entity.setCustomTitle(customTitle);
        entity.setShareNote(source.getShareNote());

        applyRequestAndItinerary(entity, sourceRequest, selected);
        savedItineraryRepository.saveOrUpdate(entity);
        return savedItineraryCodec.applyEntityMetadata(selected, entity);
    }

    /**
     * 根据 userId、itineraryId 取消收藏标记但保留行程记录。
     */
    @Transactional
    public void unfavorite(Long userId, Long itineraryId) {
        SavedItinerary entity = savedItineraryRepository.requireOwnedForUpdate(userId, itineraryId);
        entity.setFavorited(0);
        entity.setFavoriteTime(null);
        savedItineraryRepository.saveOrUpdate(entity);
    }

    /**
     * 根据 userId、itineraryId、req 更新已有业务记录，并返回最新状态。
     */
    @Transactional
    public ItineraryVO updatePublicStatus(Long userId, Long itineraryId, PublicStatusReqDTO req) {
        if (req == null || req.getIsPublic() == null) {
            throw new BadRequestException("isPublic is required");
        }

        SavedItinerary entity = savedItineraryRepository.requireOwnedForUpdate(userId, itineraryId);
        ItineraryVO itinerary = savedItineraryCodec.deserialize(entity);
        ItineraryVO selected = savedItineraryCodec.selectOptionInPlace(itinerary, req.getSelectedOptionKey());
        GenerateReqDTO originalReq = selected.getOriginalReq() == null ? new GenerateReqDTO() : selected.getOriginalReq();

        if (Boolean.TRUE.equals(req.getIsPublic())) {
            String customTitle = normalizeTitle(req.getTitle());
            String shareNote = normalizeShareNote(req.getShareNote());
            String coverImageUrl = normalizeCoverImageUrl(req.getCoverImageUrl());
            if (StringUtils.hasText(customTitle)) {
                selected.setCustomTitle(customTitle);
                entity.setCustomTitle(customTitle);
            }
            selected.setShareNote(shareNote);
            selected.setCoverImageUrl(coverImageUrl);
            entity.setShareNote(shareNote);
            originalReq.setThemes(normalizeThemes(req.getThemes(), originalReq.getThemes()));
            selected.setOriginalReq(originalReq);
            entity.setRequestJson(savedItineraryCodec.writeJson(originalReq));
            applyItineraryOnly(entity, selected);
            entity.setIsDeleted(0);
            entity.setDeletedAt(null);
            entity.setDeletedBy(null);
        }

        entity.setIsPublic(Boolean.TRUE.equals(req.getIsPublic()) ? 1 : 0);
        if (!Boolean.TRUE.equals(req.getIsPublic())) {
            entity.setIsGlobalPinned(0);
            entity.setGlobalPinnedAt(null);
            entity.setGlobalPinnedBy(null);
            entity.setPinnedCommentId(null);
        }
        savedItineraryRepository.saveOrUpdate(entity);
        return savedItineraryCodec.applyEntityMetadata(selected, entity);
    }

    /**
     * 更新行程 JSON 时保留数据库已有的收藏、公开和社区展示字段。
     */
    private void preserveStoredMetadata(SavedItinerary entity, ItineraryVO itinerary) {
        if (StringUtils.hasText(entity.getCustomTitle()) && !StringUtils.hasText(itinerary.getCustomTitle())) {
            itinerary.setCustomTitle(entity.getCustomTitle());
        }
        if (entity.getShareNote() != null && !StringUtils.hasText(itinerary.getShareNote())) {
            itinerary.setShareNote(entity.getShareNote());
        }
        if (!StringUtils.hasText(itinerary.getCoverImageUrl()) && StringUtils.hasText(entity.getItineraryJson())) {
            try {
                ItineraryVO stored = savedItineraryCodec.readItinerary(entity);
                if (stored != null && StringUtils.hasText(stored.getCoverImageUrl())) {
                    itinerary.setCoverImageUrl(stored.getCoverImageUrl().trim());
                }
            } catch (JsonProcessingException ignored) {
                // 淇濈暀鏍囬/鍒嗕韩璇笉渚濊禆鏃?JSON 鎴愬姛瑙ｆ瀽锛涘皝闈繚鐣欏け璐ユ椂缁х画姝ｅ父淇濆瓨琛岀▼銆?
            }
        }
    }

    /**
     * 把保存请求和行程详情中的标题、城市、封面、主题写入实体。
     */
    private void applyRequestAndItinerary(SavedItinerary entity, GenerateReqDTO req, ItineraryVO itinerary) {
        entity.setRequestJson(savedItineraryCodec.writeJson(req));
        applyItineraryOnly(entity, itinerary);
    }

    /**
     * 没有额外保存请求时，仅根据 ItineraryVO 回填实体元数据。
     */
    private void applyItineraryOnly(SavedItinerary entity, ItineraryVO itinerary) {
        entity.setItineraryJson(savedItineraryCodec.writeJson(itinerary));
        entity.setNodeCount(itinerary.getNodes() == null ? 0 : itinerary.getNodes().size());
        entity.setTotalDuration(itinerary.getTotalDuration());
        entity.setTotalCost(itinerary.getTotalCost());
        entity.setRouteSignature(savedItineraryCodec.signature(itinerary));
    }

    /**
     * 规范化 title，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeTitle(String title) {
        if (!StringUtils.hasText(title)) {
            return null;
        }
        String value = title.trim();
        return value.length() > 60 ? value.substring(0, 60) : value;
    }

    /**
     * 规范化 shareNote，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeShareNote(String shareNote) {
        if (!StringUtils.hasText(shareNote)) {
            return null;
        }
        String value = shareNote.trim();
        return value.length() > 300 ? value.substring(0, 300) : value;
    }

    /**
     * 规范化 coverImageUrl，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeCoverImageUrl(String coverImageUrl) {
        if (!StringUtils.hasText(coverImageUrl)) {
            return null;
        }
        String value = coverImageUrl.trim();
        if (value.length() > 430_000) {
            throw new BadRequestException("coverImageUrl is too large");
        }
        if ("/community-cover.svg".equals(value)
                || (value.startsWith("/community-covers/") && value.endsWith(".svg"))) {
            return value;
        }
        if (value.matches("^data:image/(png|jpeg|jpg|webp|gif|svg\\+xml);base64,[A-Za-z0-9+/=\\r\\n]+$")) {
            return value;
        }
        throw new BadRequestException("Unsupported cover image format");
    }

    /**
     * 规范化 themes、fallbackThemes，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private List<String> normalizeThemes(List<String> themes, List<String> fallbackThemes) {
        List<String> source = (themes == null || themes.isEmpty()) ? fallbackThemes : themes;
        if (source == null) {
            return Collections.emptyList();
        }
        return source.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .distinct()
                .limit(3)
                .toList();
    }
}

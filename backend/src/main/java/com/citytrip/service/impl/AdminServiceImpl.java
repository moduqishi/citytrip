package com.citytrip.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.citytrip.assembler.ItinerarySummaryAssembler;
import com.citytrip.common.BadRequestException;
import com.citytrip.mapper.CommunityCommentMapper;
import com.citytrip.mapper.CommunityLikeMapper;
import com.citytrip.mapper.PoiMapper;
import com.citytrip.mapper.UserMapper;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.CommunityComment;
import com.citytrip.model.entity.CommunityLike;
import com.citytrip.model.entity.Poi;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.entity.User;
import com.citytrip.model.vo.AdminCommunityPostVO;
import com.citytrip.model.vo.AdminUserVO;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.AdminService;
import com.citytrip.service.persistence.itinerary.SavedItineraryCodec;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台管理服务实现，操作 user、poi、saved_itinerary、community_* 表完成管理功能。
 */
@Service
public class AdminServiceImpl implements AdminService {

    private static final BigDecimal DEFAULT_PRIORITY_SCORE = new BigDecimal("3.0");
    private static final String DEFAULT_WALKING_LEVEL = "medium";
    private static final String DEFAULT_FROZEN_NOTE = "This POI has been temporarily frozen by an administrator.";
    private static final long MAX_PAGE_SIZE = 100L;

    private final UserMapper userMapper;
    private final PoiMapper poiMapper;
    private final SavedItineraryRepository savedItineraryRepository;
    private final SavedItineraryCodec savedItineraryCodec;
    private final CommunityCommentMapper communityCommentMapper;
    private final CommunityLikeMapper communityLikeMapper;
    private final ItinerarySummaryAssembler itinerarySummaryAssembler;

    /**
     * 接收 userMapper、poiMapper、savedItineraryRepository、savedItineraryCodec、communityCommentMapper、communityLikeMapper、itinerarySummaryAssembler 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    public AdminServiceImpl(UserMapper userMapper,
                            PoiMapper poiMapper,
                            SavedItineraryRepository savedItineraryRepository,
                            SavedItineraryCodec savedItineraryCodec,
                            CommunityCommentMapper communityCommentMapper,
                            CommunityLikeMapper communityLikeMapper,
                            ItinerarySummaryAssembler itinerarySummaryAssembler) {
        this.userMapper = userMapper;
        this.poiMapper = poiMapper;
        this.savedItineraryRepository = savedItineraryRepository;
        this.savedItineraryCodec = savedItineraryCodec;
        this.communityCommentMapper = communityCommentMapper;
        this.communityLikeMapper = communityLikeMapper;
        this.itinerarySummaryAssembler = itinerarySummaryAssembler;
    }

    /**
     * 根据 page、size、username 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public Page<AdminUserVO> getUserPage(int page, int size, String username) {
        long normalizedPage = normalizePage(page);
        long normalizedSize = normalizeSize(size);

        Page<AdminUserVO> result = new Page<>(normalizedPage, normalizedSize);
        result.setRecords(userMapper.selectAdminUserPageRecords(offset(normalizedPage, normalizedSize), normalizedSize, username)
                .stream()
                .map(this::toAdminUserVO)
                .toList());
        result.setTotal(userMapper.countAdminUsers(username));
        return result;
    }

    /**
     * 根据 userId、status 更新已有业务记录，并返回最新状态。
     */
    @Override
    public void updateUserStatus(Long userId, Integer status) {
        if (!isBinaryStatus(status)) {
            throw new BadRequestException("Invalid user status");
        }

        User user = userMapper.selectAdminUserById(userId);
        if (user == null) {
            throw new BadRequestException("User not found");
        }

        userMapper.updateAdminUserStatus(userId, status);
    }

    /**
     * 根据 page、size、name 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public Page<Poi> getPoiPage(int page, int size, String name) {
        long normalizedPage = normalizePage(page);
        long normalizedSize = normalizeSize(size);

        Page<Poi> result = new Page<>(normalizedPage, normalizedSize);
        result.setRecords(poiMapper.selectAdminPoiPageRecords(offset(normalizedPage, normalizedSize), normalizedSize, name));
        result.setTotal(poiMapper.countAdminPois(name));
        return result;
    }

    /**
     * 接收 poi 创建新业务记录，并返回保存后的数据。
     */
    @Override
    public Poi createPoi(Poi poi) {
        Poi prepared = preparePoiForSave(poi, null);
        prepared.setId(null);
        prepared.setStatusSource("admin");
        prepared.setStatusUpdatedAt(LocalDateTime.now());
        poiMapper.insertAdminPoi(prepared);
        return poiMapper.selectAdminPoiById(prepared.getId());
    }

    /**
     * 根据 poi 更新已有业务记录，并返回最新状态。
     */
    @Override
    public void updatePoi(Poi poi) {
        if (poi == null || poi.getId() == null) {
            throw new BadRequestException("Invalid POI payload");
        }

        Poi existing = requirePoi(poi.getId());
        Poi prepared = preparePoiForSave(poi, existing);
        prepared.setId(existing.getId());

        if (hasStatusChanged(existing, prepared)) {
            prepared.setStatusSource("admin");
            prepared.setStatusUpdatedAt(LocalDateTime.now());
        } else {
            prepared.setStatusSource(existing.getStatusSource());
            prepared.setStatusUpdatedAt(existing.getStatusUpdatedAt());
        }

        poiMapper.updateAdminPoi(prepared);
    }

    /**
     * 根据 poiId 删除或标记删除对应业务记录。
     */
    @Override
    public void deletePoi(Long poiId) {
        requirePoi(poiId);
        poiMapper.deleteAdminPoi(poiId);
    }

    /**
     * 根据 poiId、temporarilyClosed、statusNote 更新已有业务记录，并返回最新状态。
     */
    @Override
    public void updatePoiTemporaryStatus(Long poiId, Integer temporarilyClosed, String statusNote) {
        if (!isBinaryStatus(temporarilyClosed)) {
            throw new BadRequestException("Invalid temporary status");
        }

        requirePoi(poiId);
        poiMapper.updatePoiTemporaryStatus(poiId, temporarilyClosed, resolveStatusNote(temporarilyClosed, statusNote));
    }

    /**
     * 根据 page、size、keyword、pinned、deleted 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public Page<AdminCommunityPostVO> getCommunityPostPage(int page, int size, String keyword, Integer pinned, Integer deleted) {
        long normalizedPage = normalizePage(page);
        long normalizedSize = normalizeSize(size);
        String normalizedKeyword = trimToNull(keyword);

        List<SavedItinerary> entities = savedItineraryRepository.listPublicVisible();
        List<Long> itineraryIds = entities.stream().map(SavedItinerary::getId).filter(Objects::nonNull).toList();
        Map<Long, User> userMap = loadUsersByIds(entities.stream().map(SavedItinerary::getUserId).filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, Long> commentCountMap = loadCommentCountMap(itineraryIds);
        Map<Long, Long> likeCountMap = loadLikeCountMap(itineraryIds);

        List<AdminCommunityPostVO> filtered = entities.stream()
                .map(entity -> toAdminCommunityPost(entity, userMap.get(entity.getUserId()), commentCountMap, likeCountMap))
                .filter(Objects::nonNull)
                .filter(item -> matchesKeyword(item, normalizedKeyword))
                .filter(item -> pinned == null || Boolean.TRUE.equals(item.getGlobalPinned()) == Integer.valueOf(1).equals(pinned))
                .filter(item -> deleted == null || Boolean.TRUE.equals(item.getDeleted()) == Integer.valueOf(1).equals(deleted))
                .toList();

        int fromIndex = (int) Math.min(offset(normalizedPage, normalizedSize), filtered.size());
        int toIndex = (int) Math.min(fromIndex + normalizedSize, filtered.size());

        Page<AdminCommunityPostVO> result = new Page<>(normalizedPage, normalizedSize);
        result.setTotal(filtered.size());
        result.setRecords(filtered.subList(fromIndex, toIndex));
        return result;
    }

    /**
     * 根据 adminUserId、itineraryId、pinned 更新已有业务记录，并返回最新状态。
     */
    @Override
    public void updateCommunityPostPin(Long adminUserId, Long itineraryId, boolean pinned) {
        SavedItinerary entity = savedItineraryRepository.requireForUpdate(itineraryId);
        if (pinned && Integer.valueOf(1).equals(entity.getIsDeleted())) {
            throw new BadRequestException("Deleted posts cannot be pinned");
        }
        if (pinned && !Integer.valueOf(1).equals(entity.getIsPublic())) {
            throw new BadRequestException("Only public posts can be pinned");
        }
        entity.setIsGlobalPinned(pinned ? 1 : 0);
        entity.setGlobalPinnedAt(pinned ? LocalDateTime.now() : null);
        entity.setGlobalPinnedBy(pinned ? adminUserId : null);
        savedItineraryRepository.saveOrUpdate(entity);
    }

    /**
     * 根据 adminUserId、itineraryId 删除或标记删除对应业务记录。
     */
    @Override
    public void deleteCommunityPost(Long adminUserId, Long itineraryId) {
        SavedItinerary entity = savedItineraryRepository.requireForUpdate(itineraryId);
        entity.setIsDeleted(1);
        entity.setDeletedAt(LocalDateTime.now());
        entity.setDeletedBy(adminUserId);
        entity.setIsPublic(0);
        entity.setIsGlobalPinned(0);
        entity.setGlobalPinnedAt(null);
        entity.setGlobalPinnedBy(null);
        entity.setPinnedCommentId(null);
        savedItineraryRepository.saveOrUpdate(entity);
    }

    /**
     * 把 entity、author、commentCountMap、likeCountMap 转换成 Controller 或前端需要的返回对象。
     */
    private AdminCommunityPostVO toAdminCommunityPost(SavedItinerary entity,
                                                      User author,
                                                      Map<Long, Long> commentCountMap,
                                                      Map<Long, Long> likeCountMap) {
        try {
            GenerateReqDTO req = savedItineraryCodec.readRequest(entity);
            ItineraryVO itinerary = savedItineraryCodec.readItinerary(entity);
            AdminCommunityPostVO vo = new AdminCommunityPostVO();
            vo.setId(entity.getId());
            vo.setUserId(entity.getUserId());
            vo.setTitle(itinerarySummaryAssembler.buildTitle(req, itinerary));
            vo.setAuthorLabel(itinerarySummaryAssembler.resolveAuthorLabel(author));
            vo.setCoverImageUrl(itinerarySummaryAssembler.resolveCoverImage(itinerary));
            vo.setShareNote(itinerarySummaryAssembler.resolveShareNote(entity, itinerary));
            vo.setThemes(req == null || req.getThemes() == null ? Collections.emptyList() : req.getThemes());
            vo.setTotalDuration(entity.getTotalDuration());
            vo.setTotalCost(entity.getTotalCost());
            vo.setNodeCount(entity.getNodeCount());
            vo.setLikeCount(likeCountMap.getOrDefault(entity.getId(), 0L));
            vo.setCommentCount(commentCountMap.getOrDefault(entity.getId(), 0L));
            vo.setGlobalPinned(Integer.valueOf(1).equals(entity.getIsGlobalPinned()));
            vo.setDeleted(Integer.valueOf(1).equals(entity.getIsDeleted()));
            vo.setGlobalPinnedAt(entity.getGlobalPinnedAt());
            vo.setDeletedAt(entity.getDeletedAt());
            vo.setDeletedBy(entity.getDeletedBy());
            vo.setUpdatedAt(entity.getUpdateTime());
            return vo;
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    /**
     * 根据 userIds 批量加载关联数据，减少上层循环查询。
     */
    private Map<Long, User> loadUsersByIds(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(User::getId, user -> user, (left, right) -> left, LinkedHashMap::new));
    }

    /**
     * 根据 itineraryIds 批量加载关联数据，减少上层循环查询。
     */
    private Map<Long, Long> loadCommentCountMap(List<Long> itineraryIds) {
        if (itineraryIds == null || itineraryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper<CommunityComment> wrapper = new QueryWrapper<>();
        wrapper.in("itinerary_id", itineraryIds);
        return communityCommentMapper.selectList(wrapper).stream()
                .filter(item -> item.getItineraryId() != null)
                .collect(Collectors.groupingBy(CommunityComment::getItineraryId, LinkedHashMap::new, Collectors.counting()));
    }

    /**
     * 根据 itineraryIds 批量加载关联数据，减少上层循环查询。
     */
    private Map<Long, Long> loadLikeCountMap(List<Long> itineraryIds) {
        if (itineraryIds == null || itineraryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        QueryWrapper<CommunityLike> wrapper = new QueryWrapper<>();
        wrapper.in("itinerary_id", itineraryIds);
        return communityLikeMapper.selectList(wrapper).stream()
                .filter(item -> item.getItineraryId() != null)
                .collect(Collectors.groupingBy(CommunityLike::getItineraryId, LinkedHashMap::new, Collectors.counting()));
    }

    /**
     * 判断 item、keyword 是否满足当前业务匹配条件。
     */
    private boolean matchesKeyword(AdminCommunityPostVO item, String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return true;
        }
        String normalized = keyword.toLowerCase(Locale.ROOT);
        return containsIgnoreCase(item.getTitle(), normalized)
                || containsIgnoreCase(item.getAuthorLabel(), normalized)
                || containsIgnoreCase(item.getShareNote(), normalized);
    }

    /**
     * 判断文本中是否包含指定关键词，用于主题、城市、同伴或 POI 匹配。
     */
    private boolean containsIgnoreCase(String source, String keyword) {
        return StringUtils.hasText(source) && source.toLowerCase(Locale.ROOT).contains(keyword);
    }

    /**
     * 按 POI ID 查询 poi 表记录，不存在时抛出 NotFoundException。
     */
    private Poi requirePoi(Long poiId) {
        Poi poi = poiMapper.selectAdminPoiById(poiId);
        if (poi == null) {
            throw new BadRequestException("POI not found");
        }
        return poi;
    }

    /**
     * 把后台提交的 POI 字段清理后写入待保存实体，并补齐状态和时间字段。
     */
    private Poi preparePoiForSave(Poi source, Poi existing) {
        if (source == null) {
            throw new BadRequestException("Invalid POI payload");
        }
        if (!StringUtils.hasText(source.getName())) {
            throw new BadRequestException("POI name is required");
        }
        if (!StringUtils.hasText(source.getCategory())) {
            throw new BadRequestException("POI category is required");
        }
        if (source.getStayDuration() == null || source.getStayDuration() <= 0) {
            throw new BadRequestException("Stay duration must be greater than 0");
        }

        Poi prepared = new Poi();
        prepared.setName(source.getName().trim());
        String resolvedCityName = source.getCityName() != null && !source.getCityName().trim().isEmpty()
                ? source.getCityName().trim() : "成都";
        String resolvedCityCode = source.getCityCode() != null && !source.getCityCode().trim().isEmpty()
                ? source.getCityCode().trim() : "CD";
        prepared.setCityName(resolvedCityName);
        prepared.setCityCode(resolvedCityCode);
        prepared.setCategory(source.getCategory().trim());
        prepared.setDistrict(trimToNull(source.getDistrict()));
        prepared.setAddress(trimToNull(source.getAddress()));
        prepared.setLatitude(source.getLatitude());
        prepared.setLongitude(source.getLongitude());
        prepared.setOpenTime(source.getOpenTime());
        prepared.setCloseTime(source.getCloseTime());
        prepared.setClosedWeekdays(normalizeClosedWeekdays(source.getClosedWeekdays()));
        prepared.setTemporarilyClosed(normalizeBinaryFlag(source.getTemporarilyClosed(), "Invalid temporary status"));
        prepared.setStatusNote(resolveStatusNote(prepared.getTemporarilyClosed(), source.getStatusNote()));
        prepared.setAvgCost(source.getAvgCost() == null ? BigDecimal.ZERO : source.getAvgCost());
        prepared.setStayDuration(source.getStayDuration());
        prepared.setIndoor(normalizeBinaryFlag(source.getIndoor(), "Invalid indoor flag"));
        prepared.setNightAvailable(normalizeBinaryFlag(source.getNightAvailable(), "Invalid night flag"));
        prepared.setRainFriendly(normalizeBinaryFlag(source.getRainFriendly(), "Invalid rain-friendly flag"));
        prepared.setWalkingLevel(textOrDefault(source.getWalkingLevel(), DEFAULT_WALKING_LEVEL));
        prepared.setTags(trimToNull(source.getTags()));
        prepared.setSuitableFor(trimToNull(source.getSuitableFor()));
        prepared.setDescription(trimToNull(source.getDescription()));
        prepared.setPriorityScore(source.getPriorityScore() == null ? DEFAULT_PRIORITY_SCORE : source.getPriorityScore());

        if (existing != null) {
            prepared.setStatusSource(existing.getStatusSource());
            prepared.setStatusUpdatedAt(existing.getStatusUpdatedAt());
        }
        return prepared;
    }

    /**
     * 根据 existing、prepared 判断目标数据是否具备所需状态或字段。
     */
    private boolean hasStatusChanged(Poi existing, Poi prepared) {
        return !Objects.equals(existing.getTemporarilyClosed(), prepared.getTemporarilyClosed())
                || !Objects.equals(trimToNull(existing.getStatusNote()), prepared.getStatusNote())
                || !Objects.equals(normalizeClosedWeekdays(existing.getClosedWeekdays()), prepared.getClosedWeekdays())
                || !Objects.equals(existing.getOpenTime(), prepared.getOpenTime())
                || !Objects.equals(existing.getCloseTime(), prepared.getCloseTime());
    }

    /**
     * 根据 temporarilyClosed、statusNote 推导业务值，缺失时使用系统默认规则兜底。
     */
    private String resolveStatusNote(Integer temporarilyClosed, String statusNote) {
        String trimmed = trimToNull(statusNote);
        if (Integer.valueOf(1).equals(temporarilyClosed)) {
            return trimmed != null ? trimmed : DEFAULT_FROZEN_NOTE;
        }
        return trimmed;
    }

    /**
     * 规范化 value、errorMessage，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private Integer normalizeBinaryFlag(Integer value, String errorMessage) {
        if (value == null) {
            return 0;
        }
        if (!isBinaryStatus(value)) {
            throw new BadRequestException(errorMessage);
        }
        return value;
    }

    /**
     * 根据 value 判断当前业务条件是否成立。
     */
    private boolean isBinaryStatus(Integer value) {
        return Integer.valueOf(0).equals(value) || Integer.valueOf(1).equals(value);
    }

    /**
     * 规范化 raw，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeClosedWeekdays(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        String normalized = Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toUpperCase(Locale.ROOT))
                .distinct()
                .collect(Collectors.joining(","));
        return normalized.isEmpty() ? null : normalized;
    }

    /**
     * 清理字符串并在为空时返回默认值，用于 POI 状态和展示文案兜底。
     */
    private String textOrDefault(String value, String defaultValue) {
        String trimmed = trimToNull(value);
        return trimmed == null ? defaultValue : trimmed;
    }

    /**
     * 去掉字符串首尾空白，空字符串转为 null，避免脏值写入数据库。
     */
    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /**
     * 规范化 page，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private long normalizePage(int page) {
        return Math.max(page, 1);
    }

    /**
     * 规范化 size，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private long normalizeSize(int size) {
        return Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
    }

    /**
     * 根据页码和页大小计算 MyBatis 分页偏移量。
     */
    private long offset(long page, long size) {
        return (page - 1) * size;
    }

    /**
     * 把 user 转换成 Controller 或前端需要的返回对象。
     */
    private AdminUserVO toAdminUserVO(User user) {
        AdminUserVO vo = new AdminUserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRole(user.getRole());
        vo.setStatus(user.getStatus());
        vo.setCreateTime(user.getCreateTime());
        vo.setUpdateTime(user.getUpdateTime());
        return vo;
    }
}

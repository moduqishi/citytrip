package com.citytrip.service.application.community;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.citytrip.assembler.ItinerarySummaryAssembler;
import com.citytrip.mapper.CommunityCommentMapper;
import com.citytrip.mapper.CommunityLikeMapper;
import com.citytrip.mapper.UserMapper;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.entity.CommunityComment;
import com.citytrip.model.entity.CommunityLike;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.entity.User;
import com.citytrip.model.vo.CommunityCommentVO;
import com.citytrip.model.vo.CommunityItineraryDetailVO;
import com.citytrip.model.vo.CommunityItineraryPageVO;
import com.citytrip.model.vo.CommunityItineraryVO;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.persistence.itinerary.SavedItineraryCodec;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.beans.factory.annotation.Autowired;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 社区公开行程查询服务，补齐作者、评论数、点赞数和置顶评论后返回社区页面数据。
 */
@Slf4j
@Service
public class CommunityItineraryQueryService {

    private final SavedItineraryRepository savedItineraryRepository;
    private final CommunityCommentMapper communityCommentMapper;
    private final CommunityLikeMapper communityLikeMapper;
    private final UserMapper userMapper;
    private final SavedItineraryCodec savedItineraryCodec;
    private final ItinerarySummaryAssembler itinerarySummaryAssembler;

    /**
     * 接收 savedItineraryRepository、communityCommentMapper、communityLikeMapper、userMapper、savedItineraryCodec、itinerarySummaryAssembler 应用服务依赖，后续用来读取行程、写入状态并组装返回对象。
     */
    @Autowired
    public CommunityItineraryQueryService(SavedItineraryRepository savedItineraryRepository,
                                          CommunityCommentMapper communityCommentMapper,
                                          CommunityLikeMapper communityLikeMapper,
                                          UserMapper userMapper,
                                          SavedItineraryCodec savedItineraryCodec,
                                          ItinerarySummaryAssembler itinerarySummaryAssembler) {
        this.savedItineraryRepository = savedItineraryRepository;
        this.communityCommentMapper = communityCommentMapper;
        this.communityLikeMapper = communityLikeMapper;
        this.userMapper = userMapper;
        this.savedItineraryCodec = savedItineraryCodec;
        this.itinerarySummaryAssembler = itinerarySummaryAssembler;
    }

    /**
     * 根据 page、size 查询列表数据，并按业务需要排序或分页。
     */
    public CommunityItineraryPageVO listPublic(int page, int size) {
        return listPublic(page, size, "latest", null);
    }

    /**
     * 根据 page、size、sort、currentUserId 查询列表数据，并按业务需要排序或分页。
     */
    public CommunityItineraryPageVO listPublic(int page,
                                               int size,
                                               String sort,
                                               Long currentUserId) {
        int normalizedPage = Math.max(page, 1);
        int normalizedSize = Math.min(Math.max(size, 1), 30);
        String normalizedSort = normalizeSort(sort);

        return buildPublicPage(normalizedPage, normalizedSize, normalizedSort, currentUserId);
    }

    /**
     * 根据 normalizedPage、normalizedSize、normalizedSort、currentUserId 组装下游需要的对象、查询条件或展示文案。
     */
    private CommunityItineraryPageVO buildPublicPage(int normalizedPage,
                                                     int normalizedSize,
                                                     String normalizedSort,
                                                     Long currentUserId) {
        List<SavedItinerary> entities = savedItineraryRepository.listPublicVisible();
        List<Long> itineraryIds = entities.stream().map(SavedItinerary::getId).filter(Objects::nonNull).toList();
        Map<Long, User> userMap = loadUserMap(entities);
        Map<Long, Long> commentCountMap = loadCommentCountMap(itineraryIds);
        Map<Long, Long> likeCountMap = loadLikeCountMap(itineraryIds);

        List<CommunityItineraryVO> summaries = entities.stream()
                .map(entity -> toCommunitySummary(
                        entity,
                        userMap.get(entity.getUserId()),
                        commentCountMap.get(entity.getId()),
                        likeCountMap.get(entity.getId()),
                        currentUserId
                ))
                .filter(Objects::nonNull)
                .toList();


        List<CommunityItineraryVO> pinnedRecords = summaries.stream()
                .filter(item -> Boolean.TRUE.equals(item.getGlobalPinned()))
                .sorted(Comparator.comparing(CommunityItineraryVO::getGlobalPinnedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(CommunityItineraryVO::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(3)
                .toList();

        List<CommunityItineraryVO> feedRecords = summaries.stream()
                .filter(item -> !Boolean.TRUE.equals(item.getGlobalPinned()))
                .sorted(buildFeedComparator(normalizedSort))
                .toList();


        int fromIndex = Math.min((normalizedPage - 1) * normalizedSize, feedRecords.size());
        int toIndex = Math.min(fromIndex + normalizedSize, feedRecords.size());

        CommunityItineraryPageVO result = new CommunityItineraryPageVO();
        result.setPage(normalizedPage);
        result.setSize(normalizedSize);
        result.setSort(normalizedSort);
        result.setPinnedRecords(pinnedRecords);
        result.setTotal((long) feedRecords.size());
        result.setRecords(feedRecords.subList(fromIndex, toIndex));
        return result;
    }

    /**
     * 根据 itineraryId、currentUserId 读取业务数据，返回给调用方继续组装页面结果。
     */
    public CommunityItineraryDetailVO getPublicDetail(Long itineraryId, Long currentUserId) {
        SavedItinerary entity = savedItineraryRepository.requirePublic(itineraryId);
        User author = loadUserMap(List.of(entity)).get(entity.getUserId());
        User currentUser = currentUserId == null ? null : userMapper.selectById(currentUserId);
        try {
            GenerateReqDTO req = savedItineraryCodec.readRequest(entity);
            ItineraryVO itinerary = savedItineraryCodec.readItinerary(entity);

            CommunityItineraryDetailVO detail = new CommunityItineraryDetailVO();
            detail.setId(entity.getId());
            detail.setAuthorId(entity.getUserId());
            detail.setTitle(itinerarySummaryAssembler.buildTitle(req, itinerary));
            detail.setCityName(req == null ? null : req.getCityName());
            detail.setCoverImageUrl(itinerarySummaryAssembler.resolveCoverImage(itinerary));
            detail.setShareNote(itinerarySummaryAssembler.resolveShareNote(entity, itinerary));
            detail.setAuthorLabel(itinerarySummaryAssembler.resolveAuthorLabel(author));
            detail.setTripDate(req == null ? null : req.getTripDate());
            detail.setStartTime(req == null ? null : req.getStartTime());
            detail.setEndTime(req == null ? null : req.getEndTime());
            detail.setThemes(req == null || req.getThemes() == null ? Collections.emptyList() : req.getThemes());
            detail.setTotalDuration(entity.getTotalDuration());
            detail.setTotalCost(entity.getTotalCost());
            detail.setNodeCount(entity.getNodeCount());
            detail.setRouteSummary(itinerarySummaryAssembler.buildRouteSummary(itinerary));
            detail.setRecommendReason(itinerary == null ? null : itinerary.getRecommendReason());
            detail.setSelectedOptionKey(itinerary == null ? null : itinerary.getSelectedOptionKey());
            detail.setHighlights(itinerarySummaryAssembler.resolveHighlights(itinerary));
            detail.setAlerts(itinerary == null || itinerary.getAlerts() == null ? Collections.emptyList() : itinerary.getAlerts());
            detail.setNodes(itinerary == null || itinerary.getNodes() == null ? Collections.emptyList() : itinerary.getNodes());
            detail.setLikeCount(countLikes(entity.getId()));
            detail.setLiked(isLikedByCurrentUser(entity.getId(), currentUserId));
            detail.setCommentCount(countComments(entity.getId()));
            detail.setGlobalPinned(Integer.valueOf(1).equals(entity.getIsGlobalPinned()));
            detail.setGlobalPinnedAt(entity.getGlobalPinnedAt());
            detail.setPinnedCommentId(entity.getPinnedCommentId());
            detail.setPinnedComment(loadPinnedComment(entity.getId(), entity.getPinnedCommentId(), currentUserId));
            detail.setCanDelete(canDelete(entity, currentUser));
            detail.setCanPinComment(canPinComment(entity, currentUserId));
            detail.setCanManage(isAdmin(currentUser));
            detail.setUpdatedAt(entity.getUpdateTime());
            return detail;
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("Failed to deserialize public itinerary detail", ex);
        }
    }

    /**
     * 把 entity、author、commentCount、likeCount、currentUserId 转换成 Controller 或前端需要的返回对象。
     */
    private CommunityItineraryVO toCommunitySummary(SavedItinerary entity,
                                                    User author,
                                                    Long commentCount,
                                                    Long likeCount,
                                                    Long currentUserId) {
        try {
            GenerateReqDTO req = savedItineraryCodec.readRequest(entity);
            ItineraryVO itinerary = savedItineraryCodec.readItinerary(entity);
            CommunityItineraryVO summary = itinerarySummaryAssembler.toCommunitySummary(entity, author, req, itinerary, commentCount, likeCount);
            summary.setGlobalPinned(Integer.valueOf(1).equals(entity.getIsGlobalPinned()));
            summary.setGlobalPinnedAt(entity.getGlobalPinnedAt());
            summary.setLiked(isLikedByCurrentUser(entity.getId(), currentUserId));
            return summary;
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("Failed to deserialize public itinerary summary", ex);
        }
    }

    /**
     * 根据 entities 批量加载关联数据，减少上层循环查询。
     */
    private Map<Long, User> loadUserMap(List<SavedItinerary> entities) {
        Set<Long> userIds = entities.stream()
                .map(SavedItinerary::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        return loadUsersByIds(userIds);
    }

    Map<Long, User> loadUsersByIds(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(User::getId, user -> user, (left, right) -> left, LinkedHashMap::new));
    }

    /**
     * 根据 itineraryId 统计业务数量，供列表页或详情页展示。
     */
    private long countComments(Long itineraryId) {
        try {
            QueryWrapper<CommunityComment> wrapper = new QueryWrapper<>();
            wrapper.eq("itinerary_id", itineraryId);
            return communityCommentMapper.selectCount(wrapper);
        } catch (DataAccessException ex) {
            log.warn("Community comment table unavailable, fallback to zero comments for itineraryId={}", itineraryId, ex);
            return 0L;
        }
    }

    /**
     * 根据 itineraryId 统计业务数量，供列表页或详情页展示。
     */
    private long countLikes(Long itineraryId) {
        try {
            QueryWrapper<CommunityLike> wrapper = new QueryWrapper<>();
            wrapper.eq("itinerary_id", itineraryId);
            return communityLikeMapper.selectCount(wrapper);
        } catch (DataAccessException ex) {
            log.warn("Community like table unavailable, fallback to zero likes for itineraryId={}", itineraryId, ex);
            return 0L;
        }
    }

    /**
     * 根据 itineraryIds 批量加载关联数据，减少上层循环查询。
     */
    private Map<Long, Long> loadCommentCountMap(List<Long> itineraryIds) {
        if (itineraryIds == null || itineraryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            QueryWrapper<CommunityComment> wrapper = new QueryWrapper<>();
            wrapper.in("itinerary_id", itineraryIds);
            return communityCommentMapper.selectList(wrapper).stream()
                    .filter(item -> item.getItineraryId() != null)
                    .collect(Collectors.groupingBy(CommunityComment::getItineraryId, LinkedHashMap::new, Collectors.counting()));
        } catch (DataAccessException ex) {
            log.warn("Community comment table unavailable, fallback to zero comment counts", ex);
            return Collections.emptyMap();
        }
    }

    /**
     * 根据 itineraryIds 批量加载关联数据，减少上层循环查询。
     */
    private Map<Long, Long> loadLikeCountMap(List<Long> itineraryIds) {
        if (itineraryIds == null || itineraryIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            QueryWrapper<CommunityLike> wrapper = new QueryWrapper<>();
            wrapper.in("itinerary_id", itineraryIds);
            return communityLikeMapper.selectList(wrapper).stream()
                    .filter(item -> item.getItineraryId() != null)
                    .collect(Collectors.groupingBy(CommunityLike::getItineraryId, LinkedHashMap::new, Collectors.counting()));
        } catch (DataAccessException ex) {
            log.warn("Community like table unavailable, fallback to zero like counts", ex);
            return Collections.emptyMap();
        }
    }

    /**
     * 根据 itineraryId、currentUserId 判断当前业务条件是否成立。
     */
    private boolean isLikedByCurrentUser(Long itineraryId, Long currentUserId) {
        if (itineraryId == null || currentUserId == null) {
            return false;
        }
        try {
            QueryWrapper<CommunityLike> wrapper = new QueryWrapper<>();
            wrapper.eq("itinerary_id", itineraryId).eq("user_id", currentUserId).last("limit 1");
            return communityLikeMapper.selectOne(wrapper) != null;
        } catch (DataAccessException ex) {
            log.warn("Community like table unavailable, fallback to not-liked state", ex);
            return false;
        }
    }

    /**
     * 根据 itineraryId、pinnedCommentId、currentUserId 批量加载关联数据，减少上层循环查询。
     */
    private CommunityCommentVO loadPinnedComment(Long itineraryId, Long pinnedCommentId, Long currentUserId) {
        if (pinnedCommentId == null) {
            return null;
        }
        try {
            CommunityComment comment = communityCommentMapper.selectById(pinnedCommentId);
            if (comment == null || !Objects.equals(comment.getItineraryId(), itineraryId) || comment.getParentId() != null) {
                return null;
            }
            User author = comment.getUserId() == null ? null : userMapper.selectById(comment.getUserId());
            return toCommentVO(comment, author, currentUserId, true, false);
        } catch (DataAccessException ex) {
            log.warn("Community comment table unavailable, fallback to no pinned comment for itineraryId={}", itineraryId, ex);
            return null;
        }
    }

    /**
     * 把 comment、author、currentUserId、pinned、canPin 转换成 Controller 或前端需要的返回对象。
     */
    private CommunityCommentVO toCommentVO(CommunityComment comment,
                                           User author,
                                           Long currentUserId,
                                           boolean pinned,
                                           boolean canPin) {
        CommunityCommentVO vo = new CommunityCommentVO();
        vo.setId(comment.getId());
        vo.setItineraryId(comment.getItineraryId());
        vo.setParentId(comment.getParentId());
        vo.setUserId(comment.getUserId());
        vo.setContent(comment.getContent());
        vo.setAuthorLabel(itinerarySummaryAssembler.resolveAuthorLabel(author));
        vo.setCreateTime(comment.getCreateTime());
        vo.setMine(currentUserId != null && Objects.equals(currentUserId, comment.getUserId()));
        vo.setPinned(pinned);
        vo.setCanPin(canPin);
        return vo;
    }

    /**
     * 根据 sort 组装下游需要的对象、查询条件或展示文案。
     */
    private Comparator<CommunityItineraryVO> buildFeedComparator(String sort) {
        if ("hot".equals(sort)) {
            return Comparator.comparing(this::interactionScore, Comparator.reverseOrder())
                    .thenComparing(CommunityItineraryVO::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
        }
        return Comparator.comparing(CommunityItineraryVO::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()));
    }

    /**
     * 根据点赞数、评论数和置顶状态计算社区热度排序分。
     */
    private long interactionScore(CommunityItineraryVO item) {
        long comments = item.getCommentCount() == null ? 0L : item.getCommentCount();
        long likes = item.getLikeCount() == null ? 0L : item.getLikeCount();
        return comments * 3 + likes * 2;
    }

    /**
     * 规范化 sort，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeSort(String sort) {
        return "hot".equalsIgnoreCase(sort) ? "hot" : "latest";
    }


    /**
     * 根据 entity、currentUser 判断当前用户是否具备对应操作权限。
     */
    private boolean canDelete(SavedItinerary entity, User currentUser) {
        return currentUser != null && (Objects.equals(currentUser.getId(), entity.getUserId()) || isAdmin(currentUser));
    }

    /**
     * 根据 entity、currentUserId 判断当前用户是否具备对应操作权限。
     */
    private boolean canPinComment(SavedItinerary entity, Long currentUserId) {
        return currentUserId != null && Objects.equals(currentUserId, entity.getUserId());
    }

    /**
     * 根据 user 判断当前业务条件是否成立。
     */
    private boolean isAdmin(User user) {
        return user != null && Integer.valueOf(1).equals(user.getRole());
    }
}

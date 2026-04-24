package com.citytrip.service.application.community;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.citytrip.assembler.ItinerarySummaryAssembler;
import com.citytrip.common.BadRequestException;
import com.citytrip.mapper.CommunityCommentMapper;
import com.citytrip.mapper.CommunityLikeMapper;
import com.citytrip.mapper.UserMapper;
import com.citytrip.model.dto.CommunityCommentReqDTO;
import com.citytrip.model.entity.CommunityComment;
import com.citytrip.model.entity.CommunityLike;
import com.citytrip.model.entity.SavedItinerary;
import com.citytrip.model.entity.User;
import com.citytrip.model.vo.CommunityCommentVO;
import com.citytrip.model.vo.CommunityItineraryDetailVO;
import com.citytrip.service.persistence.itinerary.SavedItineraryRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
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
 * 社区互动应用服务，处理公开行程评论、点赞、置顶评论和帖子删除。
 */
@Service
public class CommunityInteractionService {

    private final SavedItineraryRepository savedItineraryRepository;
    private final CommunityCommentMapper communityCommentMapper;
    private final CommunityLikeMapper communityLikeMapper;
    private final UserMapper userMapper;
    private final ItinerarySummaryAssembler itinerarySummaryAssembler;
    private final CommunityItineraryQueryService communityItineraryQueryService;

    /**
     * 接收 savedItineraryRepository、communityCommentMapper、communityLikeMapper、userMapper、itinerarySummaryAssembler、communityItineraryQueryService 应用服务依赖，后续用来读取行程、写入状态并组装返回对象。
     */
    public CommunityInteractionService(SavedItineraryRepository savedItineraryRepository,
                                       CommunityCommentMapper communityCommentMapper,
                                       CommunityLikeMapper communityLikeMapper,
                                       UserMapper userMapper,
                                       ItinerarySummaryAssembler itinerarySummaryAssembler,                                       CommunityItineraryQueryService communityItineraryQueryService) {
        this.savedItineraryRepository = savedItineraryRepository;
        this.communityCommentMapper = communityCommentMapper;
        this.communityLikeMapper = communityLikeMapper;
        this.userMapper = userMapper;
        this.itinerarySummaryAssembler = itinerarySummaryAssembler;
        this.communityItineraryQueryService = communityItineraryQueryService;
    }

    /**
     * 根据 itineraryId、currentUserId 查询列表数据，并按业务需要排序或分页。
     */
    public List<CommunityCommentVO> listComments(Long itineraryId, Long currentUserId) {
        SavedItinerary entity = savedItineraryRepository.requirePublic(itineraryId);
        QueryWrapper<CommunityComment> wrapper = new QueryWrapper<>();
        wrapper.eq("itinerary_id", entity.getId()).orderByAsc("create_time").orderByAsc("id");
        List<CommunityComment> comments = communityCommentMapper.selectList(wrapper);
        Map<Long, User> userMap = loadUsersByIds(comments.stream()
                .map(CommunityComment::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new)));

        Long pinnedCommentId = entity.getPinnedCommentId();
        boolean authorCanPin = currentUserId != null && Objects.equals(currentUserId, entity.getUserId());

        Map<Long, List<CommunityCommentVO>> repliesMap = comments.stream()
                .filter(comment -> comment.getParentId() != null)
                .map(comment -> toCommunityComment(comment, userMap.get(comment.getUserId()), currentUserId, false, false))
                .collect(Collectors.groupingBy(CommunityCommentVO::getParentId, LinkedHashMap::new, Collectors.toList()));

        return comments.stream()
                .filter(comment -> comment.getParentId() == null)
                .map(comment -> {
                    boolean pinned = Objects.equals(comment.getId(), pinnedCommentId);
                    CommunityCommentVO root = toCommunityComment(comment, userMap.get(comment.getUserId()), currentUserId, pinned, authorCanPin);
                    root.setReplies(repliesMap.getOrDefault(root.getId(), Collections.emptyList()));
                    return root;
                })
                .sorted(Comparator.comparing((CommunityCommentVO vo) -> !Boolean.TRUE.equals(vo.getPinned()))
                        .thenComparing(CommunityCommentVO::getCreateTime, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CommunityCommentVO::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    /**
     * 校验公开行程和评论内容后写入 community_comment，并返回评论 VO。
     */
    @Transactional
    public CommunityCommentVO addComment(Long userId, Long itineraryId, CommunityCommentReqDTO req) {
        if (userId == null) {
            throw new BadRequestException("login is required");
        }

        SavedItinerary entity = savedItineraryRepository.requirePublic(itineraryId);
        String content = normalizeCommentContent(req == null ? null : req.getContent());
        if (!StringUtils.hasText(content)) {
            throw new BadRequestException("comment content is required");
        }

        Long parentId = req == null ? null : req.getParentId();
        if (parentId != null) {
            CommunityComment parent = communityCommentMapper.selectById(parentId);
            if (parent == null || !Objects.equals(parent.getItineraryId(), entity.getId())) {
                throw new BadRequestException("comment parent does not belong to the itinerary");
            }
            if (parent.getParentId() != null) {
                throw new BadRequestException("only one-level replies are supported");
            }
        }

        CommunityComment comment = new CommunityComment();
        comment.setItineraryId(entity.getId());
        comment.setUserId(userId);
        comment.setParentId(parentId);
        comment.setContent(content);
        communityCommentMapper.insert(comment);
        comment = communityCommentMapper.selectById(comment.getId());

        User author = userMapper.selectById(userId);
        return toCommunityComment(comment, author, userId, false, false);
    }

    /**
     * 根据 userId、itineraryId 创建点赞关系并刷新社区详情。
     */
    @Transactional
    public CommunityItineraryDetailVO like(Long userId, Long itineraryId) {
        if (userId == null) {
            throw new BadRequestException("login is required");
        }

        SavedItinerary entity = savedItineraryRepository.requirePublic(itineraryId);
        try {
            CommunityLike like = new CommunityLike();
            like.setItineraryId(entity.getId());
            like.setUserId(userId);
            communityLikeMapper.insert(like);
        } catch (DuplicateKeyException ignore) {
            // idempotent
        }
        return communityItineraryQueryService.getPublicDetail(entity.getId(), userId);
    }

    /**
     * 根据 userId、itineraryId 删除点赞关系并刷新社区详情。
     */
    @Transactional
    public CommunityItineraryDetailVO unlike(Long userId, Long itineraryId) {
        if (userId == null) {
            throw new BadRequestException("login is required");
        }

        SavedItinerary entity = savedItineraryRepository.requirePublic(itineraryId);
        QueryWrapper<CommunityLike> wrapper = new QueryWrapper<>();
        wrapper.eq("itinerary_id", entity.getId()).eq("user_id", userId);
        communityLikeMapper.delete(wrapper);
        return communityItineraryQueryService.getPublicDetail(entity.getId(), userId);
    }

    /**
     * 根据 userId、itineraryId 删除或标记删除对应业务记录。
     */
    @Transactional
    public void deletePost(Long userId, Long itineraryId) {
        SavedItinerary entity = savedItineraryRepository.requireOwnedForUpdate(userId, itineraryId);
        markPostDeleted(entity, userId);
        savedItineraryRepository.saveOrUpdate(entity);
    }

    /**
     * 校验行程作者或管理员权限后，把指定评论设为置顶评论。
     */
    @Transactional
    public CommunityItineraryDetailVO pinComment(Long userId, Long itineraryId, Long commentId) {
        SavedItinerary entity = savedItineraryRepository.requireOwnedForUpdate(userId, itineraryId);
        if (!Integer.valueOf(1).equals(entity.getIsPublic()) || Integer.valueOf(1).equals(entity.getIsDeleted())) {
            throw new BadRequestException("only public posts can pin comments");
        }
        CommunityComment comment = communityCommentMapper.selectById(commentId);
        if (comment == null || !Objects.equals(comment.getItineraryId(), entity.getId())) {
            throw new BadRequestException("comment does not belong to the itinerary");
        }
        if (comment.getParentId() != null) {
            throw new BadRequestException("only root comments can be pinned");
        }

        entity.setPinnedCommentId(comment.getId());
        savedItineraryRepository.saveOrUpdate(entity);
        return communityItineraryQueryService.getPublicDetail(entity.getId(), userId);
    }

    /**
     * 把公开行程标记为社区删除，保留用户个人行程记录。
     */
    public void markPostDeleted(SavedItinerary entity, Long actorUserId) {
        entity.setIsDeleted(1);
        entity.setDeletedAt(LocalDateTime.now());
        entity.setDeletedBy(actorUserId);
        entity.setIsPublic(0);
        entity.setIsGlobalPinned(0);
        entity.setGlobalPinnedAt(null);
        entity.setGlobalPinnedBy(null);
        entity.setPinnedCommentId(null);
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
     * 把 comment、author、currentUserId、pinned、canPin 转换成 Controller 或前端需要的返回对象。
     */
    private CommunityCommentVO toCommunityComment(CommunityComment comment,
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
        vo.setCanPin(canPin && comment.getParentId() == null);
        return vo;
    }

    /**
     * 规范化 content，去除空白、非法值或重复项，保证后续逻辑输入稳定。
     */
    private String normalizeCommentContent(String content) {
        if (!StringUtils.hasText(content)) {
            return null;
        }
        String value = content.trim();
        return value.length() > 300 ? value.substring(0, 300) : value;
    }
}

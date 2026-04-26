package com.citytrip.service.impl;

import com.citytrip.model.dto.CommunityCommentReqDTO;
import com.citytrip.model.dto.FavoriteReqDTO;
import com.citytrip.model.dto.GenerateReqDTO;
import com.citytrip.model.dto.PublicStatusReqDTO;
import com.citytrip.model.dto.SaveItineraryReqDTO;
import com.citytrip.model.dto.SegmentTravelReqDTO;
import com.citytrip.model.vo.CommunityCommentVO;
import com.citytrip.model.vo.CommunityItineraryDetailVO;
import com.citytrip.model.vo.CommunityItineraryPageVO;
import com.citytrip.model.vo.ItinerarySummaryVO;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.ItineraryService;
import com.citytrip.service.application.community.CommunityInteractionService;
import com.citytrip.service.application.community.CommunityItineraryQueryService;
import com.citytrip.service.application.itinerary.GenerateItineraryUseCase;
import com.citytrip.service.application.itinerary.ItinerarySegmentTravelUseCase;
import com.citytrip.service.application.itinerary.ItineraryQueryService;
import com.citytrip.service.application.itinerary.SavedItineraryCommandService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 行程门面服务实现，把 Controller 请求分发到生成、查询、命令、社区互动和交通计算用例。
 */
@Service
public class ItineraryServiceImpl implements ItineraryService {

    private final GenerateItineraryUseCase generateItineraryUseCase;
    private final ItinerarySegmentTravelUseCase itinerarySegmentTravelUseCase;
    private final ItineraryQueryService itineraryQueryService;
    private final SavedItineraryCommandService savedItineraryCommandService;
    private final CommunityItineraryQueryService communityItineraryQueryService;
    private final CommunityInteractionService communityInteractionService;

    /**
     * 接收 generateItineraryUseCase、itinerarySegmentTravelUseCase、itineraryQueryService、savedItineraryCommandService、communityItineraryQueryService、communityInteractionService 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    public ItineraryServiceImpl(GenerateItineraryUseCase generateItineraryUseCase,
                                ItinerarySegmentTravelUseCase itinerarySegmentTravelUseCase,
                                ItineraryQueryService itineraryQueryService,
                                SavedItineraryCommandService savedItineraryCommandService,
                                CommunityItineraryQueryService communityItineraryQueryService,
                                CommunityInteractionService communityInteractionService) {
        this.generateItineraryUseCase = generateItineraryUseCase;
        this.itinerarySegmentTravelUseCase = itinerarySegmentTravelUseCase;
        this.itineraryQueryService = itineraryQueryService;
        this.savedItineraryCommandService = savedItineraryCommandService;
        this.communityItineraryQueryService = communityItineraryQueryService;
        this.communityInteractionService = communityInteractionService;
    }

    /**
     * 接收当前用户 ID 和规划请求，调用生成用例创建路线并保存为用户行程。
     */
    @Override
    public ItineraryVO generateUserItinerary(Long userId, GenerateReqDTO req) {
        return generateItineraryUseCase.generate(userId, req);
    }

    /**
     * 根据 userId 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public ItineraryVO getLatestItinerary(Long userId) {
        return itineraryQueryService.getLatest(userId);
    }

    /**
     * 根据 userId、itineraryId 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public ItineraryVO getItinerary(Long userId, Long itineraryId) {
        return itineraryQueryService.get(userId, itineraryId);
    }

    /**
     * 接收用户选择的出行方式和段索引，重新计算对应路线段并保存更新后的行程。
     */
    @Override
    public ItineraryVO calculateSegmentTravel(Long userId, Long itineraryId, Integer segmentIndex) {
        return itinerarySegmentTravelUseCase.calculate(userId, itineraryId, segmentIndex);
    }

    /**
     * 接收用户选择的出行方式和段索引，重新计算对应路线段并保存更新后的行程。
     */
    @Override
    public ItineraryVO calculateSegmentTravel(Long userId, Long itineraryId, Integer segmentIndex, SegmentTravelReqDTO req) {
        return itinerarySegmentTravelUseCase.calculate(userId, itineraryId, segmentIndex, req);
    }

    /**
     * 根据 userId、favoriteOnly、limit 查询列表数据，并按业务需要排序或分页。
     */
    @Override
    public List<ItinerarySummaryVO> listItineraries(Long userId, boolean favoriteOnly, Integer limit) {
        return itineraryQueryService.list(userId, favoriteOnly, limit);
    }

    /**
     * 根据 userId、type、limit 查询列表数据，并按业务需要排序或分页。
     */
    @Override
    public List<ItinerarySummaryVO> listProfileItineraries(Long userId, String type, Integer limit) {
        return itineraryQueryService.listProfile(userId, type, limit);
    }

    /**
     * 根据 page、size 查询列表数据，并按业务需要排序或分页。
     */
    @Override
    public CommunityItineraryPageVO listCommunityItineraries(int page, int size) {
        return communityItineraryQueryService.listPublic(page, size);
    }

    /**
     * 根据 page、size、sort、currentUserId 查询列表数据，并按业务需要排序或分页。
     */
    @Override
    public CommunityItineraryPageVO listCommunityItineraries(int page, int size, String sort, Long currentUserId) {
        return communityItineraryQueryService.listPublic(page, size, sort, currentUserId);
    }

    /**
     * 根据 itineraryId、currentUserId 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    public CommunityItineraryDetailVO getCommunityItinerary(Long itineraryId, Long currentUserId) {
        return communityItineraryQueryService.getPublicDetail(itineraryId, currentUserId);
    }

    /**
     * 根据 itineraryId、currentUserId 查询列表数据，并按业务需要排序或分页。
     */
    @Override
    public List<CommunityCommentVO> listCommunityComments(Long itineraryId, Long currentUserId) {
        return communityInteractionService.listComments(itineraryId, currentUserId);
    }

    /**
     * 把评论请求转交社区互动服务，写入评论后返回前端需要的 CommunityCommentVO。
     */
    @Override
    public CommunityCommentVO addCommunityComment(Long userId, Long itineraryId, CommunityCommentReqDTO req) {
        return communityInteractionService.addComment(userId, itineraryId, req);
    }

    /**
     * 根据 userId、itineraryId 创建点赞关系并刷新社区详情。
     */
    @Override
    public CommunityItineraryDetailVO likeCommunityItinerary(Long userId, Long itineraryId) {
        return communityInteractionService.like(userId, itineraryId);
    }

    /**
     * 根据 userId、itineraryId 删除点赞关系并刷新社区详情。
     */
    @Override
    public CommunityItineraryDetailVO unlikeCommunityItinerary(Long userId, Long itineraryId) {
        return communityInteractionService.unlike(userId, itineraryId);
    }

    /**
     * 把置顶评论请求转交社区互动服务，返回刷新后的公开行程详情。
     */
    @Override
    public CommunityItineraryDetailVO pinCommunityComment(Long userId, Long itineraryId, Long commentId) {
        return communityInteractionService.pinComment(userId, itineraryId, commentId);
    }

    /**
     * 根据 userId、itineraryId 删除或标记删除对应业务记录。
     */
    @Override
    public void deleteCommunityPost(Long userId, Long itineraryId) {
        communityInteractionService.deletePost(userId, itineraryId);
    }

    /**
     * 根据 userId、itineraryId、req 把行程标记为收藏并保存展示元数据。
     */
    @Override
    public ItineraryVO favoriteItinerary(Long userId, Long itineraryId, FavoriteReqDTO req) {
        return savedItineraryCommandService.favorite(userId, itineraryId, req);
    }

    /**
     * 保存 userId、req 对应的业务数据，并返回持久化后的结果。
     */
    @Override
    public ItineraryVO saveCommunityItinerary(Long userId, SaveItineraryReqDTO req) {
        return savedItineraryCommandService.saveFromPublic(userId, req);
    }

    /**
     * 根据 userId、itineraryId 取消收藏标记但保留行程记录。
     */
    @Override
    public void unfavoriteItinerary(Long userId, Long itineraryId) {
        savedItineraryCommandService.unfavorite(userId, itineraryId);
    }

    /**
     * 根据 userId、itineraryId、req 更新已有业务记录，并返回最新状态。
     */
    @Override
    public ItineraryVO updatePublicStatus(Long userId, Long itineraryId, PublicStatusReqDTO req) {
        return savedItineraryCommandService.updatePublicStatus(userId, itineraryId, req);
    }
}

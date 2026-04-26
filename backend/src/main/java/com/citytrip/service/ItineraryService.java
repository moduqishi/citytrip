package com.citytrip.service;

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

import java.util.List;

/**
 * 行程聚合服务接口，统一暴露路线生成、行程查询、收藏公开、社区互动和分段交通计算能力。
 */
public interface ItineraryService {
    /**
     * 接收当前用户 ID 和规划请求，调用生成用例创建路线并保存为用户行程。
     */
    ItineraryVO generateUserItinerary(Long userId, GenerateReqDTO req);

    /**
     * 根据 userId 读取业务数据，返回给调用方继续组装页面结果。
     */
    ItineraryVO getLatestItinerary(Long userId);

    /**
     * 根据 userId、itineraryId 读取业务数据，返回给调用方继续组装页面结果。
     */
    ItineraryVO getItinerary(Long userId, Long itineraryId);

    /**
     * 接收用户选择的出行方式和段索引，重新计算对应路线段并保存更新后的行程。
     */
    default ItineraryVO calculateSegmentTravel(Long userId, Long itineraryId, Integer segmentIndex) {
        return calculateSegmentTravel(userId, itineraryId, segmentIndex, null);
    }

    /**
     * 接收用户选择的出行方式和段索引，重新计算对应路线段并保存更新后的行程。
     */
    ItineraryVO calculateSegmentTravel(Long userId, Long itineraryId, Integer segmentIndex, SegmentTravelReqDTO req);

    /**
     * 根据 userId、favoriteOnly、limit 查询列表数据，并按业务需要排序或分页。
     */
    List<ItinerarySummaryVO> listItineraries(Long userId, boolean favoriteOnly, Integer limit);

    /**
     * 根据 userId、type、limit 查询列表数据，并按业务需要排序或分页。
     */
    List<ItinerarySummaryVO> listProfileItineraries(Long userId, String type, Integer limit);

    /**
     * 根据 page、size 查询列表数据，并按业务需要排序或分页。
     */
    CommunityItineraryPageVO listCommunityItineraries(int page, int size);

    /**
     * 根据 page、size、sort、currentUserId 查询列表数据，并按业务需要排序或分页。
     */
    CommunityItineraryPageVO listCommunityItineraries(int page, int size, String sort, Long currentUserId);

    /**
     * 根据 itineraryId、currentUserId 读取业务数据，返回给调用方继续组装页面结果。
     */
    CommunityItineraryDetailVO getCommunityItinerary(Long itineraryId, Long currentUserId);

    /**
     * 根据 itineraryId、currentUserId 查询列表数据，并按业务需要排序或分页。
     */
    List<CommunityCommentVO> listCommunityComments(Long itineraryId, Long currentUserId);

    /**
     * 接收用户 ID、公开行程 ID 和评论内容，新增评论后返回带作者信息的评论 VO。
     */
    CommunityCommentVO addCommunityComment(Long userId, Long itineraryId, CommunityCommentReqDTO req);

    /**
     * 根据 userId、itineraryId 创建点赞关系并刷新社区详情。
     */
    CommunityItineraryDetailVO likeCommunityItinerary(Long userId, Long itineraryId);

    /**
     * 根据 userId、itineraryId 删除点赞关系并刷新社区详情。
     */
    CommunityItineraryDetailVO unlikeCommunityItinerary(Long userId, Long itineraryId);

    /**
     * 接收用户 ID、公开行程 ID 和评论 ID，校验权限后置顶该评论并返回行程详情。
     */
    CommunityItineraryDetailVO pinCommunityComment(Long userId, Long itineraryId, Long commentId);

    /**
     * 根据 userId、itineraryId 删除或标记删除对应业务记录。
     */
    void deleteCommunityPost(Long userId, Long itineraryId);

    /**
     * 根据 userId、itineraryId、req 把行程标记为收藏并保存展示元数据。
     */
    ItineraryVO favoriteItinerary(Long userId, Long itineraryId, FavoriteReqDTO req);

    /**
     * 保存 userId、req 对应的业务数据，并返回持久化后的结果。
     */
    ItineraryVO saveCommunityItinerary(Long userId, SaveItineraryReqDTO req);

    /**
     * 根据 userId、itineraryId 取消收藏标记但保留行程记录。
     */
    void unfavoriteItinerary(Long userId, Long itineraryId);

    /**
     * 根据 userId、itineraryId、req 更新已有业务记录，并返回最新状态。
     */
    ItineraryVO updatePublicStatus(Long userId, Long itineraryId, PublicStatusReqDTO req);
}

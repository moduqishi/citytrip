package com.citytrip.controller;

import com.citytrip.annotation.LoginRequired;
import com.citytrip.common.BaseContext;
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
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 行程核心接口，接收路线生成、收藏、公开、评论、点赞和分段交通计算请求，并转交 ItineraryService。
 */
@RestController
@RequestMapping("/api/itineraries")
public class ItineraryController {

    private static final Logger log = LoggerFactory.getLogger(ItineraryController.class);

    private final ItineraryService itineraryService;

    /**
     * 接收 itineraryService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public ItineraryController(ItineraryService itineraryService) {
        this.itineraryService = itineraryService;
    }

    /**
     * 接收 GenerateReqDTO 路线规划条件，读取当前用户 ID，调用 ItineraryService.generateUserItinerary 生成并保存行程。
     */
    @LoginRequired
    @PostMapping
    public ResponseEntity<ItineraryVO> createItinerary(@Valid @RequestBody GenerateReqDTO req) {
        ItineraryVO vo = itineraryService.generateUserItinerary(BaseContext.getCurrentUserId(), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(vo);
    }

    /**
     * 接收规划页提交的城市、日期、预算、主题和必去点，调用 ItineraryService.generateUserItinerary 返回完整路线。
     */
    @LoginRequired
    @PostMapping("/generate")
    public ResponseEntity<ItineraryVO> generateItinerary(@Valid @RequestBody GenerateReqDTO req) {
        Long userId = BaseContext.getCurrentUserId();
        log.info("planner generate request received, userId={}, cityName={}, tripDays={}, budgetLevel={}, totalBudget={}, themes={}, tripDate={}, startTime={}, endTime={}",
                userId,
                req == null ? null : req.getCityName(),
                req == null ? null : req.getTripDays(),
                req == null ? null : req.getBudgetLevel(),
                req == null ? null : req.getTotalBudget(),
                req == null ? null : req.getThemes(),
                req == null ? null : req.getTripDate(),
                req == null ? null : req.getStartTime(),
                req == null ? null : req.getEndTime());

        ItineraryVO vo = itineraryService.generateUserItinerary(userId, req);

        log.info("planner generate request completed, userId={}, itineraryId={}, nodeCount={}, totalDuration={}, totalCost={}",
                userId,
                vo == null ? null : vo.getId(),
                vo == null || vo.getNodes() == null ? 0 : vo.getNodes().size(),
                vo == null ? null : vo.getTotalDuration(),
                vo == null ? null : vo.getTotalCost());

        return ResponseEntity.ok(vo);
    }

    /**
     * 接收 favorite 和 limit 参数，按当前用户查询个人行程或收藏行程摘要列表。
     */
    @LoginRequired
    @GetMapping
    public List<ItinerarySummaryVO> listItineraries(@RequestParam(value = "favorite", defaultValue = "false") boolean favorite,
                                                    @RequestParam(value = "limit", required = false) Integer limit) {
        return itineraryService.listItineraries(BaseContext.getCurrentUserId(), favorite, limit);
    }

    /**
     * 接收社区列表分页、排序和排序参数，返回公开行程分页。
     */
    @GetMapping("/community")
    public CommunityItineraryPageVO listCommunityItineraries(@RequestParam(value = "page", defaultValue = "1") Integer page,
                                                             @RequestParam(value = "size", defaultValue = "12") Integer size,
                                                             @RequestParam(value = "sort", defaultValue = "latest") String sort) {
        return itineraryService.listCommunityItineraries(
                page == null ? 1 : page,
                size == null ? 12 : size,
                sort,
                BaseContext.getCurrentUserId()
        );
    }

    /**
     * 接收公开行程 ID，查询详情并带回当前用户是否已点赞、可管理等状态。
     */
    @GetMapping("/community/{id}")
    public CommunityItineraryDetailVO getCommunityItinerary(@PathVariable("id") Long id) {
        return itineraryService.getCommunityItinerary(id, BaseContext.getCurrentUserId());
    }

    /**
     * 接收公开行程 ID，查询该行程评论列表并补齐作者信息。
     */
    @GetMapping("/community/{id}/comments")
    public List<CommunityCommentVO> listCommunityComments(@PathVariable("id") Long id) {
        return itineraryService.listCommunityComments(id, BaseContext.getCurrentUserId());
    }

    /**
     * 接收公开行程 ID 和 CommunityCommentReqDTO 评论内容，写入评论并返回新评论。
     */
    @LoginRequired
    @PostMapping("/community/{id}/comments")
    public ResponseEntity<CommunityCommentVO> addCommunityComment(@PathVariable("id") Long id,
                                                                  @Valid @RequestBody CommunityCommentReqDTO req) {
        CommunityCommentVO comment = itineraryService.addCommunityComment(BaseContext.getCurrentUserId(), id, req);
        return ResponseEntity.status(HttpStatus.CREATED).body(comment);
    }

    /**
     * 接收公开行程 ID 和评论 ID，把该评论设为当前公开行程的置顶评论。
     */
    @LoginRequired
    @PatchMapping("/community/{id}/comments/{commentId}/pin")
    public CommunityItineraryDetailVO pinCommunityComment(@PathVariable("id") Long id,
                                                          @PathVariable("commentId") Long commentId) {
        return itineraryService.pinCommunityComment(BaseContext.getCurrentUserId(), id, commentId);
    }

    /**
     * 接收公开内容 ID，校验所有者或管理员权限后删除社区公开内容。
     */
    @LoginRequired
    @DeleteMapping("/community/{id}")
    public ResponseEntity<Void> deleteCommunityPost(@PathVariable("id") Long id) {
        itineraryService.deleteCommunityPost(BaseContext.getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 接收公开行程 ID，为当前用户创建点赞关系并返回刷新后的详情。
     */
    @LoginRequired
    @PostMapping("/community/{id}/like")
    public CommunityItineraryDetailVO likeCommunityItinerary(@PathVariable("id") Long id) {
        return itineraryService.likeCommunityItinerary(BaseContext.getCurrentUserId(), id);
    }

    /**
     * 接收公开行程 ID，删除当前用户点赞关系并返回刷新后的详情。
     */
    @LoginRequired
    @DeleteMapping("/community/{id}/like")
    public CommunityItineraryDetailVO unlikeCommunityItinerary(@PathVariable("id") Long id) {
        return itineraryService.unlikeCommunityItinerary(BaseContext.getCurrentUserId(), id);
    }

    /**
     * 接收 SaveItineraryReqDTO，把公开行程复制到当前用户个人行程库。
     */
    @LoginRequired
    @PostMapping("/save")
    public ResponseEntity<ItineraryVO> saveCommunityItinerary(@Valid @RequestBody SaveItineraryReqDTO req) {
        ItineraryVO vo = itineraryService.saveCommunityItinerary(BaseContext.getCurrentUserId(), req);
        return ResponseEntity.status(HttpStatus.CREATED).body(vo);
    }

    /**
     * 接收个人行程 ID，按当前用户所有权读取完整 ItineraryVO。
     */
    @LoginRequired
    @GetMapping("/{id}")
    public ItineraryVO getItinerary(@PathVariable("id") Long id) {
        return itineraryService.getItinerary(BaseContext.getCurrentUserId(), id);
    }

    /**
     * 接收行程 ID、段索引和 SegmentTravelReqDTO 出行方式，调用服务重新计算该段交通。
     */
    @LoginRequired
    @PostMapping("/{id}/segments/{segmentIndex}/travel")
    public ItineraryVO calculateSegmentTravel(@PathVariable("id") Long id,
                                              @PathVariable("segmentIndex") Integer segmentIndex,
                                              @RequestBody(required = false) SegmentTravelReqDTO req) {
        return itineraryService.calculateSegmentTravel(BaseContext.getCurrentUserId(), id, segmentIndex, req);
    }

    /**
     * REST 风格别名：把某一段路线的交通估算作为子资源更新，兼容答辩中的接口规范说明。
     */
    @LoginRequired
    @PutMapping("/{id}/segments/{segmentIndex}/route-estimate")
    public ItineraryVO updateSegmentRouteEstimate(@PathVariable("id") Long id,
                                                  @PathVariable("segmentIndex") Integer segmentIndex,
                                                  @RequestBody(required = false) SegmentTravelReqDTO req) {
        return itineraryService.calculateSegmentTravel(BaseContext.getCurrentUserId(), id, segmentIndex, req);
    }

    /**
     * 接收行程 ID 和可选 FavoriteReqDTO，把个人行程标记为收藏并保存展示元数据。
     */
    @LoginRequired
    @PutMapping({"/{id}/favorite", "/{id}/favorite-state"})
    public ItineraryVO favoriteItinerary(@PathVariable("id") Long id,
                                         @Valid @RequestBody(required = false) FavoriteReqDTO req) {
        return itineraryService.favoriteItinerary(BaseContext.getCurrentUserId(), id, req);
    }

    /**
     * 接收行程 ID，取消当前用户对该行程的收藏状态。
     */
    @LoginRequired
    @DeleteMapping({"/{id}/favorite", "/{id}/favorite-state"})
    public ResponseEntity<Void> unfavoriteItinerary(@PathVariable("id") Long id) {
        itineraryService.unfavoriteItinerary(BaseContext.getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 接收行程 ID 和 PublicStatusReqDTO，更新公开状态、标题、封面、主题和分享说明。
     */
    @LoginRequired
    @PatchMapping({"/{id}/public", "/{id}/publication"})
    public ItineraryVO updatePublicStatus(@PathVariable("id") Long id,
                                          @Valid @RequestBody(required = false) PublicStatusReqDTO req) {
        return itineraryService.updatePublicStatus(BaseContext.getCurrentUserId(), id, req);
    }
}

package com.citytrip.controller;

import com.citytrip.annotation.LoginRequired;
import com.citytrip.common.BaseContext;
import com.citytrip.model.dto.CommunityCommentReqDTO;
import com.citytrip.model.dto.SaveItineraryReqDTO;
import com.citytrip.model.vo.CommunityCommentVO;
import com.citytrip.model.vo.CommunityItineraryDetailVO;
import com.citytrip.model.vo.CommunityItineraryPageVO;
import com.citytrip.model.vo.ItineraryVO;
import com.citytrip.service.ItineraryService;
import jakarta.validation.Valid;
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
 * 社区公开行程浏览接口，提供公开路线列表和详情查询。
 */
@RestController
@RequestMapping("/api/community")
public class CommunityController {

    private final ItineraryService itineraryService;

    /**
     * 接收 itineraryService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public CommunityController(ItineraryService itineraryService) {
        this.itineraryService = itineraryService;
    }

    /**
     * 接收社区列表分页、排序和排序参数，返回公开行程分页。
     */
    @GetMapping("/itineraries")
    public CommunityItineraryPageVO listCommunityItineraries(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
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
    @GetMapping("/itineraries/{id}")
    public CommunityItineraryDetailVO getCommunityItinerary(@PathVariable("id") Long id) {
        return itineraryService.getCommunityItinerary(id, BaseContext.getCurrentUserId());
    }

    /**
     * REST 风格别名：把公开行程评论作为公开行程的子资源读取。
     */
    @GetMapping("/itineraries/{id}/comments")
    public List<CommunityCommentVO> listCommunityComments(@PathVariable("id") Long id) {
        return itineraryService.listCommunityComments(id, BaseContext.getCurrentUserId());
    }

    /**
     * REST 风格别名：在公开行程下创建评论资源。
     */
    @LoginRequired
    @PostMapping("/itineraries/{id}/comments")
    public ResponseEntity<CommunityCommentVO> addCommunityComment(@PathVariable("id") Long id,
                                                                  @Valid @RequestBody CommunityCommentReqDTO req) {
        CommunityCommentVO comment = itineraryService.addCommunityComment(BaseContext.getCurrentUserId(), id, req);
        return ResponseEntity.status(HttpStatus.CREATED).body(comment);
    }

    /**
     * REST 风格别名：更新公开行程下某条评论的置顶状态。
     */
    @LoginRequired
    @PatchMapping("/itineraries/{id}/comments/{commentId}/pin-state")
    public CommunityItineraryDetailVO pinCommunityComment(@PathVariable("id") Long id,
                                                          @PathVariable("commentId") Long commentId) {
        return itineraryService.pinCommunityComment(BaseContext.getCurrentUserId(), id, commentId);
    }

    /**
     * REST 风格别名：创建当前用户对公开行程的点赞关系。
     */
    @LoginRequired
    @PutMapping("/itineraries/{id}/likes/current")
    public CommunityItineraryDetailVO likeCommunityItinerary(@PathVariable("id") Long id) {
        return itineraryService.likeCommunityItinerary(BaseContext.getCurrentUserId(), id);
    }

    /**
     * REST 风格别名：删除当前用户对公开行程的点赞关系。
     */
    @LoginRequired
    @DeleteMapping("/itineraries/{id}/likes/current")
    public CommunityItineraryDetailVO unlikeCommunityItinerary(@PathVariable("id") Long id) {
        return itineraryService.unlikeCommunityItinerary(BaseContext.getCurrentUserId(), id);
    }

    /**
     * REST 风格别名：把公开行程复制为当前用户的个人行程。
     */
    @LoginRequired
    @PostMapping("/itineraries/{id}/copies")
    public ResponseEntity<ItineraryVO> copyCommunityItinerary(@PathVariable("id") Long id,
                                                              @RequestBody(required = false) SaveItineraryReqDTO req) {
        SaveItineraryReqDTO actualReq = req == null ? new SaveItineraryReqDTO() : req;
        actualReq.setSourceItineraryId(id);
        ItineraryVO vo = itineraryService.saveCommunityItinerary(BaseContext.getCurrentUserId(), actualReq);
        return ResponseEntity.status(HttpStatus.CREATED).body(vo);
    }

    /**
     * REST 风格别名：删除当前用户可管理的公开行程资源。
     */
    @LoginRequired
    @DeleteMapping("/itineraries/{id}")
    public ResponseEntity<Void> deleteCommunityItinerary(@PathVariable("id") Long id) {
        itineraryService.deleteCommunityPost(BaseContext.getCurrentUserId(), id);
        return ResponseEntity.noContent().build();
    }
}

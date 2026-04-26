package com.citytrip.controller;

import com.citytrip.annotation.LoginRequired;
import com.citytrip.common.Result;
import com.citytrip.model.dto.CommunityPostReqDTO;
import com.citytrip.model.vo.CommunityPostVO;
import com.citytrip.service.CommunityPostService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 社区帖子接口，接收帖子发布、编辑、删除、列表和详情查询请求。
 */
@RestController
@RequestMapping("/api/community/posts")
public class CommunityPostController {

    private final CommunityPostService communityPostService;

    /**
     * 接收 communityPostService 服务依赖并保存，后续接口方法通过它转发前端请求。
     */
    public CommunityPostController(CommunityPostService communityPostService) {
        this.communityPostService = communityPostService;
    }

    /** 发布帖子 — 需登录 */
    @LoginRequired
    @PostMapping
    public Result<CommunityPostVO> createPost(@Valid @RequestBody CommunityPostReqDTO req) {
        return communityPostService.createPost(req);
    }

    /** 逻辑删除帖子 — 需登录（作者或管理员） */
    @LoginRequired
    @DeleteMapping("/{id}")
    public Result<Void> deletePost(@PathVariable("id") Long id) {
        return communityPostService.deletePost(id);
    }

    /** 编辑帖子 — 需登录（仅作者本人） */
    @LoginRequired
    @PutMapping("/{id}")
    public Result<CommunityPostVO> updatePost(@PathVariable("id") Long id,
                                              @Valid @RequestBody CommunityPostReqDTO req) {
        return communityPostService.updatePost(id, req);
    }

    /** 分页获取帖子列表 — 放行，无需登录 */
    @GetMapping({"", "/list"})
    public Result<List<CommunityPostVO>> listPosts(
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "12") Integer size,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "itineraryId", required = false) Long itineraryId) {
        return communityPostService.listPosts(page, size, keyword, itineraryId);
    }

    /** 帖子详情 — 放行，浏览量+1 */
    @GetMapping("/{id}")
    public Result<CommunityPostVO> getPostDetail(@PathVariable("id") Long id) {
        return communityPostService.getPostDetail(id);
    }
}

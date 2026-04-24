package com.citytrip.service;

import com.citytrip.common.Result;
import com.citytrip.model.dto.CommunityPostReqDTO;
import com.citytrip.model.vo.CommunityPostVO;

import java.util.List;

/**
 * 社区帖子服务接口，定义帖子发布、修改、删除、列表和详情查询能力。
 */
public interface CommunityPostService {

    /** 发帖 */
    Result<CommunityPostVO> createPost(CommunityPostReqDTO req);

    /** 逻辑删除帖子（作者本人或管理员） */
    Result<Void> deletePost(Long postId);

    /** 分页查询帖子列表 */
    Result<List<CommunityPostVO>> listPosts(Integer page, Integer size, String keyword, Long itineraryId);

    /** 查看帖子详情（含浏览量+1） */
    Result<CommunityPostVO> getPostDetail(Long postId);

    /** 编辑帖子（仅作者本人） */
    Result<CommunityPostVO> updatePost(Long postId, CommunityPostReqDTO req);
}

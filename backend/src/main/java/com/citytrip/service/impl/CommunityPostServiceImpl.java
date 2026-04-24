package com.citytrip.service.impl;

import com.citytrip.common.BaseContext;
import com.citytrip.common.BadRequestException;
import com.citytrip.common.NotFoundException;
import com.citytrip.common.Result;
import com.citytrip.mapper.CommunityPostMapper;
import com.citytrip.mapper.UserMapper;
import com.citytrip.model.dto.CommunityPostReqDTO;
import com.citytrip.model.entity.CommunityPost;
import com.citytrip.model.entity.User;
import com.citytrip.model.vo.CommunityPostVO;
import com.citytrip.service.CommunityPostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 社区帖子服务实现，校验登录用户后维护帖子内容并转换为前端 VO。
 */
@Service
public class CommunityPostServiceImpl implements CommunityPostService {

    private static final Logger log = LoggerFactory.getLogger(CommunityPostServiceImpl.class);

    private final CommunityPostMapper communityPostMapper;
    private final UserMapper userMapper;

    /**
     * 接收构造参数中的依赖组件并保存为成员变量，后续方法通过它们访问数据库、配置或外部接口。
     */
    public CommunityPostServiceImpl(CommunityPostMapper communityPostMapper,
                                     UserMapper userMapper) {
        this.communityPostMapper = communityPostMapper;
        this.userMapper = userMapper;
    }

    /**
     * 接收 req 创建新业务记录，并返回保存后的数据。
     */
    @Override
    @Transactional
    public Result<CommunityPostVO> createPost(CommunityPostReqDTO req) {
        Long currentUserId = BaseContext.getCurrentUserId();

        CommunityPost post = new CommunityPost();
        post.setUserId(currentUserId);
        post.setTitle(req.getTitle().trim());
        post.setContent(req.getContent().trim());
        post.setItineraryId(req.getItineraryId());
        post.setViewCount(0);
        post.setLikeCount(0);
        post.setIsDeleted(0);

        communityPostMapper.insert(post);
        log.info("User {} created community post id={}", currentUserId, post.getId());

        return Result.success(toVO(post, currentUserId));
    }

    /**
     * 根据 postId 删除或标记删除对应业务记录。
     */
    @Override
    @Transactional
    public Result<Void> deletePost(Long postId) {
        Long currentUserId = BaseContext.getCurrentUserId();
        Integer currentUserRole = BaseContext.getCurrentUserRole();

        CommunityPost post = communityPostMapper.selectById(postId);
        if (post == null || post.getIsDeleted() == 1) {
            throw new NotFoundException("帖子不存在或已被删除");
        }

        // 仅作者本人（userId匹配）或管理员（role=1）可删除
        if (!post.getUserId().equals(currentUserId) && (currentUserRole == null || currentUserRole != 1)) {
            throw new BadRequestException("无权删除该帖子");
        }

        post.setIsDeleted(1);
        communityPostMapper.updateById(post);
        log.info("User {} deleted community post id={}", currentUserId, postId);

        return Result.success();
    }

    /**
     * 根据 page、size、keyword、itineraryId 查询列表数据，并按业务需要排序或分页。
     */
    @Override
    public Result<List<CommunityPostVO>> listPosts(Integer page, Integer size, String keyword, Long itineraryId) {
        Long currentUserId = BaseContext.getCurrentUserId();

        int pageNum = page == null || page < 1 ? 1 : page;
        int pageSize = size == null || size < 1 ? 12 : Math.min(size, 50); // 最多50条/页
        long offset = (long) (pageNum - 1) * pageSize;

        List<CommunityPost> posts = communityPostMapper.selectPostPage(
                offset, (long) pageSize,
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                itineraryId);

        long total = communityPostMapper.countPosts(
                StringUtils.hasText(keyword) ? keyword.trim() : null,
                itineraryId);

        List<CommunityPostVO> voList = posts.stream()
                .map(p -> toVO(p, currentUserId))
                .collect(Collectors.toList());

        // 通过 Result.data 传递分页信息，VO 列表作为 data
        // 分页总数通过自定义扩展字段传递（兼容现有前端）
        return Result.success(voList);
    }

    /**
     * 根据 postId 读取业务数据，返回给调用方继续组装页面结果。
     */
    @Override
    @Transactional
    public Result<CommunityPostVO> getPostDetail(Long postId) {
        Long currentUserId = BaseContext.getCurrentUserId();

        CommunityPost post = communityPostMapper.selectById(postId);
        if (post == null || post.getIsDeleted() == 1) {
            throw new NotFoundException("帖子不存在或已被删除");
        }

        // 浏览量+1
        communityPostMapper.updateViewCount(postId);
        post.setViewCount(post.getViewCount() + 1);

        return Result.success(toVO(post, currentUserId));
    }

    /**
     * 根据 postId、req 更新已有业务记录，并返回最新状态。
     */
    @Override
    @Transactional
    public Result<CommunityPostVO> updatePost(Long postId, CommunityPostReqDTO req) {
        Long currentUserId = BaseContext.getCurrentUserId();

        CommunityPost post = communityPostMapper.selectById(postId);
        if (post == null || post.getIsDeleted() == 1) {
            throw new NotFoundException("帖子不存在或已被删除");
        }

        if (!post.getUserId().equals(currentUserId)) {
            throw new BadRequestException("只能编辑自己的帖子");
        }

        post.setTitle(req.getTitle().trim());
        post.setContent(req.getContent().trim());
        if (req.getItineraryId() != null) {
            post.setItineraryId(req.getItineraryId());
        }

        communityPostMapper.updateById(post);
        log.info("User {} updated community post id={}", currentUserId, postId);

        return Result.success(toVO(post, currentUserId));
    }

    /**
     * 把 post、currentUserId 转换成 Controller 或前端需要的返回对象。
     */
    private CommunityPostVO toVO(CommunityPost post, Long currentUserId) {
        CommunityPostVO vo = new CommunityPostVO();
        vo.setId(post.getId());
        vo.setUserId(post.getUserId());
        vo.setTitle(post.getTitle());
        vo.setContent(post.getContent());
        vo.setItineraryId(post.getItineraryId());
        vo.setViewCount(post.getViewCount());
        vo.setLikeCount(post.getLikeCount());
        vo.setMine(currentUserId != null && currentUserId.equals(post.getUserId()));
        vo.setCreateTime(post.getCreateTime());
        vo.setUpdateTime(post.getUpdateTime());

        // 填充作者昵称
        if (post.getUserId() != null) {
            User author = userMapper.selectById(post.getUserId());
            vo.setAuthorNickname(author != null ? author.getNickname() : "未知用户");
        } else {
            vo.setAuthorNickname("未知用户");
        }

        return vo;
    }
}

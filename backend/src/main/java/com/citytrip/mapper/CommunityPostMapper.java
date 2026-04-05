package com.citytrip.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.citytrip.model.entity.CommunityPost;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * CommunityPost 表 Mapper。接口为空是因为继承 BaseMapper 后已具备按 ID 查询、新增、更新、删除和条件查询能力。
 */
@Mapper
public interface CommunityPostMapper extends BaseMapper<CommunityPost> {

    /**
     * 按 offset、size、keyword、itineraryId 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    List<CommunityPost> selectPostPage(@Param("offset") long offset,
    /**
     * 按 keyword、itineraryId 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
                                       @Param("size") long size,
                                       @Param("keyword") String keyword,
                                       @Param("itineraryId") Long itineraryId);

    long countPosts(@Param("keyword") String keyword,
    /**
     * 按 id 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
                    @Param("itineraryId") Long itineraryId);

    int updateViewCount(@Param("id") Long id);
}

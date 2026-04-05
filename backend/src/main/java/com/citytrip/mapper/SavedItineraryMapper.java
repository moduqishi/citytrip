package com.citytrip.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.citytrip.model.entity.SavedItinerary;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * SavedItinerary 表 Mapper。接口为空是因为继承 BaseMapper 后已具备按 ID 查询、新增、更新、删除和条件查询能力。
 */
@Mapper
public interface SavedItineraryMapper extends BaseMapper<SavedItinerary> {
    @Select("""
            select *
            from saved_itinerary
            where id = #{itineraryId} and user_id = #{userId}
            for update
            """)
    /**
     * 按 userId、itineraryId 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    SavedItinerary selectOwnedForUpdate(@Param("userId") Long userId, @Param("itineraryId") Long itineraryId);

    @Select("""
            select *
            from saved_itinerary
            where id = #{itineraryId}
            for update
            """)
    /**
     * 按 itineraryId 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    SavedItinerary selectByIdForUpdate(@Param("itineraryId") Long itineraryId);
}

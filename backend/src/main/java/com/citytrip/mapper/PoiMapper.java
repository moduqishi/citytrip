package com.citytrip.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.citytrip.model.entity.Poi;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * poi 表 Mapper，除 BaseMapper 通用 CRUD 外，还提供路线规划候选 POI 查询 SQL。
 */
@Mapper
public interface PoiMapper extends BaseMapper<Poi> {

    @Select("""
            select id, city_code, city_name, name, category, district, address, latitude, longitude, open_time, close_time,
                   closed_weekdays, temporarily_closed, status_note, status_source, status_updated_at,
                   avg_cost, stay_duration, indoor, night_available, rain_friendly, walking_level,
                   tags, suitable_for, description, priority_score, crowd_penalty
            from poi
            where id = #{poiId}
            limit 1
            """)
    /**
     * 按 poiId 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    Poi selectAdminPoiById(@Param("poiId") Long poiId);

    @Update("""
            update poi
            set temporarily_closed = #{temporarilyClosed},
                status_note = #{statusNote},
                status_source = 'admin',
                /**
                 * 按 当前对象状态 作为查询条件访问数据库，返回当前业务场景需要的数据。
                 */
                status_updated_at = now()
            where id = #{poiId}
            """)
    /**
     * 按 poiId、temporarilyClosed、statusNote 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    int updatePoiTemporaryStatus(@Param("poiId") Long poiId,
                                 @Param("temporarilyClosed") Integer temporarilyClosed,
                                 @Param("statusNote") String statusNote);

    @Delete("""
            delete from poi
            where id = #{poiId}
            """)
    /**
     * 按 poiId 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    int deleteAdminPoi(@Param("poiId") Long poiId);

    /**
     * 按 offset、size、name 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    List<Poi> selectAdminPoiPageRecords(@Param("offset") long offset,
    /**
     * 按 name 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
                                        @Param("size") long size,
                                        @Param("name") String name);

    long countAdminPois(@Param("name") String name);

    /**
     * 按天气、步行强度、城市编码和城市名称从 poi 表读取规划候选点。
     */
    List<Poi> selectPlanningCandidates(@Param("rainy") boolean rainy,
    /**
     * 按天气、步行强度、城市编码和城市名称从 poi 表读取规划候选点。
     */
                                       @Param("walkingLevel") String walkingLevel,
                                       @Param("cityCode") String cityCode,
                                       @Param("cityName") String cityName,
                                       @Param("limit") int limit);

    default List<Poi> selectPlanningCandidates(boolean rainy,
                                               String walkingLevel,
                                               int limit) {
        return selectPlanningCandidates(rainy, walkingLevel, null, null, limit);
    }

    /**
     * 按 keyword、cityCode、cityName、limit 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    List<Poi> searchByNameInCity(@Param("keyword") String keyword,
    /**
     * 按 poi 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
                                 @Param("cityCode") String cityCode,
                                 @Param("cityName") String cityName,
                                 @Param("limit") int limit);

    int insertAdminPoi(Poi poi);

    /**
     * 按 poi 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    int updateAdminPoi(Poi poi);
}

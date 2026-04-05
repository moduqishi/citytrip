package com.citytrip.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.citytrip.model.entity.UserBehaviorEvent;
import com.citytrip.model.query.UserPoiPreferenceStat;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * UserBehaviorEvent 表 Mapper。接口为空是因为继承 BaseMapper 后已具备按 ID 查询、新增、更新、删除和条件查询能力。
 */
@Mapper
public interface UserBehaviorEventMapper extends BaseMapper<UserBehaviorEvent> {

    @Select("""
            <script>
            SELECT pref.user_id AS userId,
                   pref.poi_id AS poiId,
                   pref.preference_score AS preferenceScore
            /**
             * 按 aggregated.user_id、aggregated.poi_id、ROUND(SUM(aggregated.preference_score)、e.user_id、COALESCE(e.poi_id、poi_id、COALESCE(e.interaction_weight、GREATEST(TIMESTAMPDIFF(DAY、e.event_time、NOW())、TIMESTAMPDIFF(DAY、e.event_time、aggregated.user_id、aggregated.poi_id 作为查询条件访问数据库，返回当前业务场景需要的数据。
             */
            FROM (
                SELECT aggregated.user_id,
                       aggregated.poi_id,
                       ROUND(SUM(aggregated.preference_score), 6) AS preference_score
                /**
                 * 按 e.user_id、COALESCE(e.poi_id、poi_id、COALESCE(e.interaction_weight、GREATEST(TIMESTAMPDIFF(DAY、e.event_time、NOW())、TIMESTAMPDIFF(DAY、e.event_time、#{recentDays} 作为查询条件访问数据库，返回当前业务场景需要的数据。
                 */
                FROM (
                    SELECT e.user_id,
                           COALESCE(e.poi_id, rnf.poi_id) AS poi_id,
                           (
                               COALESCE(e.interaction_weight, 1.0)
                               * CASE e.event_type
                                   WHEN 'favorite_add' THEN 1.60
                                   WHEN 'option_select' THEN 1.35
                                   WHEN 'public_status_update' THEN 1.45
                                   WHEN 'community_like' THEN 1.30
                                   WHEN 'community_comment' THEN 1.20
                                   ELSE 1.00
                                 END
                               * (1 / (1 + GREATEST(TIMESTAMPDIFF(DAY, e.event_time, NOW()), 0) / 30.0))
                           ) AS preference_score
                    FROM user_behavior_event e
                    LEFT JOIN route_node_fact rnf
                      ON e.poi_id IS NULL
                     AND e.itinerary_id IS NOT NULL
                     AND rnf.itinerary_id = e.itinerary_id
                     /**
                      * 按 e.itinerary_id 作为查询条件访问数据库，返回当前业务场景需要的数据。
                      */
                     AND rnf.plan_fact_id = (
                         /**
                          * 按 e.itinerary_id 作为查询条件访问数据库，返回当前业务场景需要的数据。
                          */
                         SELECT MAX(rnf2.plan_fact_id)
                         FROM route_node_fact rnf2
                         WHERE rnf2.itinerary_id = e.itinerary_id
                     )
                    WHERE e.user_id = #{userId}
                      AND e.success_flag = 1
                      AND e.user_id IS NOT NULL
                      AND e.event_time IS NOT NULL
                      /**
                       * 按 DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                       */
                      AND TIMESTAMPDIFF(DAY, e.event_time, NOW()) &lt;= #{recentDays}
                ) aggregated
                WHERE aggregated.poi_id IS NOT NULL
                GROUP BY aggregated.user_id, aggregated.poi_id
            ) pref
            ORDER BY pref.preference_score DESC, pref.poi_id ASC
            </script>
            """)
    /**
     * 按 userId、recentDays 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    List<UserPoiPreferenceStat> selectUserPoiPreferences(@Param("userId") Long userId,
                                                         @Param("recentDays") int recentDays);

    @Select("""
            <script>
            SELECT pref.user_id
            /**
             * 按 aggregated.user_id、aggregated.poi_id、ROUND(SUM(aggregated.preference_score)、e.user_id、COALESCE(e.poi_id、poi_id、COALESCE(e.interaction_weight、GREATEST(TIMESTAMPDIFF(DAY、e.event_time、NOW())、TIMESTAMPDIFF(DAY、e.event_time、aggregated.user_id、aggregated.poi_id 作为查询条件访问数据库，返回当前业务场景需要的数据。
             */
            FROM (
                SELECT aggregated.user_id,
                       aggregated.poi_id,
                       ROUND(SUM(aggregated.preference_score), 6) AS preference_score
                /**
                 * 按 e.user_id、COALESCE(e.poi_id、poi_id、COALESCE(e.interaction_weight、GREATEST(TIMESTAMPDIFF(DAY、e.event_time、NOW())、TIMESTAMPDIFF(DAY、e.event_time、#{recentDays} 作为查询条件访问数据库，返回当前业务场景需要的数据。
                 */
                FROM (
                    SELECT e.user_id,
                           COALESCE(e.poi_id, rnf.poi_id) AS poi_id,
                           (
                               COALESCE(e.interaction_weight, 1.0)
                               * CASE e.event_type
                                   WHEN 'favorite_add' THEN 1.60
                                   WHEN 'option_select' THEN 1.35
                                   WHEN 'public_status_update' THEN 1.45
                                   WHEN 'community_like' THEN 1.30
                                   WHEN 'community_comment' THEN 1.20
                                   ELSE 1.00
                                 END
                               * (1 / (1 + GREATEST(TIMESTAMPDIFF(DAY, e.event_time, NOW()), 0) / 30.0))
                           ) AS preference_score
                    FROM user_behavior_event e
                    LEFT JOIN route_node_fact rnf
                      ON e.poi_id IS NULL
                     AND e.itinerary_id IS NOT NULL
                     AND rnf.itinerary_id = e.itinerary_id
                     /**
                      * 按 TIMESTAMPDIFF(DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                      */
                     AND rnf.plan_fact_id = (
                         /**
                          * 按 TIMESTAMPDIFF(DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                          */
                         SELECT MAX(rnf2.plan_fact_id)
                         FROM route_node_fact rnf2
                         WHERE rnf2.itinerary_id = e.itinerary_id
                     )
                    WHERE e.success_flag = 1
                      AND e.user_id IS NOT NULL
                      AND e.event_time IS NOT NULL
                      /**
                       * 按 DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                       */
                      AND TIMESTAMPDIFF(DAY, e.event_time, NOW()) &lt;= #{recentDays}
                ) aggregated
                WHERE aggregated.poi_id IS NOT NULL
                GROUP BY aggregated.user_id, aggregated.poi_id
            ) pref
            WHERE pref.user_id != #{excludeUserId}
              AND pref.poi_id IN
              /**
               * 按 separator="、close=" 作为查询条件访问数据库，返回当前业务场景需要的数据。
               */
              <foreach collection="poiIds" item="poiId" open="(" separator="," close=")">
                  #{poiId}
              </foreach>
            GROUP BY pref.user_id
            /**
             * 按 pref.preference_score 作为查询条件访问数据库，返回当前业务场景需要的数据。
             */
            ORDER BY SUM(pref.preference_score) DESC, pref.user_id ASC
            LIMIT #{limit}
            </script>
            """)
    /**
     * 按 poiIds、excludeUserId、recentDays、limit 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    List<Long> selectSimilarUserIdsByPoiIds(@Param("poiIds") List<Long> poiIds,
                                            @Param("excludeUserId") Long excludeUserId,
                                            @Param("recentDays") int recentDays,
                                            @Param("limit") int limit);

    @Select("""
            <script>
            SELECT pref.user_id AS userId,
                   pref.poi_id AS poiId,
                   pref.preference_score AS preferenceScore
            /**
             * 按 aggregated.user_id、aggregated.poi_id、ROUND(SUM(aggregated.preference_score)、e.user_id、COALESCE(e.poi_id、poi_id、COALESCE(e.interaction_weight、GREATEST(TIMESTAMPDIFF(DAY、e.event_time、NOW())、TIMESTAMPDIFF(DAY、e.event_time、aggregated.user_id、aggregated.poi_id 作为查询条件访问数据库，返回当前业务场景需要的数据。
             */
            FROM (
                SELECT aggregated.user_id,
                       aggregated.poi_id,
                       ROUND(SUM(aggregated.preference_score), 6) AS preference_score
                /**
                 * 按 e.user_id、COALESCE(e.poi_id、poi_id、COALESCE(e.interaction_weight、GREATEST(TIMESTAMPDIFF(DAY、e.event_time、NOW())、TIMESTAMPDIFF(DAY、e.event_time、#{recentDays} 作为查询条件访问数据库，返回当前业务场景需要的数据。
                 */
                FROM (
                    SELECT e.user_id,
                           COALESCE(e.poi_id, rnf.poi_id) AS poi_id,
                           (
                               COALESCE(e.interaction_weight, 1.0)
                               * CASE e.event_type
                                   WHEN 'favorite_add' THEN 1.60
                                   WHEN 'option_select' THEN 1.35
                                   WHEN 'public_status_update' THEN 1.45
                                   WHEN 'community_like' THEN 1.30
                                   WHEN 'community_comment' THEN 1.20
                                   ELSE 1.00
                                 END
                               * (1 / (1 + GREATEST(TIMESTAMPDIFF(DAY, e.event_time, NOW()), 0) / 30.0))
                           ) AS preference_score
                    FROM user_behavior_event e
                    LEFT JOIN route_node_fact rnf
                      ON e.poi_id IS NULL
                     AND e.itinerary_id IS NOT NULL
                     AND rnf.itinerary_id = e.itinerary_id
                     /**
                      * 按 TIMESTAMPDIFF(DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                      */
                     AND rnf.plan_fact_id = (
                         /**
                          * 按 TIMESTAMPDIFF(DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                          */
                         SELECT MAX(rnf2.plan_fact_id)
                         FROM route_node_fact rnf2
                         WHERE rnf2.itinerary_id = e.itinerary_id
                     )
                    WHERE e.success_flag = 1
                      AND e.user_id IS NOT NULL
                      AND e.event_time IS NOT NULL
                      /**
                       * 按 DAY、e.event_time、NOW() 作为查询条件访问数据库，返回当前业务场景需要的数据。
                       */
                      AND TIMESTAMPDIFF(DAY, e.event_time, NOW()) &lt;= #{recentDays}
                ) aggregated
                WHERE aggregated.poi_id IS NOT NULL
                GROUP BY aggregated.user_id, aggregated.poi_id
            ) pref
            WHERE pref.user_id IN
              /**
               * 按 separator="、close=" 作为查询条件访问数据库，返回当前业务场景需要的数据。
               */
              <foreach collection="userIds" item="userId" open="(" separator="," close=")">
                  #{userId}
              </foreach>
              AND pref.poi_id IN
              /**
               * 按 separator="、close=" 作为查询条件访问数据库，返回当前业务场景需要的数据。
               */
              <foreach collection="poiIds" item="poiId" open="(" separator="," close=")">
                  #{poiId}
              </foreach>
            ORDER BY pref.user_id ASC, pref.preference_score DESC, pref.poi_id ASC
            </script>
            """)
    /**
     * 按 userIds、poiIds、recentDays 作为查询条件访问数据库，返回当前业务场景需要的数据。
     */
    List<UserPoiPreferenceStat> selectUserPoiPreferencesByUserIdsAndPoiIds(@Param("userIds") List<Long> userIds,
                                                                           @Param("poiIds") List<Long> poiIds,
                                                                           @Param("recentDays") int recentDays);
}


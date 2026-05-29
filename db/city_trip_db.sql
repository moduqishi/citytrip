-- ============================================================
-- 城市路线与社区分享管理系统 — 数据库初始化脚本
-- 适用于：MySQL 8.0+
-- 使用方式：source init.sql  或  mysql -u root -p < init.sql
-- ============================================================

-- 1. 创建数据库
CREATE DATABASE IF NOT EXISTS `city_trip_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE `city_trip_db`;

-- ============================================================
-- 2. 用户表（trip_user）
-- ============================================================
DROP TABLE IF EXISTS `trip_user`;
CREATE TABLE `trip_user` (
  `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
  `username`      VARCHAR(50)  NOT NULL COMMENT '登录用户名',
  `email`         VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
  `password_hash` VARCHAR(64)  NOT NULL COMMENT '密码哈希',
  `password_salt` VARCHAR(32)  NOT NULL COMMENT '密码盐值',
  `nickname`      VARCHAR(50)  NOT NULL COMMENT '显示昵称',
  `role`          TINYINT      NOT NULL DEFAULT 0 COMMENT '角色：0-普通用户 1-管理员',
  `status`        TINYINT      NOT NULL DEFAULT 1 COMMENT '状态：0-冻结 1-正常',
  `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY `uk_trip_user_username` (`username`),
  UNIQUE KEY `uk_trip_user_email`    (`email`)
) ENGINE=InnoDB COMMENT='系统用户表';

-- ============================================================
-- 3. POI 综合表（poi）
-- ============================================================
DROP TABLE IF EXISTS `poi`;
CREATE TABLE `poi` (
  `id`                BIGINT AUTO_INCREMENT PRIMARY KEY,
  `city_code`         VARCHAR(10)    DEFAULT NULL  COMMENT '城市编码（如CD）',
  `city_name`         VARCHAR(50)    DEFAULT NULL  COMMENT '城市名称',
  `name`              VARCHAR(100)   NOT NULL     COMMENT 'POI名称',
  `category`          VARCHAR(50)    NOT NULL     COMMENT '分类',
  `district`          VARCHAR(50)    DEFAULT NULL COMMENT '所属行政区',
  `address`           VARCHAR(200)   DEFAULT NULL COMMENT '具体地址',
  `latitude`          DECIMAL(10,6)  DEFAULT NULL COMMENT '纬度',
  `longitude`         DECIMAL(10,6)  DEFAULT NULL COMMENT '经度',
  `open_time`         TIME           DEFAULT NULL COMMENT '开放时间',
  `close_time`        TIME           DEFAULT NULL COMMENT '关闭时间',
  `closed_weekdays`   VARCHAR(100)   DEFAULT NULL COMMENT '闭馆星期',
  `temporarily_closed` TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否临时关闭',
  `status_note`       VARCHAR(255)   DEFAULT NULL COMMENT '状态说明',
  `status_source`     VARCHAR(50)    NOT NULL DEFAULT 'seed' COMMENT '状态来源',
  `status_updated_at` DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '状态更新时间',
  `avg_cost`          DECIMAL(10,2)  DEFAULT 0.00 COMMENT '人均消费',
  `stay_duration`     INT            NOT NULL     COMMENT '建议停留时长(分钟)',
  `indoor`            TINYINT(1)     DEFAULT 0    COMMENT '1室内 0室外',
  `night_available`   TINYINT(1)     DEFAULT 0    COMMENT '1夜游 0否',
  `rain_friendly`     TINYINT(1)     DEFAULT 0    COMMENT '1雨天友好 0否',
  `walking_level`     VARCHAR(20)    DEFAULT '中' COMMENT '低 中 高',
  `tags`              VARCHAR(255)   DEFAULT NULL COMMENT '偏好标签',
  `suitable_for`      VARCHAR(255)   DEFAULT NULL COMMENT '适用群体',
  `description`       TEXT           DEFAULT NULL COMMENT '简介',
  `priority_score`    DECIMAL(4,2)   DEFAULT 3.0  COMMENT '系统默认权重分数',
  `crowd_penalty`     DECIMAL(6,2)   DEFAULT 0.00 COMMENT '拥挤惩罚系数'
) ENGINE=InnoDB COMMENT='POI综合表';

-- 4. 插入 POI 种子数据（成都 20 条）
INSERT INTO poi (name, category, district, address, latitude, longitude, avg_cost, stay_duration, indoor, night_available, rain_friendly, walking_level, tags, suitable_for, description, priority_score) 
VALUES
('武侯祠', '文化古迹', '武侯区', '武侯祠大街231号', 30.645, 104.045, 50, 120, 0, 0, 0, '中', '文化,历史,打卡', '家庭,情侣,独自', '纪念三国时期蜀汉丞相诸葛亮', 4.5),
('锦里', '特色街区', '武侯区', '武侯祠大街231号附近', 30.646, 104.048, 80, 90, 0, 1, 0, '低', '美食,文化,网红', '朋友,情侣,家庭,亲子', '极具蜀风雅韵的仿古商业街区', 4.8),
('杜甫草堂', '文化古迹', '青羊区', '青华路7号', 30.661, 104.025, 50, 150, 0, 0, 0, '中', '文化,历史,自然', '朋友,独自,家庭', '唐代大诗人杜甫流寓成都时的故居', 4.2),
('宽窄巷子', '特色街区', '青羊区', '长顺上街127号', 30.665, 104.053, 100, 120, 0, 1, 0, '中', '美食,文化,网红,建筑', '情侣,朋友,独自', '大清康熙年间的少城胡同', 4.9),
('成都博物馆', '科教文化', '青羊区', '小河街1号', 30.658, 104.062, 0, 180, 1, 0, 1, '低', '文化,历史,室内', '亲子,家庭,独自,情侣', '西南地区最大的综合性博物馆', 4.7),
('春熙路', '商业购物', '锦江区', '春熙路', 30.657, 104.075, 200, 180, 0, 1, 0, '高', '购物,网红,美食', '情侣,朋友', '中国西部第一商业街', 4.8),
('太古里', '商业购物', '锦江区', '中纱帽街8号', 30.657, 104.081, 300, 150, 0, 1, 0, '高', '购物,网红,潮流,摄影', '情侣,朋友', '传统与现代交融的开放式街区', 4.9),
('大熊猫繁育研究基地', '自然生态', '成华区', '熊猫大道1375号', 30.730, 104.145, 55, 240, 0, 0, 0, '高', '自然,动物,网红', '亲子,家庭,情侣', '国宝大熊猫的乐园', 5.0),
('文殊院', '宗教文化', '青羊区', '文殊院街66号', 30.672, 104.066, 0, 90, 0, 0, 0, '低', '宗教,文化,静谧', '独自,家庭长辈', '川西著名佛教寺院', 4.0),
('建设路小吃街', '特色美食', '成华区', '建设巷', 30.671, 104.103, 50, 120, 0, 1, 0, '中', '美食,夜市,网红', '朋友,独自,情侣', '吃货必打卡的神仙巷子', 4.5),
('九眼桥酒吧街', '夜生活', '锦江区', '九眼桥', 30.638, 104.085, 200, 180, 0, 1, 0, '中', '夜生活,网红,音乐', '朋友,情侣', '成都夜生活最繁华的地方', 4.4),
('IFS国际金融中心', '商业购物', '锦江区', '红星路三段1号', 30.658, 104.078, 200, 120, 1, 1, 1, '中', '购物,网红,摄影', '情侣,朋友', '屋顶有著名的大熊猫雕塑', 4.6),
('青城山', '自然风光', '都江堰市', '青城山镇', 30.900, 103.568, 80, 300, 0, 0, 0, '高', '自然,运动,避暑', '朋友,家庭', '青城天下幽', 4.8),
('极地海洋公园', '休闲娱乐', '双流区', '天府大道南段2039号', 30.450, 104.070, 200, 180, 1, 0, 1, '中', '亲子,动物,室内', '亲子,家庭', '适合小朋友玩耍的海洋世界', 4.3),
('望江楼公园', '公园休闲', '武侯区', '望江路10号', 30.632, 104.088, 0, 60, 0, 0, 0, '低', '自然,休闲,静谧', '家庭长辈,独自', '为纪念唐代女诗人薛涛而建', 3.8),
('三圣花乡', '乡村旅游', '锦江区', '三圣街道', 30.585, 104.135, 100, 240, 0, 0, 0, '中', '自然,休闲,花卉', '家庭,亲子,朋友', '周末农家乐聚会好去处', 4.0),
('欢乐谷', '休闲娱乐', '金牛区', '西华大道16号', 30.718, 104.032, 230, 360, 0, 1, 0, '高', '刺激,游乐园', '朋友,情侣,亲子', '大型刺激游乐园', 4.5),
('浣花溪公园', '公园休闲', '青羊区', '青华路1号', 30.659, 104.030, 0, 90, 0, 0, 0, '低', '自然,森林,散步', '家庭长辈,亲子', '成都市区最大的开放式森林公园', 4.2),
('金沙遗址博物馆', '科教文化', '青羊区', '金沙遗址路2号', 30.681, 104.011, 70, 150, 1, 0, 1, '低', '文化,历史,古蜀', '亲子,家庭,情侣', '三千年前古蜀王国的都邑', 4.6),
('东郊记忆', '文化创意', '成华区', '建设南支路1号', 30.668, 104.120, 0, 180, 0, 1, 0, '中', '艺术,摄影,潮流,工业', '朋友,情侣,独自', '老工业遗址改造的音乐公园', 4.4);

-- ============================================================
-- 5. 社区帖子表（community_post）
-- ============================================================
DROP TABLE IF EXISTS `community_post`;
CREATE TABLE `community_post` (
    `id`            BIGINT AUTO_INCREMENT PRIMARY KEY          COMMENT '帖子ID',
    `user_id`       BIGINT       NOT NULL                      COMMENT '发帖用户ID',
    `title`         VARCHAR(100) NOT NULL                      COMMENT '帖子标题',
    `content`       TEXT         NOT NULL                      COMMENT '帖子正文',
    `itinerary_id`  BIGINT       DEFAULT NULL                  COMMENT '关联行程ID（可为空）',
    `view_count`    INT          NOT NULL DEFAULT 0            COMMENT '浏览量',
    `like_count`    INT          NOT NULL DEFAULT 0            COMMENT '点赞数',
    `is_deleted`    TINYINT(1)   NOT NULL DEFAULT 0            COMMENT '逻辑删除：0-正常 1-已删除',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX `idx_community_post_user_id`      (`user_id`),
    INDEX `idx_community_post_itinerary_id` (`itinerary_id`),
    INDEX `idx_community_post_create_time`  (`create_time`),
    INDEX `idx_community_post_is_deleted`   (`is_deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区帖子表';

-- ============================================================
-- 6. 社区评论表（community_comment）
-- ============================================================
DROP TABLE IF EXISTS `community_comment`;
CREATE TABLE `community_comment` (
    `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
    `itinerary_id`  BIGINT       NOT NULL                  COMMENT '关联行程ID',
    `parent_id`     BIGINT       DEFAULT NULL              COMMENT '父评论ID（支持嵌套回复）',
    `user_id`       BIGINT       NOT NULL                  COMMENT '评论用户ID',
    `content`       VARCHAR(300) NOT NULL                  COMMENT '评论内容',
    `is_deleted`    TINYINT(1)   NOT NULL DEFAULT 0            COMMENT '逻辑删除：0-正常 1-已删除',
    `create_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    KEY `idx_community_comment_itinerary` (`itinerary_id`),
    KEY `idx_community_comment_is_deleted` (`is_deleted`),
    KEY `idx_community_comment_parent`   (`parent_id`),
    KEY `idx_community_comment_user`     (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区行程评论表';

-- ============================================================
-- 7. 社区点赞表（community_like）
-- ============================================================
DROP TABLE IF EXISTS `community_like`;
CREATE TABLE `community_like` (
    `id`            BIGINT AUTO_INCREMENT PRIMARY KEY,
    `itinerary_id`  BIGINT   NOT NULL COMMENT '关联行程ID',
    `user_id`       BIGINT   NOT NULL COMMENT '点赞用户ID',
    `create_time`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
    UNIQUE KEY `uk_community_like_user_itinerary` (`itinerary_id`, `user_id`),
    KEY `idx_community_like_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='社区行程点赞表';

-- ============================================================
-- 8. 行程快照表（saved_itinerary）
-- ============================================================
DROP TABLE IF EXISTS `saved_itinerary`;
CREATE TABLE `saved_itinerary` (
    `id`                BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id`           BIGINT          NOT NULL,
    `request_json`      LONGTEXT        NOT NULL                    COMMENT '原始请求JSON',
    `itinerary_json`    LONGTEXT        NOT NULL                    COMMENT '行程结果JSON',
    `custom_title`      VARCHAR(120)    DEFAULT NULL                COMMENT '自定义标题',
    `share_note`        VARCHAR(300)    DEFAULT NULL                COMMENT '分享备注',
    `favorited`         TINYINT(1)      NOT NULL DEFAULT 0          COMMENT '是否收藏',
    `favorite_time`     DATETIME        DEFAULT NULL                COMMENT '收藏时间',
    `is_public`         TINYINT(1)      NOT NULL DEFAULT 0          COMMENT '是否公开',
    `is_deleted`        TINYINT(1)      NOT NULL DEFAULT 0          COMMENT '逻辑删除：0-正常 1-已删除',
    `deleted_at`        DATETIME        DEFAULT NULL                COMMENT '删除时间',
    `deleted_by`        BIGINT          DEFAULT NULL                COMMENT '删除操作人',
    `is_global_pinned`  TINYINT(1)      NOT NULL DEFAULT 0          COMMENT '是否全局置顶',
    `global_pinned_at`  DATETIME        DEFAULT NULL                COMMENT '置顶时间',
    `global_pinned_by`  BIGINT          DEFAULT NULL                COMMENT '置顶操作人',
    `pinned_comment_id` BIGINT          DEFAULT NULL                COMMENT '置顶评论ID',
    `node_count`        INT             NOT NULL DEFAULT 0          COMMENT '行程节点数',
    `total_duration`    INT             DEFAULT NULL                COMMENT '总时长(分钟)',
    `total_cost`        DECIMAL(10,2)   DEFAULT NULL                COMMENT '总花费',
    `route_signature`   VARCHAR(255)    DEFAULT NULL                COMMENT '路线签名',
    `create_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    KEY `idx_saved_itinerary_user`                      (`user_id`),
    KEY `idx_saved_itinerary_public_deleted_updated`    (`is_public`, `is_deleted`, `update_time`)
) ENGINE=InnoDB COMMENT='行程快照表';

-- ============================================================
-- 10. 用户自定义收藏点表（user_custom_poi）
-- ============================================================
DROP TABLE IF EXISTS `user_custom_poi`;
CREATE TABLE `user_custom_poi` (
    `id`                       BIGINT AUTO_INCREMENT PRIMARY KEY,
    `user_id`                  BIGINT         NOT NULL,
    `city_name`                VARCHAR(64)    DEFAULT NULL,
    `name`                     VARCHAR(120)   NOT NULL,
    `rough_location`           VARCHAR(255)   NOT NULL,
    `category`                 VARCHAR(64)    DEFAULT NULL,
    `reason`                   VARCHAR(255)   DEFAULT NULL,
    `address`                  VARCHAR(255)   DEFAULT NULL,
    `district`                 VARCHAR(64)    DEFAULT NULL,
    `latitude`                 DECIMAL(10,6)  DEFAULT NULL,
    `longitude`                DECIMAL(10,6)  DEFAULT NULL,
    `suggested_stay_duration`  INT            DEFAULT NULL,
    `geo_source`               VARCHAR(64)    DEFAULT NULL,
    `create_time`              DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time`              DATETIME       NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    KEY `idx_user_custom_poi_user` (`user_id`),
    KEY `idx_user_custom_poi_city` (`city_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户私有自定义POI';

-- ============================================================
-- 11. 用户行为事件事实表（user_behavior_event）
-- ============================================================
DROP TABLE IF EXISTS `user_behavior_event`;
CREATE TABLE `user_behavior_event` (
    `id`                 BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`            BIGINT        DEFAULT NULL COMMENT '用户ID，匿名行为可为空',
    `session_id`         VARCHAR(64)   DEFAULT NULL COMMENT '会话ID',
    `request_id`         VARCHAR(64)   DEFAULT NULL COMMENT '请求追踪ID',
    `event_type`         VARCHAR(64)   NOT NULL COMMENT '行为类型：plan_submit/option_select/route_view等',
    `event_source`       VARCHAR(32)   NOT NULL DEFAULT 'backend' COMMENT '事件来源',
    `itinerary_id`       BIGINT        DEFAULT NULL COMMENT '关联行程ID',
    `poi_id`             BIGINT        DEFAULT NULL COMMENT '关联POI ID',
    `option_key`         VARCHAR(64)   DEFAULT NULL COMMENT '关联方案Key',
    `interaction_weight` DECIMAL(8,2)  NOT NULL DEFAULT 1.00 COMMENT '行为权重',
    `success_flag`       TINYINT(1)    NOT NULL DEFAULT 1 COMMENT '是否成功',
    `cost_ms`            INT           DEFAULT NULL COMMENT '耗时(毫秒)',
    `request_uri`        VARCHAR(255)  DEFAULT NULL COMMENT '请求URI',
    `http_method`        VARCHAR(16)   DEFAULT NULL COMMENT 'HTTP方法',
    `client_ip`          VARCHAR(64)   DEFAULT NULL COMMENT '客户端IP',
    `user_agent`         VARCHAR(255)  DEFAULT NULL COMMENT 'User-Agent',
    `referer`            VARCHAR(255)  DEFAULT NULL COMMENT '来源页面',
    `extra_json`         LONGTEXT      DEFAULT NULL COMMENT '扩展上下文JSON',
    `event_time`         DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '行为发生时间',
    PRIMARY KEY (`id`),
    KEY `idx_user_behavior_user_time`       (`user_id`, `event_time`),
    KEY `idx_user_behavior_event_type_time` (`event_type`, `event_time`),
    KEY `idx_user_behavior_itinerary_time`  (`itinerary_id`, `event_time`),
    KEY `idx_user_behavior_poi_time`        (`poi_id`, `event_time`),
    KEY `idx_user_behavior_session_time`    (`session_id`, `event_time`),
    KEY `idx_user_behavior_request_id`      (`request_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户行为事件事实表';

-- ============================================================
-- 12. 线路规划事实表（route_plan_fact）
-- ============================================================
DROP TABLE IF EXISTS `route_plan_fact`;
CREATE TABLE `route_plan_fact` (
    `id`                         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `user_id`                    BIGINT        DEFAULT NULL COMMENT '用户ID',
    `itinerary_id`               BIGINT        DEFAULT NULL COMMENT '关联行程ID',
    `plan_source`                VARCHAR(32)   NOT NULL COMMENT '规划来源：generate/save/community',
    `algorithm_version`          VARCHAR(64)   NOT NULL COMMENT '算法版本号',
    `recall_strategy`            VARCHAR(64)   DEFAULT NULL COMMENT '召回策略',
    `raw_candidate_count`        INT           NOT NULL DEFAULT 0 COMMENT '原始候选POI数量',
    `filtered_candidate_count`   INT           NOT NULL DEFAULT 0 COMMENT '过滤后候选数',
    `final_candidate_count`      INT           NOT NULL DEFAULT 0 COMMENT '最终求解候选数',
    `max_stops`                  INT           NOT NULL DEFAULT 0 COMMENT '最大站点数',
    `generated_route_count`      INT           NOT NULL DEFAULT 0 COMMENT '生成路线数',
    `displayed_option_count`     INT           NOT NULL DEFAULT 0 COMMENT '展示方案数',
    `selected_option_key`        VARCHAR(64)   DEFAULT NULL COMMENT '选中方案Key',
    `selected_route_signature`   VARCHAR(255)  DEFAULT NULL COMMENT '选中路线签名',
    `total_duration`             INT           DEFAULT NULL COMMENT '总时长',
    `total_cost`                 DECIMAL(10,2) DEFAULT NULL COMMENT '总花费',
    `total_travel_time`          INT           DEFAULT NULL COMMENT '总通行时间',
    `business_risk_score`        INT           DEFAULT NULL COMMENT '业务风险分',
    `theme_match_count`          INT           DEFAULT NULL COMMENT '主题匹配数',
    `route_utility`              DECIMAL(10,2) DEFAULT NULL COMMENT '路线效用值',
    `selected_route_feature_json` LONGTEXT     DEFAULT NULL COMMENT '选中路线特征JSON',
    `options_feature_json`       LONGTEXT      DEFAULT NULL COMMENT '方案特征JSON',
    `trip_date`                  DATE          DEFAULT NULL COMMENT '出行日期',
    `trip_start_time`            TIME          DEFAULT NULL COMMENT '计划开始时间',
    `trip_end_time`              TIME          DEFAULT NULL COMMENT '计划结束时间',
    `budget_level`               VARCHAR(20)   DEFAULT NULL COMMENT '预算等级',
    `is_rainy`                   TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否雨天场景',
    `is_night`                   TINYINT(1)    NOT NULL DEFAULT 0 COMMENT '是否夜游场景',
    `walking_level`              VARCHAR(20)   DEFAULT NULL COMMENT '步行强度等级',
    `companion_type`             VARCHAR(50)   DEFAULT NULL COMMENT '同行人类型',
    `themes_json`                LONGTEXT      DEFAULT NULL COMMENT '主题偏好JSON',
    `request_snapshot_json`      LONGTEXT      DEFAULT NULL COMMENT '原始请求快照JSON',
    `replan_from_itinerary_id`   BIGINT        DEFAULT NULL COMMENT '重排来源行程ID',
    `replace_target_poi_id`      BIGINT        DEFAULT NULL COMMENT '被替换的目标POI',
    `replaced_with_poi_id`       BIGINT        DEFAULT NULL COMMENT '替换成的POI',
    `success_flag`               TINYINT(1)    NOT NULL DEFAULT 1 COMMENT '规划是否成功',
    `fail_reason`                VARCHAR(255)  DEFAULT NULL COMMENT '失败原因',
    `planning_started_at`        DATETIME(3)   DEFAULT NULL COMMENT '规划开始时间',
    `planning_finished_at`       DATETIME(3)   DEFAULT NULL COMMENT '规划结束时间',
    `cost_ms`                    INT           DEFAULT NULL COMMENT '规划耗时(毫秒)',
    `create_time`                DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '写入时间',
    PRIMARY KEY (`id`),
    KEY `idx_route_plan_user_time`       (`user_id`, `create_time`),
    KEY `idx_route_plan_itinerary_time`  (`itinerary_id`, `create_time`),
    KEY `idx_route_plan_source_time`     (`plan_source`, `create_time`),
    KEY `idx_route_plan_selected_key`    (`selected_option_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='线路规划事实表';

-- ============================================================
-- 13. 路线节点明细事实表（route_node_fact）
-- ============================================================
DROP TABLE IF EXISTS `route_node_fact`;
CREATE TABLE `route_node_fact` (
    `id`               BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `plan_fact_id`     BIGINT        NOT NULL COMMENT '关联route_plan_fact主键',
    `itinerary_id`     BIGINT        DEFAULT NULL COMMENT '关联行程ID',
    `user_id`          BIGINT        DEFAULT NULL COMMENT '用户ID',
    `option_key`       VARCHAR(64)   DEFAULT NULL COMMENT '所属方案Key',
    `route_signature`  VARCHAR(255)  DEFAULT NULL COMMENT '所属路线签名',
    `step_order`       INT           NOT NULL COMMENT '节点顺序，从1开始',
    `poi_id`           BIGINT        NOT NULL COMMENT 'POI ID',
    `poi_name`         VARCHAR(100)  NOT NULL COMMENT 'POI名称快照',
    `category`         VARCHAR(50)   DEFAULT NULL COMMENT 'POI分类快照',
    `district`         VARCHAR(50)   DEFAULT NULL COMMENT '行政区快照',
    `start_time`       TIME          DEFAULT NULL COMMENT '计划开始游玩时间',
    `end_time`         TIME          DEFAULT NULL COMMENT '计划结束游玩时间',
    `stay_duration`    INT           DEFAULT NULL COMMENT '停留时长(分钟)',
    `travel_time`      INT           DEFAULT NULL COMMENT '从上个节点通行时间(分钟)',
    `node_cost`        DECIMAL(10,2) DEFAULT NULL COMMENT '当前节点花费',
    `sys_reason`       VARCHAR(255)  DEFAULT NULL COMMENT '系统选择理由',
    `operating_status` VARCHAR(32)   DEFAULT NULL COMMENT '营业状态',
    `status_note`      VARCHAR(255)  DEFAULT NULL COMMENT '营业状态说明',
    `create_time`      DATETIME(3)   NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '写入时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_route_node_plan_step` (`plan_fact_id`, `step_order`),
    KEY `idx_route_node_itinerary_step`  (`itinerary_id`, `step_order`),
    KEY `idx_route_node_poi_time`        (`poi_id`, `create_time`),
    KEY `idx_route_node_user_time`       (`user_id`, `create_time`),
    KEY `idx_route_node_option_key`      (`option_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='路线节点明细事实表';

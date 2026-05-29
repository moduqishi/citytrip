# 行城有数：城市路线与社区分享管理系统

> 一个面向期末答辩的旅游路线规划系统。项目已经完成去 AI、去 LLM 网关、去 Redis、去 Flyway、去 Docker 化，当前定位是：**Vue 3 前端 + Spring Boot 后端 + MyBatis-Plus 直连 MySQL + 高德地图 API** 的闭环管理系统。

## 1. 项目定位

本项目不是“生成一段旅游文案”的工具，而是一个围绕真实 POI 数据完成路线规划、保存、收藏、社区分享和后台管理的 Web 系统。

核心目标：

- 用户填写城市、出行日期、游玩时间、预算、主题偏好、同行类型、必去景点和出发位置；
- 后端从 MySQL 中读取 POI 候选点，并结合预算、营业时间、步行强度、天气、主题和必去点进行筛选与排序；
- 系统按“距离上一站更近，同时考虑营业时间”的思路决定游玩顺序；
- 用户手动选择出行方式后，后端调用高德路线 API 计算对应路段的耗时、距离、费用和导航步骤；
- 生成后的路线可以保存、收藏、公开到社区、评论、点赞，并由管理员维护用户、POI 和社区内容。

## 2. 当前技术栈

### 前端

- Vue 3
- Vue Router 4
- Element Plus
- Axios
- Vite
- 高德地图 JS API
- Vitest / Node test

### 后端

- Java 17
- Spring Boot 3.4.x
- MyBatis-Plus 3.5.x
- MySQL 8.x
- JWT
- BCrypt
- Spring Mail
- 高德地图 Web 服务 API
- JUnit 5 / Mockito

### 已移除或不再依赖

- 不依赖 AI / LLM 网关；
- 不依赖 Redis；
- 不使用 Flyway 自动迁移；
- 不提供 Docker / Docker Compose 部署；
- 不保留路线版本恢复、版本比对、手动编辑历史等复杂功能。

## 3. 主要功能

| 模块 | 功能 |
| --- | --- |
| 登录注册 | 邮箱验证码注册、登录、退出、找回密码、JWT 会话 |
| 路线规划 | 根据城市、日期、预算、主题、同行类型、出发点和必去点生成路线 |
| 游玩顺序 | 优先选择距离上一站更近的 POI，并结合营业时间与当天可游玩时间窗口 |
| 出行方式 | 用户手动选择步行、骑行、公交或打车后，系统计算该路段交通信息 |
| POI 查询 | 本地 POI 列表、详情、高德实时搜索补充 |
| 行程管理 | 行程详情、历史行程、收藏、取消收藏 |
| 社区分享 | 公开路线、社区列表、详情、评论、点赞、保存他人路线 |
| 后台管理 | 用户启停、POI 增删改查、POI 临时关闭、社区内容管理 |
| 安全控制 | 登录拦截、管理员拦截、密码加密、验证码 TTL、单日登录失败计数 |

## 4. 系统架构

```mermaid
flowchart LR
    User["浏览器用户"] --> FE["Vue 3 前端"]
    FE --> API["Axios /api 请求"]
    API --> BE["Spring Boot 后端"]

    BE --> Auth["认证与邮箱验证码"]
    BE --> Plan["路线规划服务"]
    BE --> Poi["POI 查询服务"]
    BE --> Community["社区互动服务"]
    BE --> Admin["后台管理服务"]

    Plan --> Score["POI 多维评分"]
    Plan --> Order["路线顺序优化"]
    Plan --> Travel["分段交通计算"]

    BE --> DB[("MySQL")]
    Travel --> Amap["高德路线 API"]
    Poi --> AmapSearch["高德地点搜索 API"]
    Auth --> Mail["SMTP 邮件服务"]
```

后端主要分层：

```text
controller/                  接收前端 REST 请求
service/application/          应用用例：生成路线、查询行程、保存行程、社区互动
service/domain/planning/      路线规划、候选准备、路线分析、导航文案
service/domain/scoring/       POI 评分策略
service/domain/routing/       路线搜索接口与实现
service/impl/                 用户、POI、交通、高德、本地估算等实现
mapper/                       MyBatis-Plus Mapper
model/dto/                    前端请求对象
model/entity/                 数据库实体
model/vo/                     返回给前端的展示对象
config/                       拦截器、跨域、JWT、高德、启动诊断等配置
```

## 5. 路线规划逻辑

### 5.1 请求输入

前端通过 `GenerateReqDTO` 提交路线规划条件，主要包括：

- `cityName`：城市名称；
- `tripDate`：出行日期；
- `startTime` / `endTime`：当天游玩时间窗口；
- `budgetLevel` / `totalBudget`：预算偏好；
- `themes`：主题偏好；
- `companionType`：同行类型；
- `walkingLevel`：步行强度；
- `mustVisitPoiNames`：用户指定的必去点；
- `departureLatitude` / `departureLongitude`：出发位置坐标。

### 5.2 候选点筛选

后端从 `poi` 表读取候选 POI，并根据以下条件处理：

- 城市匹配；
- 天气与室内外适配；
- 步行强度适配；
- 预算适配；
- 主题标签匹配；
- 同行类型匹配；
- 必去点关键词匹配；
- 临时关闭、闭馆星期、营业时间等状态。

### 5.3 游玩顺序

当前 POI 数据量较小，算法不做过重设计。路线顺序核心思路是：

1. 从用户出发点或当天第一站开始；
2. 在剩余候选点中优先选择距离上一站更近的点；
3. 同时检查该点是否能落入营业时间和当天可游玩时间窗口；
4. 必去点会获得更高优先级；
5. 如果某个点无法安排，会生成失败原因或换用其他候选点。

这样既能保证答辩时容易讲清楚，也能避免 20 条左右 POI 数据上使用过度复杂算法。

### 5.4 出行方式

系统不再默认自动计算所有出行方式。用户在结果页为某一段路线选择：

- 步行；
- 骑行；
- 公交；
- 打车。

前端调用：

```http
POST /api/itineraries/{id}/segments/{segmentIndex}/travel
```

后端根据用户选择的方式调用高德路线接口，返回该段的：

- 交通耗时；
- 距离；
- 费用；
- 路线轨迹点；
- 导航步骤；
- 展示文案。

如果高德接口不可用，系统会回退到本地距离估算，保证页面仍可展示基础信息。

## 6. 安全与性能设计

### 6.1 邮箱验证码

验证码由 `EmailVerificationCodeService` 管理：

- 使用 `ConcurrentHashMap` 保存验证码；
- 注册验证码和重置密码验证码分开存储；
- 默认 5 分钟 TTL；
- 校验成功后立即消费删除；
- 使用 `@Scheduled` 定时清理过期验证码。

### 6.2 登录失败计数

登录失败计数由 `UserServiceImpl` 管理：

- 使用内存 `ConcurrentHashMap`；
- Key 中包含日期和账号，实现单日隔离；
- 同一账号当天密码错误达到 5 次后阻止继续登录；
- 登录成功后清除当天失败计数；
- 每天定时清理旧日期计数。

### 6.3 密码与会话

- 密码使用 BCrypt 加密；
- 兼容旧版哈希校验；
- 登录成功后签发 JWT；
- `AuthInterceptor` 解析 JWT 并写入 `BaseContext`；
- `AdminInterceptor` 校验后台接口管理员权限。

## 7. 数据库说明

当前项目直连 MySQL，不使用 Flyway。期末提交用的数据库转储脚本放在根目录 `db/`，后端调试用的初始化和升级脚本保留在 `backend/sql/`。

常用脚本：

```text
db/city_trip_db.sql
backend/sql/init.sql
backend/sql/full_upgrade_safe.sql
backend/sql/seed_poi_chengdu_enriched_20260424_final.sql
backend/sql/upgrade_analytics_fact_tables_20260417.sql
backend/sql/upgrade_poi_city_dimension_20260424.sql
backend/sql/setup-db.bat
backend/sql/check_schema.bat
```

推荐初始化方式：

```sql
source db/city_trip_db.sql;
```

如果需要按后端开发脚本分步执行，也可以使用：

```sql
source backend/sql/init.sql;
source backend/sql/full_upgrade_safe.sql;
source backend/sql/seed_poi_chengdu_enriched_20260424_final.sql;
```

也可以在 Windows 下按项目实际配置使用：

```powershell
cd backend\sql
.\setup-db.bat
```

### MyBatis 字段映射

项目已启用：

```yaml
mybatis-plus:
  configuration:
    map-underscore-to-camel-case: true
```

因此数据库中的 `user_id`、`plan_fact_id` 等下划线字段会自动映射到实体类中的 `userId`、`planFactId`，实体中不需要重复写 `@TableField("user_id")`。  
仍然保留的 `@TableField(exist = false)` 和 `updateStrategy = FieldStrategy.ALWAYS` 是有业务含义的，不能删除。

## 8. 本地运行

### 8.1 环境要求

- JDK 17
- Maven 3.9+
- MySQL 8.x
- Node.js 18+
- npm 9+

### 8.2 后端配置

复制示例配置：

```powershell
Copy-Item backend/src/main/resources/application.example.yml backend/src/main/resources/application.yml
```

重点配置项：

```yaml
server:
  port: 8082

spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/city_trip_db?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai
    username: root
    password: 你的数据库密码

app:
  jwt:
    secret: 请替换为至少32位随机字符串
  amap:
    enabled: true
    api-key: 你的高德Web服务Key
```

如果需要发送邮箱验证码，还要配置 SMTP / Resend：

```yaml
spring:
  mail:
    host: smtp.resend.com
    port: 465
    username: resend
    password: 你的邮件服务密钥
```

启动后端：

```powershell
cd backend
mvn spring-boot:run
```

默认地址：

```text
http://127.0.0.1:8082
```

### 8.3 前端配置

前端高德 JS API 示例配置：

```text
frontend/amap.env.example
```

如需启用地图展示，可在 `frontend/.env` 中配置：

```env
VITE_AMAP_JS_API_KEY=你的高德JSAPIKey
VITE_AMAP_SECURITY_JS_CODE=你的安全密钥
```

启动前端：

```powershell
cd frontend
npm install
npm run dev
```

默认地址：

```text
http://127.0.0.1:3000
```

Vite 已配置 `/api` 代理，会把前端请求转发到后端。

## 9. 常用接口

接口设计以资源名词和 HTTP 方法表达操作为主。为了不影响已有前端调用，后端仍保留少量历史兼容路径，例如 `/generate`、`/send-code`、`/favorite`、`/public`、`/list`，答辩和文档展示建议优先使用下表中的 REST 风格路径。

### 9.1 认证

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/registration-verification-codes` | 创建注册邮箱验证码 |
| `POST` | `/api/users` | 注册用户 |
| `POST` | `/api/sessions` | 登录 |
| `DELETE` | `/api/sessions/current` | 退出登录 |
| `GET` | `/api/users/me` | 查询当前登录用户 |
| `POST` | `/api/password-reset-verification-codes` | 创建重置密码验证码 |
| `POST` | `/api/password-reset-confirmations` | 提交验证码和新密码，完成密码重置 |

### 9.2 路线与行程

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `POST` | `/api/itineraries` | 根据前端规划条件创建行程 |
| `GET` | `/api/itineraries` | 查询当前用户行程或收藏列表 |
| `GET` | `/api/itineraries/{id}` | 查询行程详情 |
| `PUT` | `/api/itineraries/{id}/segments/{segmentIndex}/route-estimate` | 按用户选择的出行方式更新某段交通估算 |
| `PUT` | `/api/itineraries/{id}/favorite-state` | 收藏行程 |
| `DELETE` | `/api/itineraries/{id}/favorite-state` | 取消收藏 |
| `PATCH` | `/api/itineraries/{id}/publication` | 更新行程公开状态、标题、封面和分享说明 |

### 9.3 社区

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/community/itineraries` | 社区公开行程列表 |
| `GET` | `/api/community/itineraries/{id}` | 社区公开行程详情 |
| `POST` | `/api/community/itineraries/{id}/copies` | 保存社区公开行程到个人行程 |
| `DELETE` | `/api/community/itineraries/{id}` | 删除当前用户可管理的公开行程 |
| `GET` | `/api/community/itineraries/{id}/comments` | 评论列表 |
| `POST` | `/api/community/itineraries/{id}/comments` | 发布评论 |
| `PATCH` | `/api/community/itineraries/{id}/comments/{commentId}/pin-state` | 更新评论置顶状态 |
| `PUT` | `/api/community/itineraries/{id}/likes/current` | 点赞 |
| `DELETE` | `/api/community/itineraries/{id}/likes/current` | 取消点赞 |
| `GET` | `/api/community/posts` | 社区帖子列表 |
| `POST` | `/api/community/posts` | 发布社区帖子 |
| `GET` | `/api/community/posts/{id}` | 社区帖子详情 |
| `PUT` | `/api/community/posts/{id}` | 编辑社区帖子 |
| `DELETE` | `/api/community/posts/{id}` | 删除社区帖子 |

### 9.4 POI 与后台

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| `GET` | `/api/pois` | 查询本地 POI 列表 |
| `GET` | `/api/pois/search-results` | 高德实时地点搜索结果 |
| `GET` | `/api/admin/users` | 后台用户列表 |
| `PATCH` | `/api/admin/users/{userId}` | 启用或禁用用户 |
| `GET` | `/api/admin/pois` | 后台 POI 列表 |
| `POST` | `/api/admin/pois` | 新增 POI |
| `PUT` | `/api/admin/pois/{poiId}` | 更新 POI |
| `DELETE` | `/api/admin/pois/{poiId}` | 删除 POI |
| `PATCH` | `/api/admin/pois/{poiId}` | 设置 POI 临时营业状态 |
| `GET` | `/api/admin/community/posts` | 后台社区内容列表 |
| `PATCH` | `/api/admin/community/posts/{id}` | 置顶或取消置顶 |
| `DELETE` | `/api/admin/community/posts/{id}` | 删除社区内容 |

## 10. 前端页面

| 路由 | 页面 |
| --- | --- |
| `/` | 首页与路线规划入口 |
| `/auth` | 登录、注册、找回密码 |
| `/result` | 路线结果、地图、交通段计算 |
| `/history` | 历史行程与收藏 |
| `/community` | 社区大厅 |
| `/community/:id` | 社区行程详情 |
| `/admin/users` | 后台用户管理 |
| `/admin/pois` | 后台 POI 管理 |
| `/admin/community` | 后台社区内容管理 |

## 11. 项目结构

```text
.
├── db/
│   ├── README.md
│   └── city_trip_db.sql
├── backend/
│   ├── pom.xml
│   ├── sql/
│   │   ├── init.sql
│   │   ├── full_upgrade_safe.sql
│   │   └── seed_poi_chengdu_enriched_20260424_final.sql
│   └── src/
│       ├── main/java/com/citytrip/
│       │   ├── controller/
│       │   ├── mapper/
│       │   ├── model/
│       │   ├── service/
│       │   ├── config/
│       │   └── util/
│       └── main/resources/
│           ├── application.example.yml
│           └── mapper/
├── frontend/
│   ├── package.json
│   ├── vite.config.js
│   └── src/
│       ├── api/
│       ├── components/
│       ├── config/
│       ├── router/
│       ├── store/
│       ├── utils/
│       └── views/
└── README.md
```

## 12. 期末源代码要求对照

### 12.1 MVC 与四层结构

| 考核要求 | 项目对应位置 | 说明 |
| --- | --- | --- |
| 视图层 | `frontend/src/views/`、`frontend/src/components/` | Vue 页面负责表单输入、路线展示、社区和后台管理；本组统一声明前端代码由 AI 辅助生成，组员负责联调和验收。 |
| 控制层 | `backend/src/main/java/com/citytrip/controller/` | `AuthController`、`ItineraryController`、`PoiController`、`AdminController` 等接收前端 REST 请求并调用业务服务。 |
| 业务层 | `backend/src/main/java/com/citytrip/service/` | Service 接口定义业务能力，`impl/`、`application/`、`domain/` 按认证、路线、POI、社区、评分和交通拆分业务逻辑。 |
| 数据访问层 | `backend/src/main/java/com/citytrip/mapper/` | Mapper 接口继承 MyBatis-Plus `BaseMapper`，负责数据库 CRUD；复杂查询通过 `QueryWrapper` 或 XML 扩展。 |
| 数据模型 | `backend/src/main/java/com/citytrip/model/` | `entity` 映射数据库表，`dto` 接收前端请求，`vo` 返回页面展示数据。 |

### 12.2 面向接口编程

后端核心业务不是直接在 Controller 中写 SQL，而是通过接口隔离调用方和实现方：

- `UserService` / `UserServiceImpl`：注册、登录、找回密码、登录失败计数；
- `ItineraryService` / `ItineraryServiceImpl`：行程生成、查询、收藏、公开；
- `PoiService` / `PoiServiceImpl`：本地 POI 查询、高德地点搜索、后台 POI 管理；
- `AdminService` / `AdminServiceImpl`：用户、POI、社区内容后台管理；
- `TravelTimeService`：交通耗时接口，`AmapTravelTimeServiceImpl` 调用高德，`LocalTravelTimeServiceImpl` 负责兜底估算；
- `PoiScoringStrategy`、`AlgorithmWeightProvider`：路线评分策略接口，便于解释和调整评分维度。

Mapper 层中部分接口看起来“空”，是因为 MyBatis-Plus 的 `BaseMapper<T>` 已经提供 `insert`、`deleteById`、`updateById`、`selectById`、`selectList` 等通用方法。只有需要自定义 SQL 的 Mapper 才额外声明方法。

### 12.3 课程基础概念映射

| 课程概念 | 本项目框架实现 | 代码位置 |
| --- | --- | --- |
| Servlet | Spring MVC 内置 `DispatcherServlet` 统一接收 HTTP 请求，再分发到 `@RestController` 方法 | `controller/` |
| JSP / EL / JSTL | 前端改用 Vue 模板、响应式变量和条件/循环渲染完成页面展示 | `frontend/src/views/`、`frontend/src/components/` |
| JavaBean | 实体、请求对象、返回对象均为 JavaBean 风格对象 | `model/entity/`、`model/dto/`、`model/vo/` |
| 过滤器 Filter | `ApiRequestTraceFilter` 对 `/api/**` 请求生成追踪 ID；认证权限由 Spring 拦截器在 Controller 前完成 | `config/ApiRequestTraceFilter.java`、`config/AuthInterceptor.java`、`config/AdminInterceptor.java` |
| 监听器 Listener | 使用 Spring 事件监听应用启动完成，检查数据库连接和表结构 | `config/DatabaseStartupDiagnostics.java` |
| MVC | Vue 视图 + Controller 请求入口 + Service 业务 + Mapper 数据访问 | `frontend/`、`backend/src/main/java/com/citytrip/` |

### 12.4 AI 使用范围与后端分工口径

本组可在文档和答辩中这样说明代码来源：

- 前端页面、样式和交互代码：统一声明为 AI 辅助生成，小组成员负责需求确认、接口联调、运行验收和问题修正；
- 后端代码：由 6 名成员按模块分工维护，允许使用 AI 辅助补注释、查错和局部重构，但每个成员需要理解本人负责模块的核心流程；
- 数据库脚本、接口联调、测试运行和最终演示：由小组成员共同验证，不能只依赖 AI 输出。

后端 6 人分工建议按 Gitee 提交记录对应到以下模块，答辩前把“成员/账号”替换为真实信息：

| 分工模块 | 主要代码 | 答辩可讲重点 |
| --- | --- | --- |
| 认证与用户 | `AuthController`、`UserServiceImpl`、`EmailVerificationCodeService` | 邮箱验证码 TTL、BCrypt、JWT、登录失败计数 |
| 路线生成 | `GenerateItineraryUseCase`、`PlanningOrchestrator`、`ItineraryRouteOptimizer` | 候选 POI、最近点优先、营业时间约束 |
| POI 与地图 | `PoiController`、`PoiServiceImpl`、`AmapTravelTimeServiceImpl` | 本地 POI、高德搜索、用户选择交通方式后计算路线 |
| 行程管理 | `ItineraryController`、`SavedItineraryCommandService`、`ItineraryQueryService` | 保存、历史、收藏、公开、详情查询 |
| 社区互动 | `CommunityController`、`CommunityInteractionService`、`CommunityItineraryQueryService` | 公开路线、评论、点赞、置顶、保存他人路线 |
| 后台与数据库 | `AdminController`、`AdminServiceImpl`、`mapper/`、`db/city_trip_db.sql` | 用户启停、POI 管理、社区管理、表结构和测试数据 |

### 12.5 源代码要求达成结果

| 考核侧重点 | 当前达成情况 |
| --- | --- |
| 架构与设计 40% | 已体现 MVC、视图/控制/业务/数据访问四层结构；Service、Mapper、策略类均采用接口或抽象边界。 |
| 功能实现与运行 30% | 已覆盖登录注册、路线生成、交通计算、保存收藏、社区互动、后台管理等核心闭环。 |
| 技术合理性 20% | 使用 Spring Boot 和 Vue 时，已在 README 中说明 Servlet/JSP/JavaBean/EL/JSTL/过滤器/监听器映射关系。 |
| 代码规范与数据设计 10% | 后端主要类、接口、方法已补充中文注释；数据库脚本放入 `db/`，表字段有注释并包含演示 POI 数据。 |

## 13. 测试与验证

后端测试：

```powershell
cd backend
mvn test
```

前端测试：

```powershell
cd frontend
npm test
```

前端打包：

```powershell
cd frontend
npm run build
```

## 14. 答辩讲解重点

建议答辩时按以下顺序讲：

1. **系统闭环**：注册登录 → 填写偏好 → 生成路线 → 选择交通方式 → 保存收藏 → 社区分享 → 后台管理；
2. **去 AI 后的可解释算法**：POI 来源、评分维度、最近点优先、营业时间约束；
3. **高德 API 使用边界**：地图展示、地点搜索、用户选择交通方式后的路线计算；
4. **安全设计**：BCrypt、JWT、登录拦截、管理员拦截、内存验证码 TTL、单日登录失败计数；
5. **数据库直连**：MyBatis-Plus + MySQL，实体驼峰映射由配置统一处理；
6. **工程完整度**：前端页面、后端分层、根目录 `db/` SQL 脚本、单元测试、后台管理均可演示。

## 15. 注意事项

- 不要提交真实 `.env`、`application.yml`、数据库密码、JWT Secret、高德 Key 或邮件服务密钥；
- 本项目不再维护 Docker 部署文件，期末演示建议使用本地 MySQL + 本地前后端启动；
- 如果高德 Web 服务 API 未配置，交通计算会回退为本地估算；
- 如果高德 JS API 未配置，前端地图会提示不可用，但核心路线数据仍可展示；
- 如果邮件服务未配置，真实邮箱验证码无法发送，可以在答辩前确认 SMTP 配置或准备演示账号。


# 反馈管理页面接口文档（管理端）

> 对应前端页面：`vibe-music-admin/src/views/feedback`（侧边栏"反馈管理"）
> 前端工程位置：`D:/code/2026/vibe_music/vibe-music-admin`
> 后端工程：`duan_vibe_music`（本文档所在仓库）
> 生成日期：2026-12-09

---

## 1. 页面概述与接口统计

页面结构：顶部搜索栏（反馈内容关键词）+ 反馈分页表格 + 单条删除 / 批量删除。

页面为**只读 + 删除**类型，没有新增、编辑功能。

本页面共调用 **3 个接口**：

| # | 页面操作 | 方法 | 路径 | 前端函数（`src/api/system.ts`） | 后端状态 |
|---|---|---|---|---|---|
| 1 | 进入页面、搜索、重置、分页、删除后刷新 | POST | `/admin/getAllFeedbacks` | `getFeedbackList`（:327） | ✅ 已实现 |
| 2 | 点击「删除」 | DELETE | `/admin/deleteFeedback/{id}` | `deleteFeedback`（:339） | ✅ 已实现 |
| 3 | 勾选后「批量删除」 | DELETE | `/admin/deleteFeedbacks` | `deleteFeedbacks`（:347） | ✅ 已实现 |

> 实现前页面提示"获取反馈列表失败"的原因：后端没有 `/admin/getAllFeedbacks`，请求返回 404，
> 前端 `onSearch()` 的 `catch` 弹出该提示并清空表格。
> 数据库 `tb_feedback` 实际有 44 条种子数据（`sql/vibe_music.sql:436-480`）。

前端关键代码位置：

- 页面逻辑：`src/views/feedback/utils/hook.tsx`
- 列表页：`src/views/feedback/index.vue`

页面数据流：

```text
进入页面（onMounted）
  → onSearch()
      → POST /admin/getAllFeedbacks（pageNum=1, pageSize=20, keyword=null）
      → 成功：dataList = data.items，pagination.total = data.total
搜索 / 重置 / 翻页 / 改每页条数
  → 重新 POST /admin/getAllFeedbacks
单条删除 / 批量删除
  → 调用对应删除接口
  → 成功后重新 POST /admin/getAllFeedbacks
```

---

## 2. 公共约定

### 2.1 基础地址

```text
http://localhost:8080
```

### 2.2 请求头

```http
Authorization: <accessToken>   // 前端原样拼接，无 Bearer 前缀
Content-Type: application/json
```

当前后端还没有鉴权拦截器，token 暂时不会被校验。

### 2.3 统一响应体

普通响应（后端 `result.Result<T>`）：

```json
{ "code": 0, "message": "操作成功", "data": null }
```

分页响应（前端 `ResultTable`，对应后端 `result.PageResult<T>`）：

```json
{
  "code": 0,
  "message": "操作成功",
  "data": { "total": 44, "items": [] }
}
```

- `code === 0` 视为成功；
- 前端只读 `data.total` 与 `data.items`（字段名是 `items`，不是 `records`）。

### 2.4 字段约定

- `feedbackId`：对应数据库 `tb_feedback.id`；
- `userId`：对应数据库 `tb_feedback.user_id`，前端直接展示用户编号；
- `feedback`：反馈内容，前端以可换行文本展示（超长自动折行）；
- `createTime`：反馈时间，前端用 `dayjs(createTime).format("YYYY-MM-DD HH:mm:ss")` 格式化。
- 数据库表结构（`sql/vibe_music.sql:423-431`）：

| 数据库列 | 类型 | 说明 |
|---|---|---|
| id | bigint | 反馈 id，自增 |
| user_id | bigint | 用户 id，NOT NULL；外键 → `tb_user.id`（`ON DELETE RESTRICT`） |
| feedback | varchar(255) | 反馈内容，NOT NULL |
| create_time | datetime | 创建时间，NOT NULL |

> 删除反馈记录不会受 `user_id` 外键影响（外键约束的是删除用户时的行为）。

---

## 3. 接口详情

### 3.1 分页查询反馈

```http
POST /admin/getAllFeedbacks
Content-Type: application/json
```

- 前端调用：`getFeedbackList(toRaw(form))`，`hook.tsx:170`
- 请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| pageNum | Integer | 是 | 页码，从 1 开始 |
| pageSize | Integer | 是 | 每页数量，默认 20（可选 10/20/50/100） |
| keyword | String | 否 | 反馈内容关键词，模糊匹配；未输入为 `null` |

```json
{ "pageNum": 1, "pageSize": 20, "keyword": null }
```

- 响应 `data.items` 中每个元素（VO 字段）：

| 字段 | 类型 | 说明 |
|---|---|---|
| feedbackId | Long | 反馈 id |
| userId | Long | 用户 id |
| feedback | String | 反馈内容 |
| createTime | LocalDateTime | 反馈时间，序列化为 `yyyy-MM-dd HH:mm:ss` |

```json
{
  "code": 0,
  "message": "操作成功",
  "data": {
    "total": 44,
    "items": [
      {
        "feedbackId": 72,
        "userId": 66,
        "feedback": "我非常喜欢这个网站的整体设计风格……",
        "createTime": "2025-04-03 15:52:09"
      }
    ]
  }
}
```

- 建议查询语义：

```sql
WHERE (#{keyword} IS NULL OR feedback LIKE CONCAT('%', #{keyword}, '%'))
ORDER BY create_time DESC
```

> 前端表格按反馈时间列展示，建议最新反馈在前；`createTime` 使用 `@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")`，与项目 `User` 实体保持一致。

- 当前后端：**已实现**。

### 3.2 删除反馈

```http
DELETE /admin/deleteFeedback/{id}
```

- 前端调用：`deleteFeedback(row.feedbackId)`，`hook.tsx:81`
- 路径参数：`id` = feedbackId
- 建议后端行为：校验反馈存在 → 删除记录 → 返回成功；不存在时返回 `code=1` 和明确提示。
- 当前后端：**已实现**。

### 3.3 批量删除反馈

```http
DELETE /admin/deleteFeedbacks
Content-Type: application/json
```

- 前端调用：`deleteFeedbacks(selectedFeedbackIds)`，`hook.tsx:142`
- 请求体：纯数字数组，如：

```json
[2, 3]
```

- 建议后端行为：
  1. 空数组返回失败提示；
  2. `deleteByIds` 删除（不存在的 id 跳过）；
  3. 返回成功。
- 当前后端：**已实现**。

---

## 4. 接口与实现状态总览

| # | 接口 | 方法 | 依赖的实体/表 | 依赖的中间件 | 当前后端状态 |
|---|---|---|---|---|---|
| 1 | `/admin/getAllFeedbacks` | POST | tb_feedback、tb_user | — | ✅ 已实现 |
| 2 | `/admin/deleteFeedback/{id}` | DELETE | tb_feedback | — | ✅ 已实现 |
| 3 | `/admin/deleteFeedbacks` | DELETE | tb_feedback | — | ✅ 已实现 |

> 当前 `AdminController` 已实现用户、歌手、歌曲、歌单、轮播图、反馈六组接口。
>
> 验证：2026-12-09 已通过真实接口冒烟测试 23 项（列表查询与字段契约、时间格式与排序、
> 关键词模糊搜索、单/批量删除、参数校验、缓存失效），全部通过。

---

## 5. 后端实现清单

### 5.1 模型

```
model/entity/Feedback.java          # tb_feedback
  feedbackId   @TableId("id")
  userId       @TableField("user_id")
  feedback
  createTime   @TableField("create_time") @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")

model/dto/FeedbackQueryDTO.java     # pageNum(@NotNull), pageSize(@NotNull), keyword
model/dto/FeedbackAdminVO.java      # feedbackId, userId, feedback, createTime

mapper/FeedbackMapper.java
  extends BaseMapper<Feedback>      # 单表分页用 MyBatis-Plus 即可，无需 XML
```

### 5.2 Service / Controller

```
IFeedbackService：
  getAllFeedbacks(FeedbackQueryDTO) # 分页 + 反馈内容模糊匹配，create_time 倒序
  deleteFeedback(Long feedbackId)
  deleteFeedbacks(List<Long> feedbackIds)

AdminController 新增 3 个映射，风格与歌单模块保持一致。
```

### 5.3 缓存约定

- 缓存名统一 `cacheNames = "feedbackCache"`（**不要省略**，否则抛 `IllegalStateException`）；
- 列表查询 `@Cacheable(cacheNames = "feedbackCache", key = "#dto.pageNum + '-' + ...")`；
- 单个删除 / 批量删除统一 `@CacheEvict(cacheNames = "feedbackCache", allEntries = true)`；
- 反馈与歌曲、歌单、轮播图互相独立，写操作不需要失效其它缓存。

### 5.4 校验

- 列表查询的 `pageNum` / `pageSize` 与前端的其它列表接口一致，由前端必传；
- 删除先校验反馈存在，非法 id 返回业务失败而不是 500；
- 批量删除空数组返回失败提示。

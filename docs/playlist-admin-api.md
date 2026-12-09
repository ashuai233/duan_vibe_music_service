# 歌单管理页面接口文档（管理端）

> 对应前端页面：`vibe-music-admin/src/views/playlist`（侧边栏"歌单管理"）
> 前端工程位置：`D:/code/2026/vibe_music/vibe-music-admin`
> 后端工程：`duan_vibe_music`（本文档所在仓库）
> 生成日期：2026-12-09

---

## 1. 页面概述与接口统计

页面结构：顶部搜索栏（歌单 / 风格）+ 歌单分页表格 + 新增/修改弹窗 + 封面上传弹窗。

本页面共调用 **6 个接口**：

| # | 页面操作 | 方法 | 路径 | 前端函数（`src/api/system.ts`） | 后端状态 |
|---|---|---|---|---|---|
| 1 | 进入页面、搜索、重置、分页、增删改后刷新 | POST | `/admin/getAllPlaylists` | `getPlaylistList`（:258） | ✅ 已实现 |
| 2 | 点击「新增歌单」提交表单 | POST | `/admin/addPlaylist` | `addPlaylist`（:270） | ✅ 已实现 |
| 3 | 点击「修改」提交表单 | PUT | `/admin/updatePlaylist` | `updatePlaylist`（:282） | ✅ 已实现 |
| 4 | 下拉「更多 → 上传封面」 | PATCH | `/admin/updatePlaylistCover/{id}`（multipart） | `updatePlaylistCover`（:294） | ✅ 已实现 |
| 5 | 点击「删除」 | DELETE | `/admin/deletePlaylist/{id}` | `deletePlaylist`（:307） | ✅ 已实现 |
| 6 | 勾选后「批量删除」 | DELETE | `/admin/deletePlaylists` | `deletePlaylists`（:315） | ✅ 已实现 |

补充说明：

- 页面没有"获取风格下拉"/"获取上传地址"之类的辅助接口，17 个风格选项是**前端硬编码**的（`views/playlist/index.vue:70-86`、`form/index.vue:17-35`）；
- 「更多」按钮本身绑定的是 `handleUpdate(row)`，实现只是 `console.log(row)`（`utils/hook.tsx:112-114`），**不发请求**；
- 单条/批量删除成功后会重新调用列表接口刷新表格。

前端关键代码位置：

- 页面逻辑：`src/views/playlist/utils/hook.tsx`
- 列表页：`src/views/playlist/index.vue`
- 新增/修改表单：`src/views/playlist/form/index.vue`
- 表单校验规则：`src/views/playlist/utils/rule.ts`

页面数据流：

```text
进入页面（onMounted）
  → onSearch()
      → POST /admin/getAllPlaylists（pageNum=1, pageSize=10, title=null, style=null）
      → 成功：dataList = data.items，pagination.total = data.total
搜索 / 重置 / 翻页 / 改每页条数
  → 重新 POST /admin/getAllPlaylists
新增 / 修改 / 上传封面 / 删除 / 批量删除
  → 调用对应写接口
  → 成功后重新 POST /admin/getAllPlaylists
```

> **实现前截图"共 0 条 / 暂无数据"的原因**：后端 `AdminController` 当时没有 `/admin/getAllPlaylists`，
> 请求返回 404，axios 进入 reject，`onSearch()` 的 `catch` 提示"会话过期，请重新登录"
> 并把 `dataList` 置空；`loading` 在 500ms 后关闭，所以表格显示"暂无数据"。
> 数据库 `tb_playlist` 实际有 17 条种子数据（`sql/vibe_music.sql:1207-1223`，id 2~18），
> 后端补齐后即可正常展示。

---

## 2. 公共约定

### 2.1 基础地址

```text
http://localhost:8080        // src/utils/http/index.ts:19
```

### 2.2 请求头

```http
Authorization: <accessToken>   // 前端原样拼接，无 Bearer 前缀
Content-Type: application/json // multipart 上传时为 multipart/form-data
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
  "data": {
    "total": 17,
    "items": []
  }
}
```

- `code === 0` 视为成功，前端据此提示成功/失败；
- 后端 `PageResult` 只有 `total` 和 `items` 两个字段，前端也**只读这两个字段**，无需额外补 `pageSize/currentPage`；
- 注意前端字段名是 `items`（不是 `records`），`PageResult` 已一致。

### 2.4 字段约定

- `playlistId`：对应数据库 `tb_playlist.id`；
- `coverUrl`：对应数据库 `tb_playlist.cover_url`，前端拿到后映射为表格的 `cover`；
- `style`：**单个风格字符串**（不同于歌曲接口的逗号分隔多风格），如 `"摇滚"`；
- 歌单表没有创建时间/状态等字段（见 `sql/vibe_music.sql:1195-1202`）：

| 数据库列 | 类型 | 说明 |
|---|---|---|
| id | bigint | 歌单 id，自增 |
| title | varchar(255) | 歌单标题，NOT NULL |
| cover_url | varchar(255) | 封面地址，可为 NULL |
| introduction | text | 歌单简介，可为 NULL |
| style | varchar(255) | 歌单风格，可为 NULL |

---

## 3. 接口详情

### 3.1 分页查询歌单

```http
POST /admin/getAllPlaylists
Content-Type: application/json
```

- 前端调用：`getPlaylistList(toRaw(form))`，`hook.tsx:183`
- 请求体（`form` 对象原样提交）：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| pageNum | Integer | 是 | 页码，从 1 开始 |
| pageSize | Integer | 是 | 每页数量，默认 10 |
| title | String | 否 | 歌单标题，模糊匹配；未输入为 `null` |
| style | String | 否 | 风格，精确匹配；未选择为 `null` |

```json
{ "pageNum": 1, "pageSize": 10, "title": null, "style": null }
```

- 响应 `data.items` 中每个元素（建议 VO 字段）：

| 字段 | 类型 | 说明 |
|---|---|---|
| playlistId | Long | 歌单 id |
| title | String | 歌单标题 |
| coverUrl | String | 封面地址（前端映射为 `cover` 展示） |
| style | String | 风格 |
| introduction | String | 简介（前端超过 60 字截断展示） |

```json
{
  "code": 0,
  "message": "操作成功",
  "data": {
    "total": 17,
    "items": [
      {
        "playlistId": 2,
        "title": "朋克摇滚 | 简单直接的原始呐喊",
        "coverUrl": "http://localhost:9000/vibe-music-data/playlists/c2590654-....-blob",
        "style": "朋克",
        "introduction": "朋克起源于1960年代的车库摇滚……"
      }
    ]
  }
}
```

- 建议查询语义：

```sql
WHERE (#{title} IS NULL OR title LIKE CONCAT('%', #{title}, '%'))
  AND (#{style} IS NULL OR style = #{style})
ORDER BY id DESC
```

- 当前后端：**已实现**。

---

### 3.2 新增歌单

```http
POST /admin/addPlaylist
Content-Type: application/json
```

- 前端调用：`addPlaylist(curData)`，`hook.tsx:249`
- 请求体（弹窗 `formInline` 原样提交）：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| title | String | 是 | 歌单标题（前端仅校验非空字符串） |
| style | String | 否 | 风格 |
| introduction | String | 否 | 简介 |

> 前端还会多传 `formTitle: "新增"` 和 `playlistId: ""` 两个字段。
> 后端 AddDTO **不要声明 `playlistId`**：它是空字符串，若声明成 `Long` 且序列化严格会报错；
> Spring Boot 默认忽略未知字段，直接不声明即可。

```json
{
  "formTitle": "新增",
  "playlistId": "",
  "title": "测试歌单",
  "style": "摇滚",
  "introduction": "这是一段简介"
}
```

- 建议后端行为：
  1. `@Valid` 校验 `title` 非空、长度 ≤ 255；
  2. `BeanUtils.copyProperties` → `insert`（`cover_url` 留空，等上传封面时再更新）；
  3. 返回 `Result.success()`。
- 当前后端：**已实现**。

---

### 3.3 修改歌单

```http
PUT /admin/updatePlaylist
Content-Type: application/json
```

- 前端调用：`updatePlaylist(curData)`，`hook.tsx:257`
- 请求体：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| playlistId | Long | 是 | 歌单 id（弹窗内只读展示） |
| title | String | 是 | 歌单标题 |
| style | String | 否 | 风格 |
| introduction | String | 否 | 简介 |

```json
{
  "formTitle": "修改",
  "playlistId": 2,
  "title": "朋克摇滚 | 简单直接的原始呐喊",
  "style": "朋克",
  "introduction": "朋克起源于1960年代的车库摇滚……"
}
```

- 建议后端行为：校验歌单存在 → `updateById` → 返回成功；不存在时返回 `code=1` 和明确提示，避免直接 500。
- 当前后端：**已实现**。

---

### 3.4 上传歌单封面

```http
PATCH /admin/updatePlaylistCover/{id}
Content-Type: multipart/form-data
```

- 前端调用：`updatePlaylistCover(row.playlistId, formData)`，`hook.tsx:298`
- 路径参数：`id` = playlistId
- 表单字段：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| cover | File | 是 | 裁剪后的封面 blob（无文件名，MinIO 需自行生成 UUID 文件名） |
| playlistId | String | 否 | 冗余字段（与路径参数重复），后端以路径参数为准 |

- 建议后端行为（与歌曲封面一致）：
  1. 校验歌单存在，读取旧 `cover_url`；
  2. 上传新封面到 MinIO `playlists/` 目录；
  3. 更新 `cover_url`；
  4. 删除旧封面文件，失败仅记日志，不影响主流程。
- 当前后端：**已实现**（复用 `MinioService` 的 `uploadFile/deleteFile`，见 `PlaylistServiceImpl#updatePlaylistCover`）。
- 注意：数据库种子数据中的封面都位于 `playlists/` 目录，新上传也应保持同一目录。

---

### 3.5 删除歌单

```http
DELETE /admin/deletePlaylist/{id}
```

- 前端调用：`deletePlaylist(row.playlistId)`，`hook.tsx:117`
- 路径参数：`id` = playlistId
- 建议后端行为：
  1. 查出歌单（拿 `cover_url`），不存在则返回失败提示；
  2. 删除数据库记录（`tb_playlist_binding` 和 `tb_comment.playlist_id` 均有外键 `ON DELETE CASCADE`，关联数据由数据库级联清理，见 `sql/vibe_music.sql:1234`、`:301`）；
  3. 删除 MinIO 中的封面文件，失败仅记日志。
- 当前后端：**已实现**。

---

### 3.6 批量删除歌单

```http
DELETE /admin/deletePlaylists
Content-Type: application/json
```

- 前端调用：`deletePlaylists(ids)`，`hook.tsx:163`
- 请求体：纯数字数组，如：

```json
[2, 3]
```

- 建议后端行为：
  1. `selectByIds` 查出所有封面地址（不存在的 id 跳过）；
  2. `deleteByIds`（关联绑定/评论由外键级联删除）；
  3. 逐个删除 MinIO 封面文件，失败仅记日志。
- 当前后端：**已实现**。

---

## 4. 接口与实现状态总览

| # | 接口 | 方法 | 依赖的实体/表 | 依赖的中间件 | 当前后端状态 |
|---|---|---|---|---|---|
| 1 | `/admin/getAllPlaylists` | POST | tb_playlist | — | ✅ 已实现 |
| 2 | `/admin/addPlaylist` | POST | tb_playlist | — | ✅ 已实现 |
| 3 | `/admin/updatePlaylist` | PUT | tb_playlist | — | ✅ 已实现 |
| 4 | `/admin/updatePlaylistCover/{id}` | PATCH | tb_playlist | MinIO | ✅ 已实现 |
| 5 | `/admin/deletePlaylist/{id}` | DELETE | tb_playlist、tb_playlist_binding、tb_comment | MinIO | ✅ 已实现 |
| 6 | `/admin/deletePlaylists` | DELETE | 同 5 | MinIO | ✅ 已实现 |

> 当前 `AdminController` 已实现用户、歌手、歌曲、歌单四组接口。
>
> 验证：2026-12-09 已通过真实接口冒烟测试 19 项（列表查询与字段契约、新增、修改、风格过滤、
> 封面上传与文件清理、单个/批量删除、参数校验、缓存失效），全部通过。

---

## 5. 后端补齐清单

> 以下清单已全部落地，实现代码见
> `model/entity/Playlist.java`、`model/dto/Playlist*DTO.java`、`model/dto/PlaylistAdminVO.java`、
> `mapper/PlaylistMapper.java`、`service/IPlaylistService.java`、`service/impl/PlaylistServiceImpl.java`、
> `controller/AdminController.java`。

### 5.1 模型

```
model/entity/Playlist.java          # tb_playlist
  playlistId     @TableId("id")
  title
  coverUrl       @TableField("cover_url")
  introduction
  style

model/dto/PlaylistQueryDTO.java     # pageNum, pageSize, title, style
model/dto/PlaylistAddDTO.java       # title(@NotBlank), style, introduction
model/dto/PlaylistUpdateDTO.java    # playlistId(@NotNull) + 同 AddDTO

model/dto/PlaylistAdminVO.java      # playlistId, title, coverUrl, style, introduction
```

> VO 字段名必须是 `coverUrl`，前端在 `hook.tsx:188-194` 手动映射为表格的 `cover`；
> 若返回 `cover` 或 `cover_url`，封面列会显示占位图。

### 5.2 Mapper / Service / Controller

```
mapper/PlaylistMapper.java
  extends BaseMapper<Playlist>       # 单表分页用 MyBatis-Plus 即可，无需 XML

IPlaylistService：
  getAllPlaylists(PlaylistQueryDTO)  # 分页 + 模糊/精确条件
  addPlaylist(PlaylistAddDTO)
  updatePlaylist(PlaylistUpdateDTO)
  updatePlaylistCover(Long playlistId, MultipartFile cover)
  deletePlaylist(Long playlistId)
  deletePlaylists(List<Long> playlistIds)

AdminController 新增 6 个映射，风格与歌曲模块保持一致。
```

### 5.3 缓存约定（沿用本项目已踩过的坑）

- 缓存名统一 `cacheNames = "playlistCache"`（**不要省略**，否则抛 `IllegalStateException`）；
- 列表查询 `@Cacheable(cacheNames = "playlistCache", key = "#dto.pageNum + '-' + ...")`；
- 新增/修改/上传封面/单个删除/批量删除统一
  `@CacheEvict(cacheNames = "playlistCache", allEntries = true)`；
- 歌单与歌曲互相独立，歌单写操作**不需要**失效 `songCache`；
- 注意本项目自定义了 `RedisCacheManager`，`spring.cache.redis.time-to-live`（10 分钟）实际不生效，缓存 TTL 为 6 小时。

### 5.4 校验与文件处理

- 新增/修改使用 `@Valid + BindingResult`（与 `addSong/updateSong` 一致），失败返回 `输入参数校验失败: ...`；
- `title` 对应 `varchar(255)`，建议 `@Size(max = 255)`；`style` 同样限长；
- 修改与封面上传先校验歌单存在，非法 id 返回业务失败而不是 500；
- 封面文件"先删旧、再传新、最后更新库"已在歌手/歌曲模块确认采用，歌单保持一致；删除歌单时先查 `cover_url` 再删库，最后清理 MinIO 文件，失败仅记日志；
- 批量删除前先 `selectByIds` 收集文件地址，避免删库后拿不到路径。

---

## 6. 前端相关待修正点（文档记录，非接口契约）

| 位置 | 现象 | 影响 |
|---|---|---|
| `views/playlist/index.vue:75` | 搜索下拉写的是「韩语流行」 | 数据库/表单用的是「韩国流行」，用该项搜索永远查不到数据 |
| `views/playlist/index.vue:141` | `pure-table` 的 `row-key="userId"` | 行数据里只有 `playlistId`，跨页保留勾选会失效，建议改为 `row-key="playlistId"` |
| `views/playlist/utils/hook.tsx:112` | `handleUpdate` 只 `console.log` | 「更多」按钮目前无实际功能 |
| `views/playlist/utils/hook.tsx:298` | 封面上传时路径与表单都传了 `playlistId` | 后端应以路径参数为准，表单字段可忽略 |

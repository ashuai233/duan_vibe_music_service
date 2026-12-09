# 歌曲管理页面接口文档（管理端）

> 对应前端页面：`vibe-music-admin/src/views/song`
> 前端工程位置：`D:/code/2026/vibe_music/vibe-music-admin`
> 后端工程：`duan_vibe_music`（本文档所在仓库）

---

## 1. 页面概述与数据流

页面结构：左侧歌手树 + 右侧歌曲分页表格。

| 操作 | 调用的接口 |
|---|---|
| 进入页面 | `GET /admin/getAllArtistNames` 加载左侧歌手树 |
| 点击歌手 / 搜索 / 分页 | `POST /admin/getAllSongsByArtist` 加载歌曲列表 |
| 新增歌曲 | `POST /admin/addSong` |
| 修改歌曲 | `PUT /admin/updateSong` |
| 上传封面 | `PATCH /admin/updateSongCover/{id}`（multipart） |
| 上传音频 | `PATCH /admin/updateSongAudio/{id}`（multipart） |
| 删除歌曲 | `DELETE /admin/deleteSong/{id}` |
| 批量删除歌曲 | `DELETE /admin/deleteSongs` |

前端关键代码位置：

- 接口定义：`src/api/system.ts:169-253`
- 页面逻辑：`src/views/song/utils/hook.tsx`
- 列表页：`src/views/song/index.vue`
- 歌手树：`src/views/song/tree.vue`
- 新增/修改表单：`src/views/song/form/index.vue`
- 上传音频弹窗：`src/views/song/form/upload.vue`

页面加载顺序（`hook.tsx` 的 `onMounted`）：

```text
进入页面
  → fetchArtists()：GET /admin/getAllArtistNames
      ├─ 成功：构建左侧树 → onSearch() 拉取歌曲列表
      └─ 失败：只提示错误，不再调用 onSearch()
  → onSearch()：POST /admin/getAllSongsByArtist（artistId 可为空 = 查全部）
```

> **当前截图现象解释**：后端还没有 `/admin/getAllArtistNames`，该请求 404，
> `fetchArtists()` 进入 catch，`onSearch()` 没有被调用，`loading` 一直是 `true`，
> 所以页面显示"暂无数据"且一直转圈。

---

## 2. 公共约定

### 2.1 基础地址

```text
http://localhost:8080        // src/utils/http/index.ts:19
```

### 2.2 请求头

前端为每个 `/admin/*` 请求都带上了 token：

```http
Authorization: <accessToken>   // 前端原样拼接，无 Bearer 前缀
```

当前后端还没有鉴权拦截器，token 暂时不会被校验。

### 2.3 统一响应体

```ts
// 普通响应
{ code: 0 | 1, message: string, data?: any }

// 分页响应（ResultTable）
{
  code: 0 | 1,
  message: string,
  data?: {
    total: number,        // 总条数
    items: any[],         // 当前页数据
    pageSize?: number,
    currentPage?: number
  }
}
```

与后端 `result.Result<T>`、`result.PageResult<T>` 完全对应。
`code === 0` 视为成功，前端据此判断是否提示成功。

### 2.4 日期与风格格式

- `releaseTime` / `birth`：字符串 `yyyy-MM-dd`（后端 `LocalDate` + `@JsonFormat`）
- `style`：**逗号分隔的字符串**，如 `"欧美流行,摇滚"`；前端展示时才 `split(",")` 成标签
- `duration`：字符串，单位为秒，如 `"196.98"`

---

## 3. 接口详情

### 3.1 获取所有歌手（左侧树）

```http
GET /admin/getAllArtistNames
```

- 参数：无
- 前端调用：`getAllArtists()`，`hook.tsx:205`
- 前端映射：`label = item.artistName`、`value = item.artistId`
- 响应：

```json
{
  "code": 0,
  "message": "操作成功",
  "data": [
    { "artistId": 134, "artistName": "Rihanna" },
    { "artistId": 125, "artistName": "中国广播民族乐团" }
  ]
}
```

> 注意 `data` 是**数组**，不是分页对象。对应参考后端的 `ArtistNameVO`。
> 当前后端：**未实现**。

---

### 3.2 分页查询歌曲

```http
POST /admin/getAllSongsByArtist
Content-Type: application/json
```

- 前端调用：`getSongList(form)`，`hook.tsx:234`
- 请求体（`SongAndArtistDTO`）：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| pageNum | Integer | 是 | 页码 |
| pageSize | Integer | 是 | 每页数量 |
| artistId | Long | 否 | 歌手 id；为空表示查全部歌曲 |
| songName | String | 否 | 歌名，模糊匹配 |
| album | String | 否 | 专辑，模糊匹配 |

```json
{ "pageNum": 1, "pageSize": 10, "artistId": 107, "songName": null, "album": null }
```

- 响应 `data.items` 中每个元素（`SongAdminVO`）：

| 字段 | 类型 | 说明 |
|---|---|---|
| songId | Long | 歌曲 id |
| songName | String | 歌名（数据库列 `name`） |
| artistName | String | 歌手名（`tb_artist.name`） |
| album | String | 专辑 |
| coverUrl | String | 封面地址 |
| audioUrl | String | 音频地址 |
| style | String | 曲风，逗号分隔 |
| releaseTime | String | 发行日期 `yyyy-MM-dd` |
| lyric | String | 歌词（管理员列表暂未展示） |
| duration | String | 时长（秒） |

```json
{
  "code": 0,
  "message": "操作成功",
  "data": {
    "total": 20,
    "items": [
      {
        "songId": 2,
        "songName": "Fool's Gold",
        "artistName": "Aaron Carter",
        "album": "LøVë",
        "coverUrl": "http://localhost:9000/vibe-music-data/songCovers/xxx-blob",
        "audioUrl": "http://localhost:9000/vibe-music-data/songs/xxx.mp3",
        "style": "欧美流行",
        "releaseTime": "2017-02-10",
        "lyric": null,
        "duration": "196.98"
      }
    ]
  }
}
```

- 参考 SQL 语义（`tb_song s LEFT JOIN tb_artist a`）：

```sql
WHERE (#{artistId} IS NULL OR s.artist_id = #{artistId})
  AND (#{songName} IS NULL OR s.name LIKE CONCAT('%', #{songName}, '%'))
  AND (#{album}   IS NULL OR s.album LIKE CONCAT('%', #{album}, '%'))
ORDER BY s.release_time DESC
```

> 当前后端：**未实现**。

---

### 3.3 新增歌曲

```http
POST /admin/addSong
Content-Type: application/json
```

- 前端调用：`addSong(curData)`，`hook.tsx:329`
- 请求体（`SongAddDTO`）：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| artistId | Long | 是 | 歌手 id（取自左侧选中节点） |
| songName | String | 是 | 歌名 |
| album | String | 是 | 专辑 |
| style | String | 否 | 逗号分隔曲风，如 `"流行,摇滚"` |
| releaseTime | String | 是 | 发行日期 `yyyy-MM-dd` |

> 前端还会多传 `title`、`artistName`、`songId` 三个字段（弹窗表单对象原样提交），
> 后端 DTO 不声明它们即可，Spring Boot 默认忽略未知字段。

- 参考后端行为：
  1. `BeanUtils.copyProperties` → `insert`；
  2. 按 `artistId + songName + album` 回查刚插入的记录，拿到 `songId`；
  3. 将 `style` 按逗号拆分，在 `tb_style` 中查风格 id，写入 `tb_genre(song_id, style_id)`。
- 当前后端：**未实现**（`tb_song`、`tb_style`、`tb_genre` 表均已在 SQL 中）。

---

### 3.4 修改歌曲

```http
PUT /admin/updateSong
Content-Type: application/json
```

- 前端调用：`updateSong(curData)`，`hook.tsx:340`
- 请求体（`SongUpdateDTO`）：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| songId | Long | 是 | 歌曲 id |
| artistId | Long | 是 | 歌手 id |
| songName | String | 是 | 歌名 |
| album | String | 是 | 专辑 |
| style | String | 否 | 逗号分隔曲风 |
| releaseTime | String | 是 | 发行日期 |

- 参考后端行为：校验歌曲存在 → `updateById` → 删除该歌曲在 `tb_genre` 的旧映射 → 按新 `style` 重新插入。
- 当前后端：**未实现**。

---

### 3.5 上传封面

```http
PATCH /admin/updateSongCover/{id}
Content-Type: multipart/form-data
```

- 前端调用：`updateSongCover(row.songId, formData)`，`hook.tsx:381`
- 路径参数：`id` = songId
- 表单字段：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| cover | File | 是 | 封面图片（前端裁剪后的 blob） |
| songId | String | 否 | 冗余字段，后端可忽略 |

- 参考后端行为：上传到 MinIO `songCovers/` 目录 → 删除旧封面文件 → 更新 `cover_url`。
- 当前后端：**未实现**（`MinioService` 已具备 `uploadFile/deleteFile`，可直接复用）。

---

### 3.6 上传音频

```http
PATCH /admin/updateSongAudio/{id}
Content-Type: multipart/form-data
```

- 前端调用：`updateSongAudio(songId, formData)`，`upload.vue:66`
- 路径参数：`id` = songId
- 表单字段：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| audio | File | 是 | 仅支持 `.mp3`（前端已校验） |
| duration | String | 是 | 音频时长（秒，两位小数），如 `"196.98"` |

- 参考后端行为：上传到 MinIO `songs/` 目录 → 删除旧音频文件 → 更新 `audio_url` 和 `duration`。
- 当前后端：**未实现**。

---

### 3.7 删除歌曲

```http
DELETE /admin/deleteSong/{id}
```

- 前端调用：`deleteSong(row.songId)`，`hook.tsx:138`
- 参考后端行为：查出歌曲 → 删除 MinIO 中的封面和音频文件 → 删除数据库记录。
- 当前后端：**未实现**。

---

### 3.8 批量删除歌曲

```http
DELETE /admin/deleteSongs
Content-Type: application/json
```

- 前端调用：`deleteSongs(ids)`，`hook.tsx:184`
- 请求体：纯数字数组，如 `[2, 3, 5]`
- 参考后端行为：`selectByIds` 查出封面/音频地址 → 逐个删除 MinIO 文件 → `deleteByIds`（`tb_genre` 由外键级联删除）。
- 当前后端：**未实现**。

---

## 4. 接口与实现状态总览

| # | 接口 | 方法 | 依赖的实体/表 | 当前后端状态 |
|---|---|---|---|---|
| 1 | `/admin/getAllArtistNames` | GET | tb_artist | ❌ 未实现 |
| 2 | `/admin/getAllSongsByArtist` | POST | tb_song + tb_artist | ❌ 未实现 |
| 3 | `/admin/addSong` | POST | tb_song、tb_style、tb_genre | ❌ 未实现 |
| 4 | `/admin/updateSong` | PUT | tb_song、tb_genre | ❌ 未实现 |
| 5 | `/admin/updateSongCover/{id}` | PATCH | tb_song、MinIO | ❌ 未实现 |
| 6 | `/admin/updateSongAudio/{id}` | PATCH | tb_song、MinIO | ❌ 未实现 |
| 7 | `/admin/deleteSong/{id}` | DELETE | tb_song、MinIO | ❌ 未实现 |
| 8 | `/admin/deleteSongs` | DELETE | tb_song、MinIO | ❌ 未实现 |

> 当前后端 `AdminController` 只实现了用户管理、歌手管理两组接口，因此该页面无法正常使用。

---

## 5. 后端补齐清单

### 5.1 模型

```
model/entity/Song.java              # tb_song
  songId     @TableId("id")
  artistId   @TableField("artist_id")
  songName   @TableField("name")
  album / lyric / duration / style
  coverUrl   @TableField("cover_url")
  audioUrl   @TableField("audio_url")
  releaseTime @TableField("release_time")

model/dto/SongAndArtistDTO.java     # pageNum, pageSize, artistId, songName, album
model/dto/SongAddDTO.java           # artistId, songName, album, style, releaseTime
model/dto/SongUpdateDTO.java        # songId + 同 AddDTO

model/vo/ArtistNameVO.java          # artistId, artistName
model/vo/SongAdminVO.java           # 列表返回对象（见 3.2）
```

### 5.2 Mapper / Service

```
mapper/SongMapper.java
  extends BaseMapper<Song>
  IPage<SongAdminVO> getSongsWithArtistName(Page<SongAdminVO> page,
          @Param("artistId") Long artistId,
          @Param("songName") String songName,
          @Param("album") String album);   // @Select 联表查询

IArtistService#getAllArtistNames()  → Result<List<ArtistNameVO>>
ISongService：
  getAllSongsByArtist(SongAndArtistDTO)
  addSong(SongAddDTO)
  updateSong(SongUpdateDTO)
  updateSongCover(Long songId, MultipartFile cover)
  updateSongAudio(Long songId, MultipartFile audio, String duration)
  deleteSong(Long songId)
  deleteSongs(List<Long> songIds)
```

### 5.3 缓存约定（沿用本项目已踩过的坑）

- 缓存名统一 `cacheNames = "songCache"`，**不要省略**，否则启用 `@EnableCaching` 后每次调用抛
  `IllegalStateException: No cache could be resolved ...`；
- 查询接口 `@Cacheable(cacheNames = "songCache", key = "...")`；
- 所有写操作（增删改、封面上传、音频上传）加
  `@CacheEvict(cacheNames = "songCache", allEntries = true)`；
- 参考后端的 `@Cacheable(key = ...)` 没写缓存名，是原项目的 bug，不要照抄。

### 5.4 其他注意

- `tb_song.release_time` 为 `NOT NULL`，`artist_id` 也是 `NOT NULL`，新增时要校验；
- `tb_song` 对 `tb_artist` 有外键 `ON DELETE CASCADE`，删除歌手会级联删除歌曲，
  建议歌手删除时同时清理对应的封面/音频文件（当前 `ArtistServiceImpl` 只删了歌手头像）；
- 风格有两份数据：`tb_song.style`（逗号字符串，列表展示用）和 `tb_genre` 映射表；
  若客户端也依赖 `tb_genre`，增改时必须同步维护；
- 封面/音频上传要"先删旧、再传新、最后更新库"（与歌手头像一致），失败时避免留下孤儿文件。
```

# 首页（数据统计）接口文档（管理端）

> 对应前端页面：`vibe-music-admin/src/views/welcome`（侧边栏"首页"）
> 前端工程位置：`D:/code/2026/vibe_music/vibe-music-admin`
> 后端工程：`duan_vibe_music`（本文档所在仓库）
> 生成日期：2026-12-09

---

## 1. 页面概述与接口统计

页面结构：4 张统计卡片（用户数量、歌手数量、歌曲数量、歌单数量）+ 3 个图表（歌曲类型比例、歌手国籍分布、歌手性别比例）。

本页面共调用 **4 类接口**（前端 `useChartData.ts` 用 `Promise.all` 并行发出 **22 个请求**）：

| # | 接口 | 方法 | 前端函数（`src/api/data.ts`） | 调用次数 | 后端状态 |
|---|---|---|---|---|---|
| 1 | `/admin/getAllUsersCount` | GET | `getAllUsersCount`（:6） | 1 | ✅ 已实现 |
| 2 | `/admin/getAllArtistsCount`（可带 `gender`/`area`） | GET | `getAllArtistsCount`（:17） | 1 + 6 + 2 = 9 | ✅ 已实现 |
| 3 | `/admin/getAllSongsCount`（可带 `style`） | GET | `getAllSongsCount`（:29） | 1 + 10 = 11 | ❌ 待实现 |
| 4 | `/admin/getAllPlaylistsCount`（可带 `style`） | GET | `getAllPlaylistsCount`（:41） | 1 | ❌ 待实现 |

调用明细：

- 总数：用户 ×1、歌手 ×1、歌曲 ×1、歌单 ×1；
- 歌曲类型 ×10：`欧美流行、华语流行、粤语流行、韩国流行、古典、嘻哈说唱、摇滚、电子、节奏布鲁斯、轻音乐`（`useChartData.ts:41-52`）；
- 歌手国籍 ×6：`美国、中国、韩国、日本、德国、英国`（`useChartData.ts:54`）；
- 歌手性别 ×2：`0、1`（`useChartData.ts:56`）。

> **为什么首页此前所有数字都是 0**：前端 `fetchData()` 使用 `Promise.all` 汇总 22 个响应，
> 只要**任意一个**响应无效（`code !== 0` 或 `data` 不能转成数字）就会 `allSuccess = false`，
> 然后调用 `resetCounts()` 把**全部**计数（包括已经成功的用户、歌手数量）重置为 0。
> 此前歌曲、歌单统计接口返回 404，因此首页四张卡片全部显示 0。补齐第 3、4 个接口后即可正常显示。

前端关键代码位置：

- 页面：`src/views/welcome/index.vue`
- 数据拉取与汇总：`src/views/welcome/hooks/useChartData.ts`
- 折线图卡片中的趋势线数据（`ChartLine` 的 `data`）是**前端硬编码**的装饰数据，不来自接口；
- 环形图/柱状图/饼图的数据均由上述统计接口的返回值组合而成。

---

## 2. 公共约定

### 2.1 基础地址与请求头

```text
http://localhost:8080
Authorization: <accessToken>
```

当前后端还没有鉴权拦截器，token 暂时不会被校验。

### 2.2 统一响应体

4 个接口均为普通响应（后端 `result.Result<Long>`），`data` **必须是数字**：

```json
{ "code": 0, "message": "操作成功", "data": 123 }
```

> 前端执行 `Number(response.data)`，`data` 不能是对象或字符串描述。数据库 `count` 结果直接返回即可。

### 2.3 统计口径

| 接口 | 数据表 | 过滤条件 |
|---|---|---|
| 用户数量 | `tb_user` | 无 |
| 歌手数量 | `tb_artist` | `gender` 精确匹配、`area` 精确匹配，均可选 |
| 歌曲数量 | `tb_song` | `style` 可选；歌曲风格为**逗号分隔的多值**，须按单个风格 token 匹配 |
| 歌单数量 | `tb_playlist` | `style` 可选，单值精确匹配 |

---

## 3. 接口详情

### 3.1 获取用户数量

```http
GET /admin/getAllUsersCount
```

- 无参数。
- 响应：

```json
{ "code": 0, "message": "操作成功", "data": 67 }
```

- 当前后端：**已实现**（`UserServiceImpl#getAllUsersCount`，无缓存）。

### 3.2 获取歌手数量

```http
GET /admin/getAllArtistsCount?gender=0&area=中国
```

- Query 参数（均可选）：

| 字段 | 类型 | 说明 |
|---|---|---|
| gender | Integer | 性别：0-男，1-女（前端固定传 0/1） |
| area | String | 国籍/地区，精确匹配，如 `"中国"` |

- 无参数时为歌手总数；只传一个参数时按该条件过滤；两个都传时同时生效。
- 响应：

```json
{ "code": 0, "message": "操作成功", "data": 42 }
```

- 当前后端：**已实现**（`ArtistServiceImpl#getAllArtistsCount`，`artistCache`，key 为 `count-{gender|all}-{area|all}`）。

### 3.3 获取歌曲数量

```http
GET /admin/getAllSongsCount?style=摇滚
```

- Query 参数（可选）：

| 字段 | 类型 | 说明 |
|---|---|---|
| style | String | 歌曲风格，**单个风格**（不是逗号分隔列表） |

- 无参数（或 `style` 为空）时返回歌曲总数；传 `style` 时统计**包含该风格**的歌曲。
- 歌曲的 `style` 列存储的是逗号分隔的多风格，如 `"欧美流行,摇滚"`，因此必须按 token 匹配，
  推荐 SQL：`FIND_IN_SET(#{style}, style) > 0`，不要用 `LIKE '%style%'`（会把 `流行` 误匹配到 `欧美流行` 等子串）。
- 响应：

```json
{ "code": 0, "message": "操作成功", "data": 88 }
```

- 当前后端：**待实现**。

### 3.4 获取歌单数量

```http
GET /admin/getAllPlaylistsCount?style=摇滚
```

- Query 参数（可选）：

| 字段 | 类型 | 说明 |
|---|---|---|
| style | String | 歌单风格，单值精确匹配 |

- 无参数（或 `style` 为空）时返回歌单总数；传 `style` 时按风格精确过滤。
- 响应：

```json
{ "code": 0, "message": "操作成功", "data": 17 }
```

- 当前后端：**待实现**。

---

## 4. 接口与实现状态总览

| # | 接口 | 方法 | 依赖的实体/表 | 依赖的中间件 | 当前后端状态 |
|---|---|---|---|---|---|
| 1 | `/admin/getAllUsersCount` | GET | tb_user | — | ✅ 已实现 |
| 2 | `/admin/getAllArtistsCount` | GET | tb_artist | — | ✅ 已实现 |
| 3 | `/admin/getAllSongsCount` | GET | tb_song | — | ❌ 待实现 |
| 4 | `/admin/getAllPlaylistsCount` | GET | tb_playlist | — | ❌ 待实现 |

---

## 5. 后端实现清单

### 5.1 Service / Controller

```
ISongService：
  getAllSongsCount(String style)       # 风格按 FIND_IN_SET 匹配

IPlaylistService：
  getAllPlaylistsCount(String style)   # 风格精确匹配

AdminController：
  GET /admin/getAllSongsCount
  GET /admin/getAllPlaylistsCount
```

### 5.2 缓存约定

- 歌曲数量：`@Cacheable(cacheNames = "songCache", key = "'count-' + (#style ?: 'all')")`；
- 歌单数量：`@Cacheable(cacheNames = "playlistCache", key = "'count-' + (#style ?: 'all')")`；
- 歌曲、歌单的既有写操作已经统一 `@CacheEvict(allEntries = true)`，统计缓存会随写操作自动失效，无需额外改动；
- 用户数量当前无缓存；歌手数量使用 `artistCache`。

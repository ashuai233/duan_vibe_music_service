# 轮播图管理页面接口文档（管理端）

> 对应前端页面：`vibe-music-admin/src/views/banner`（侧边栏"轮播图管理"）
> 前端工程位置：`D:/code/2026/vibe_music/vibe-music-admin`
> 后端工程：`duan_vibe_music`（本文档所在仓库）
> 生成日期：2026-12-09

---

## 1. 页面概述与接口统计

页面结构：顶部搜索栏（状态下拉）+ 轮播图分页表格（图片预览 + 状态开关 + 操作列）+ 新增/编辑图片裁剪弹窗。

本页面共调用 **6 个接口**：

| # | 页面操作 | 方法 | 路径 | 前端函数（`src/api/system.ts`） | 后端状态 |
|---|---|---|---|---|---|
| 1 | 进入页面、搜索、重置、分页、写操作后刷新 | POST | `/admin/getAllBanners` | `getBannerList`（:359） | ✅ 已实现 |
| 2 | 新增轮播图（裁剪后上传） | POST | `/admin/addBanner`（multipart） | `addBanner`（:371） | ✅ 已实现 |
| 3 | 编辑轮播图（重新裁剪上传） | PATCH | `/admin/updateBanner/{id}`（multipart） | `updateBanner`（:383） | ✅ 已实现 |
| 4 | 状态开关切换 | PATCH | `/admin/updateBannerStatus/{id}`（query） | `updateBannerStatus`（:395） | ✅ 已实现 |
| 5 | 单条删除 | DELETE | `/admin/deleteBanner/{id}` | `deleteBanner`（:406） | ✅ 已实现 |
| 6 | 勾选后批量删除 | DELETE | `/admin/deleteBanners` | `deleteBanners`（:414） | ✅ 已实现 |

> 实现前页面表格显示"共 0 条 / 暂无数据"的原因：后端没有 `/admin/getAllBanners`，请求返回 404，
> 前端 `onSearch()` 的 `catch` 提示"会话过期，请重新登录"并清空表格。
> 数据库 `tb_banner` 实际有 10 条种子数据（`sql/vibe_music.sql:273-282`，id 1~10）。

前端关键代码位置：

- 页面逻辑：`src/views/banner/utils/hook.tsx`
- 列表页：`src/views/banner/index.vue`
- 图片裁剪组件：`src/components/ReCropper`

页面数据流：

```text
进入页面（onMounted）
  → onSearch()
      → POST /admin/getAllBanners（pageNum=1, pageSize=5, bannerStatus=null）
      → 成功：dataList = data.items（bannerStatus 字符串映射为开关值），pagination.total = data.total
搜索 / 重置 / 翻页 / 改每页条数
  → 重新 POST /admin/getAllBanners
新增 / 编辑 / 状态切换 / 删除 / 批量删除
  → 调用对应写接口
  → 成功后重新 POST /admin/getAllBanners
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
Content-Type: application/json // 列表/批量删除；图片上传为 multipart/form-data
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
  "data": { "total": 10, "items": [] }
}
```

- `code === 0` 视为成功；
- 前端只读 `data.total` 与 `data.items`（字段名是 `items`，不是 `records`）。

### 2.4 字段约定

- `bannerId`：对应数据库 `tb_banner.id`；
- `bannerUrl`：对应数据库 `tb_banner.banner_url`；
- `bannerStatus`：**字符串** `"ENABLE"` / `"DISABLE"`，**不能直接返回数字 0/1**（原因见 3.1）；
- 数据库表结构（`sql/vibe_music.sql:263-268`）：

| 数据库列 | 类型 | 说明 |
|---|---|---|
| id | bigint | 轮播图 id，自增 |
| banner_url | varchar(255) | 轮播图地址，NOT NULL |
| status | tinyint | 状态：**0-启用，1-禁用**，NOT NULL |

> 种子数据中的图片都位于 MinIO `banners/` 目录，新上传也应保持同一目录。

---

## 3. 接口详情

### 3.1 分页查询轮播图

```http
POST /admin/getAllBanners
Content-Type: application/json
```

- 前端调用：`getBannerList(params)`，`hook.tsx:222`
- 请求体（`{ ...formData, ...pagination }` 整理后，`hook.tsx:216-219`）：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| pageNum | Integer | 是 | 页码，从 1 开始 |
| pageSize | Integer | 是 | 每页数量，默认 5 |
| bannerStatus | Integer | 否 | 状态过滤：0-启用，1-禁用；未选择为 `null` |

```json
{ "bannerStatus": null, "pageSize": 5, "pageNum": 1, "background": true }
```

> 请求体中的 `background` 是前端分页组件带来的多余字段，后端 DTO 不声明即可（Spring Boot 默认忽略未知字段）。

- 响应 `data.items` 中每个元素（VO 字段）：

| 字段 | 类型 | 说明 |
|---|---|---|
| bannerId | Long | 轮播图 id |
| bannerUrl | String | 图片地址 |
| bannerStatus | String | **`"ENABLE"` / `"DISABLE"`** |

```json
{
  "code": 0,
  "message": "操作成功",
  "data": {
    "total": 10,
    "items": [
      {
        "bannerId": 10,
        "bannerUrl": "http://localhost:9000/vibe-music-data/banners/....png",
        "bannerStatus": "DISABLE"
      }
    ]
  }
}
```

- **关键约定（前端映射逻辑 `hook.tsx:227-230`）**：

```ts
bannerStatus: item.bannerStatus === "ENABLE" ? 0 : 1
```

前端把 `"ENABLE"` 映射为开关值 0（开/启用），把**其它任何值**映射为 1（关/禁用）。
因此后端必须返回 `"ENABLE"` / `"DISABLE"` 字符串：数据库 `status=0` → `"ENABLE"`，`status=1` → `"DISABLE"`。
如果后端直接返回数字 `0`，`0 === "ENABLE"` 为 false，所有轮播图都会显示为禁用状态。

- 建议查询语义：

```sql
WHERE (#{bannerStatus} IS NULL OR status = #{bannerStatus})
ORDER BY id DESC
```

- 当前后端：**已实现**。

### 3.2 新增轮播图

```http
POST /admin/addBanner
Content-Type: multipart/form-data
```

- 前端调用：`addBanner(formData)`，`hook.tsx:341`
- 表单字段：

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| banner | File | 是 | 裁剪后的图片 blob，文件名 `banner_<时间戳>.png` |

- 建议后端行为：
  1. 上传图片到 MinIO `banners/` 目录；
  2. 插入 `tb_banner`，`status` 默认 **0（启用）**（已与需求方确认）；
  3. 插入失败时删除刚上传的文件，避免孤儿文件；
  4. 返回 `Result.success("添加成功")`。
- 当前后端：**已实现**。

### 3.3 编辑轮播图

```http
PATCH /admin/updateBanner/{id}
Content-Type: multipart/form-data
```

- 前端调用：`updateBanner(row.bannerId, formData)`，`hook.tsx:339`
- 路径参数：`id` = bannerId
- 表单字段：`banner`（File，必填，新裁剪的图片）

- 建议后端行为（与歌单封面一致）：
  1. 校验轮播图存在，读取旧 `banner_url`；
  2. 删除旧图片（失败仅记日志）；
  3. 上传新图片到 `banners/`；
  4. 更新 `banner_url`；更新失败则清理刚上传的新文件；
  5. 返回成功。
- 当前后端：**已实现**。

### 3.4 修改轮播图状态

```http
PATCH /admin/updateBannerStatus/{id}?status=0
```

- 前端调用：`updateBannerStatus(row.bannerId, newValue)`，`hook.tsx:107`
- 路径参数：`id` = bannerId
- Query 参数：`status` = 0（启用）/ 1（禁用）
- 请求无 body。

- 建议后端行为：
  1. 校验 `status` 只能是 0 或 1，否则返回 `MessageConstant.BANNER_STATUS_INVALID`（"轮播图状态无效"）；
  2. 校验轮播图存在，不存在返回"轮播图不存在"；
  3. `updateById` 更新状态。
- 当前后端：**已实现**。

### 3.5 删除轮播图

```http
DELETE /admin/deleteBanner/{id}
```

- 前端调用：`deleteBanner(row.bannerId)`，`hook.tsx:137`
- 路径参数：`id` = bannerId
- 建议后端行为：
  1. 查出轮播图（拿 `banner_url`），不存在则返回失败提示；
  2. 删除数据库记录；
  3. 删除 MinIO 中的图片文件，失败仅记日志。
- 当前后端：**已实现**。

### 3.6 批量删除轮播图

```http
DELETE /admin/deleteBanners
Content-Type: application/json
```

- 前端调用：`deleteBanners(ids)`，`hook.tsx:192`；`ids = getKeyList(selectionList, "bannerId")`
- 请求体：纯数字数组，如：

```json
[2, 3]
```

- 建议后端行为：
  1. 空数组返回失败提示；
  2. `selectByIds` 查出所有图片地址（不存在的 id 跳过）；
  3. `deleteByIds` 删除数据库记录；
  4. 逐个删除 MinIO 图片，失败仅记日志。
- 当前后端：**已实现**。

---

## 4. 接口与实现状态总览

| # | 接口 | 方法 | 依赖的实体/表 | 依赖的中间件 | 当前后端状态 |
|---|---|---|---|---|---|
| 1 | `/admin/getAllBanners` | POST | tb_banner | — | ✅ 已实现 |
| 2 | `/admin/addBanner` | POST | tb_banner | MinIO | ✅ 已实现 |
| 3 | `/admin/updateBanner/{id}` | PATCH | tb_banner | MinIO | ✅ 已实现 |
| 4 | `/admin/updateBannerStatus/{id}` | PATCH | tb_banner | — | ✅ 已实现 |
| 5 | `/admin/deleteBanner/{id}` | DELETE | tb_banner | MinIO | ✅ 已实现 |
| 6 | `/admin/deleteBanners` | DELETE | tb_banner | MinIO | ✅ 已实现 |

> 当前 `AdminController` 已实现用户、歌手、歌曲、歌单、轮播图、反馈六组接口。
>
> 验证：2026-12-09 已通过真实接口冒烟测试 42 项（列表查询与字段契约、状态过滤与字符串映射、
> 新增/编辑图片上传、状态切换与非法值校验、单/批量删除、参数校验、缓存失效、MinIO 文件清理），
> 全部通过。

---

## 5. 后端实现清单

### 5.1 模型

```
model/entity/Banner.java            # tb_banner
  bannerId     @TableId("id")
  bannerUrl    @TableField("banner_url")
  status       @TableField("status")   # 0-启用，1-禁用

model/dto/BannerQueryDTO.java       # pageNum(@NotNull), pageSize(@NotNull), bannerStatus
model/dto/BannerAdminVO.java        # bannerId, bannerUrl, bannerStatus(String)

mapper/BannerMapper.java
  extends BaseMapper<Banner>        # 单表分页用 MyBatis-Plus 即可，无需 XML
```

> VO 的 `bannerStatus` 必须是 `"ENABLE"` / `"DISABLE"`，映射规则见 3.1。

### 5.2 Service / Controller

```
IBannerService：
  getAllBanners(BannerQueryDTO)             # 分页 + 状态精确过滤，id 倒序
  addBanner(MultipartFile banner)           # 上传 banners/，status=0
  updateBanner(Long bannerId, MultipartFile banner)
  updateBannerStatus(Long bannerId, Integer status)
  deleteBanner(Long bannerId)
  deleteBanners(List<Long> bannerIds)

AdminController 新增 6 个映射，风格与歌单模块保持一致。
```

### 5.3 缓存约定

- 缓存名统一 `cacheNames = "bannerCache"`（**不要省略**，否则抛 `IllegalStateException`）；
- 列表查询 `@Cacheable(cacheNames = "bannerCache", key = "#dto.pageNum + '-' + ...")`；
- 新增/编辑/状态修改/单个删除/批量删除统一 `@CacheEvict(cacheNames = "bannerCache", allEntries = true)`；
- 轮播图与歌曲、歌单互相独立，写操作不需要失效其它缓存。

### 5.4 校验与文件处理

- `status` 只允许 0/1，非法值返回 `MessageConstant.BANNER_STATUS_INVALID`；
- 编辑、状态修改、删除先校验轮播图存在，非法 id 返回业务失败而不是 500；
- 新增默认 `status = 0`（启用）；
- 图片替换顺序沿用项目约定："先删旧、再传新、最后更新库"；
- 删除时先查 `banner_url` 再删库，最后清理 MinIO，失败仅记日志；
- 批量删除前先 `selectByIds` 收集文件地址，避免删库后拿不到路径。

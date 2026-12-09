# 歌手 / 歌曲管理模块学习笔记

> 关联文档：`docs/song-admin-api.md`（前端接口契约）
> 代码范围：`ArtistServiceImpl`、`SongServiceImpl`、`SongMapper`、`AdminController`
> 更新时间：2026-12-09

## 目录

- [一、模块概览](#一模块概览)
- [二、代码亮点](#二代码亮点)
- [三、难点与踩坑](#三难点与踩坑)
- [四、面试问答](#四面试问答)
- [五、可扩展主题](#五可扩展主题)

---

## 一、模块概览

### 1.1 分层与文件

| 层 | 文件 | 职责 |
|---|---|---|
| Controller | `controller/AdminController.java` | 路由、参数校验、调用 Service |
| Service | `service/impl/ArtistServiceImpl.java`、`service/impl/SongServiceImpl.java` | 业务逻辑、缓存、文件清理 |
| Mapper | `mapper/ArtistMapper.java`、`mapper/SongMapper.java` + `resources/mapper/*.xml` | 单表 CRUD + 联表分页查询 |
| Entity | `model/entity/Artist.java`、`model/entity/Song.java` | 与数据库表一一对应 |
| DTO | `model/dto/Artist*DTO`、`model/dto/Song*DTO` | 接收前端参数，承载校验规则 |
| VO | `model/dto/ArtistNameVO`、`model/dto/SongAdminVO` | 返回给前端的视图对象 |

### 1.2 一次分页查询的调用链

```text
前端 POST /admin/getAllSongsByArtist
  → AdminController.getAllSongsByArtist
  → SongServiceImpl.getAllSongsByArtist（@Cacheable 拦截）
      ├─ 缓存命中：直接返回 Redis 中的 Result
      └─ 缓存未命中：
          SongMapper.getSongsWithArtistName（XML 联表分页）
          → PaginationInnerInterceptor 自动拼 LIMIT + COUNT
          → 结果写入 songCache
  → Result<PageResult<SongAdminVO>> 返回前端
```

### 1.3 跨模块依赖

```text
ArtistServiceImpl ──依赖──> SongMapper      （删除歌手时预查歌曲文件）
SongServiceImpl   ──依赖──> MinioService    （封面/音频上传与删除）
AdminController   ──依赖──> IArtistService、ISongService
```

---

## 二、代码亮点

### 2.1 模型分层：Entity / DTO / VO 各司其职

- **Entity** 只关心表结构，例如 `Song.songName` 通过 `@TableField("name")` 映射数据库列 `name`；
- **DTO** 只关心入参和校验，例如 `SongAddDTO` 的 `@NotBlank`、`@Size`、`@JsonFormat`；
- **VO** 只关心出参，例如 `SongAdminVO` 把联表得到的 `artistName` 一并返回，避免前端二次请求。

好处：接口契约与数据库结构解耦，实体加字段不会泄露到前端，前端字段改名也不会污染实体。

### 2.2 缓存：命名空间 + AOP + 写操作全量失效

```java
@Cacheable(cacheNames = "songCache",
        key = "#songAndArtistDTO.pageNum + '-' + ...")
public Result<PageResult<SongAdminVO>> getAllSongsByArtist(...) { ... }

@CacheEvict(cacheNames = "songCache", allEntries = true)
public Result addSong(SongAddDTO songAddDTO) { ... }
```

- **必须写 `cacheNames`**：不写会直接 `IllegalStateException`（见 3.1）；
- 分页条件组合多，无法精确删除某一条缓存，所以写操作统一 `allEntries = true`；
- 歌手改名/删除会影响歌曲列表中的 `artistName`，因此这两个操作的 `@CacheEvict` 同时失效 `artistCache` 和 `songCache`。

### 2.3 文件更新采用"补偿"思路

以更换歌曲封面为例：

```text
查歌曲（不存在直接返回）
→ 删除旧封面（失败只记日志）
→ 上传新封面（失败直接返回，状态一致：没有头像）
→ 更新数据库
    └─ 更新失败 → 删除刚上传的新文件（补偿，避免孤儿文件）
```

虽然数据库和 MinIO 无法放进同一个本地事务，但通过"失败补偿 + 删除幂等"把不一致窗口缩到最小。

### 2.4 联表分页，避免 N+1

歌曲列表需要展示歌手的姓名，如果先分页查歌曲、再逐条查歌手，就是 N+1。这里用一条 SQL 解决：

```sql
SELECT s.id AS songId, s.name AS songName, ..., a.name AS artistName
FROM tb_song s
LEFT JOIN tb_artist a ON s.artist_id = a.id
WHERE ...
ORDER BY s.release_time DESC
```

配合 `PaginationInnerInterceptor`，COUNT 与 LIMIT 由插件自动生成，不需要手写分页 SQL。

### 2.5 数据库外键级联 + 应用层文件清理

`tb_song.artist_id` 上有 `ON DELETE CASCADE`，删除歌手时数据库会自动删掉其歌曲。但 MinIO 里的封面/音频不会自动消失，所以 `deleteArtist`：

```text
先查歌手歌曲的 coverUrl / audioUrl
→ 删除歌手（外键级联删除歌曲记录）
→ 删除歌手头像 + 所有歌曲文件（失败仅记日志）
→ 失效 artistCache 和 songCache
```

### 2.6 批量操作走单条 SQL

```java
songMapper.deleteByIds(songIds);   // DELETE ... WHERE id IN (...)
```

而不是在循环里逐条 `deleteById`，减少网络往返。

### 2.7 入参校验 + 统一响应

`addSong` / `updateSong` 使用 `@Valid + BindingResult`，校验失败返回项目统一的 `Result`，而不是抛出 400 让前端处理异常：

```json
{ "code": 1, "message": "输入参数校验失败: 歌名不能为空; ", "data": null }
```

### 2.8 代码风格统一

- Lambda 条件构造器：`Wrappers.<Artist>lambdaQuery()`，列名写错在编译期暴露；
- 条件式 `eq(condition, ...)` / `like(condition, ...)`，避免 `if` 堆积；
- 实体 `@Accessors(chain = true)`，支持链式 setter；
- `@Slf4j` 统一日志，失败文件删除记录 `warn` 而不是打断主流程。

---

## 三、难点与踩坑

### 3.1 `@Cacheable` 不写 `cacheNames` 会直接抛异常

Spring 在**每次方法调用前**解析缓存名，集合为空时 `CacheAspectSupport.getCaches()` 抛出：

```
IllegalStateException: No cache could be resolved for '...' using resolver '...'.
At least one cache should be provided per cache operation.
```

注意：这不是"缓存未命中才报错"，而是命中与否都会在方法执行前抛异常。

### 3.2 Redis 序列化与 `ImmutableCollections`

项目 `RedisConfig` 开启了 `activateDefaultTyping`，Jackson 会写入运行时类型。`Stream.toList()` 返回的是 JDK 内部类 `ImmutableCollections$ListN`，反序列化容易报：

```
Cannot construct instance of `java.util.ImmutableCollections$ListN`
```

因此缓存值里需要构造可变集合时统一用 `Collectors.toList()`（ArrayList）；MyBatis 返回的记录本身是 `ArrayList`，可以直接缓存。

### 3.3 自定义 `RedisCacheManager` 会覆盖 `spring.cache.redis.time-to-live`

`application.yml` 里配置了 10 分钟，但 `RedisConfig` 自己声明了 `RedisCacheManager` Bean（6 小时），Boot 的自动配置随之失效。实际 TTL 以 `RedisConfig` 为准，配置里的值不会生效——排查缓存过期时间时很容易被误导。

### 3.4 缓存 key 设计：`null` 会变成字符串 `"null"`

SpEL 的 `+` 拼接会把 `null` 转成字面量 `"null"`，两个不同条件可能拼出相同 key，返回错误数据。更稳妥的方式：

- 使用带 `equals/hashCode` 的 DTO 整体作为 key（Lombok `@Data` 已生成）；
- 或给每个字段加前缀，并先对参数做 normalize（trim、空白转 null）。

### 3.5 数据库与对象存储没有分布式事务

典型做法三种：

1. **先删库、再删文件**：最坏产生孤儿文件，接口仍成功（本项目删除逻辑）；
2. **先删旧文件、再传新文件、再更新库**：上传失败会让记录失去文件（本项目更新逻辑，按需求选择）；
3. **先传新文件、更新库、再删旧文件**：数据最安全，但可能残留旧文件。

无论哪种，都要有补偿或定时清理兜底（例如扫描 `tb_song` 中不存在的 URL）。

### 3.6 先删后改 vs 先改后删

这是**业务一致性与可用性的权衡**，面试常问"如何保证文件和数据库一致"。答案不是"用事务"，而是承认限制，并说明：

- 选择不一致窗口更小、影响更轻的顺序；
- 删除 MinIO 对象是幂等的（对象不存在也不报错），可以安全重试；
- 记录日志 + 定期对账清理。

### 3.7 字段契约：实体叫 `artistName`，数据库列叫 `name`

前端固定使用 `artistName`（列表、搜索、表单都是），如果实体直接叫 `name`，JSON 返回 `"name"`，前端取不到值。解决方式：

```java
@TableField("name")
private String artistName;
```

**实体字段名服务于接口契约，`@TableField` 负责映射物理列名。**

### 3.8 `@Valid` 不写等于没校验

`@NotBlank` 等注解只有在参数前加 `@Valid` 才会触发；`BindingResult` 必须紧跟在被校验参数后面，否则拿不到错误信息。Controller 里不声明 `BindingResult` 时，校验失败会抛 `MethodArgumentNotValidException`，返回 400 而不是项目的统一响应体。

### 3.9 删除歌手时的缓存联动

歌曲列表联表了 `artistName`，如果歌手改名或删除后只清 `artistCache`，歌曲列表会继续显示旧名字。这类**派生数据**要顺着依赖关系失效缓存，是缓存设计里最容易漏的点。

---

## 四、面试问答

### 缓存相关

**Q1：`@Cacheable` 的原理？**

Spring 通过 `@EnableCaching` 引入缓存切面，对 Bean 生成代理。方法调用时先按 SpEL 计算 key，查缓存：命中直接返回，未命中执行方法并把返回值写缓存。注意同类内部 `this.method()` 调用不走代理，注解无效。

**Q2：缓存穿透、击穿、雪崩分别是什么？怎么防？**

- 穿透：查询不存在的数据，每次都打到数据库 → 缓存空值、布隆过滤器、参数校验；
- 击穿：热点 key 过期瞬间大量请求打到数据库 → 互斥锁、逻辑过期、热点永不过期；
- 雪崩：大量 key 同时过期或 Redis 宕机 → 随机 TTL、多级缓存、熔断降级。

**Q3：更新数据时如何保证缓存一致性？**

常用 Cache Aside：更新数据库后删除缓存（而不是更新缓存），并配合过期时间兜底。先删缓存再更库、或先更库再删缓存都可能短暂不一致；要求强一致时用分布式锁、延迟双删或 binlog 订阅。

**Q4：为什么本项目写操作使用 `allEntries = true`？**

列表缓存的 key 由"分页 + 筛选条件"组合而成，无法枚举删除；`allEntries` 清空整个 `songCache`，用一次 Redis 删除换取正确性。

**Q5：缓存和事务一起用时有什么坑？**

`@CacheEvict` 默认在方法正常返回后执行，但它可能发生在事务提交之前（同一方法上的 `@Transactional` 在代理中先于缓存切面还是之后取决于顺序），并发读可能把旧数据重新写入缓存。常见做法是事务提交后再删缓存（`TransactionSynchronization`）或延迟双删。

**Q6：为什么不缓存整个 `Page` 对象？**

`Page` 带有分页上下文，字段多且与 MyBatis-Plus 强绑定；缓存业务 VO 列表更稳定，也避免框架升级导致反序列化失败。

### 数据库 / ORM 相关

**Q7：MyBatis-Plus 分页的原理？**

`PaginationInnerInterceptor` 拦截 SQL：先执行 `COUNT` 得到总数，再对原 SQL 拼接 `LIMIT offset, size`。没有注册该插件时 `selectPage` 不会分页，会查出全表且 `total` 为 0。

**Q8：`#{}` 和 `${}` 的区别？**

`#{}` 是预编译占位符，参数走 JDBC `PreparedStatement`，防 SQL 注入；`${}` 是字符串直接拼接，只能用于表名、排序字段等无法参数化的场景，且必须白名单校验。

**Q9：为什么用 `LambdaQueryWrapper`？**

列名以方法引用表达（`Song::getSongName`），重构/改字段名时编译期报错，避免运行时 SQL 错误。

**Q10：N+1 问题是什么？本项目怎么解决？**

先查 N 条主记录，再对每条记录查一次关联表，产生 N+1 次查询。本项目用 `LEFT JOIN tb_artist` 一次查出 `artistName`，同时利用分页插件只查当前页。

**Q11：为什么批量删除用 `deleteByIds` 而不是循环删除？**

一条 `DELETE ... WHERE id IN (...)` 减少与数据库的往返次数，批量操作性能更好；注意 `IN` 列表过大时要分批。

**Q12：外键 `ON DELETE CASCADE` 有什么利弊？**

利：数据库层保证引用完整性，删除歌手自动清歌曲；弊：级联范围不透明，可能误删大量数据，且不会触发应用层的文件清理、缓存失效，需要业务代码额外处理。

### 文件存储相关

**Q13：文件上传需要注意什么？**

校验文件类型（扩展名 + Content-Type + 魔数）、大小限制、生成不可预测的文件名（UUID）、目录隔离、避免路径穿越；公开桶要注意敏感文件不能放进去。

**Q14：MinIO 删除对象不存在会报错吗？**

不会，S3 语义下 `RemoveObject` 是幂等的，删除不存在的对象同样返回成功。因此文件清理可以安全重试，适合做补偿任务。

**Q15：数据库删除成功但 MinIO 删除失败怎么办？**

当前实现记录 `warn` 日志并继续返回成功（用户视角删除已完成）。更进一步可以：

- 写"待删除文件"表，由定时任务重试；
- 对象命名带上歌曲 id，定期扫描孤儿文件；
- 使用消息队列异步清理。

### 其他

**Q16：`@Valid` 和 `@Validated` 的区别？**

`@Valid` 是 Jakarta Bean Validation 标准注解；`@Validated` 是 Spring 的扩展，支持分组校验、在类/方法级别使用等。

**Q17：Entity、DTO、VO 为什么要分开？**

职责不同：Entity 对齐数据库，DTO 约束入参，VO 约束出参。分开可以避免字段泄露（如密码）、方便接口演进（前端字段改名只改 VO）、也能避免把数据库结构直接暴露给外部。

**Q18：为什么用 `Collectors.toList()` 而不是 `Stream.toList()`？**

`toList()` 返回不可变集合（`ImmutableCollections$ListN`），在开启 Jackson 默认类型信息时反序列化会失败；`Collectors.toList()` 返回 `ArrayList`，与缓存序列化更兼容。

**Q19：接口返回 0/1 而不使用 HTTP 状态码，有什么问题？**

项目约定 `Result.code` 表示业务结果，HTTP 始终 200，前端统一处理。优点是简单；缺点是与 REST 语义不符、网关/监控难以按状态码统计错误，大型项目更推荐配合正确的 4xx/5xx 使用。

**Q20：如何设计一个删除接口保证幂等？**

删除不存在的记录返回成功（或"已删除"），不要返回 500；文件删除同样幂等；前端重复点击或网络重试不会导致错误提示。

---

## 五、可扩展主题

- [ ] 把歌曲/歌手的"文件 + 数据库"操作包进事务或补偿任务
- [ ] 缓存击穿：热点歌曲列表加互斥锁 / 逻辑过期
- [ ] 缓存一致性：`TransactionSynchronization` 提交后失效
- [ ] 上传文件校验（类型、大小、魔数）
- [ ] 运营后台鉴权（JWT 拦截器 + 角色校验）
- [ ] 歌手删除/歌曲删除改成软删除与回收站
- [ ] 批量导入歌曲（Excel / CSV）
- [ ] MinIO 孤儿文件对账任务
- [ ] 接口限流与防重复提交
- [ ] 分页深度过大时的优化（游标分页）

---

> 后续新增内容建议按「亮点 / 难点 / 面试问答」归类追加，并同步更新目录。

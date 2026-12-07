# duan_vibe_music

基于 Spring Boot 3.3.7 + Java 17 的后端工程骨架。

## 环境要求

- JDK 17+
- Maven 3.6+（或直接使用 `mvnw`）

## 启动

```bash
# Windows
mvnw.cmd spring-boot:run

# macOS / Linux
./mvnw spring-boot:run
```

启动后访问 <http://localhost:8080>。

## 目录结构

```
src/main/java/cn/edu/ncwu/duanvibemusic
├── DuanVibeMusicApplication.java   # 启动类
src/main/resources
├── application.example.yml         # 配置模板（复制为 application.yml 后填写）
└── mapper/                         # MyBatis XML
```

## 当前进度

- [x] 管理端
  - [x] 管理员注册 / 登录 / 登出（JWT 鉴权）
  - [x] 用户管理：分页查询、条件搜索、新增、编辑、启用/禁用、删除、批量删除

## 后续规划

- 管理端：歌曲、歌手、歌单等模块
- 用户端功能开发

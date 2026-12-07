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
└── application.yml                 # 配置文件
```

## 后续规划

数据层与中间件依赖（MyBatis-Plus、MySQL、Redis、MinIO 等）暂未引入，待业务开发时按需添加。

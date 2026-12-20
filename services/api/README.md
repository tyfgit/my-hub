# services/api

my-hub 后端 API。

- **技术栈**：Java 21 · Spring Boot 4.2.1（Maven Wrapper）· Spring WebMVC · Spring Security · Spring Data JPA · Flyway · H2（本地开发）/ PostgreSQL（生产）· springdoc-openapi 3.3.0 · Lombok · Actuator。
- **工程结构**：`com.myhub.api` 下按 `config` / `web` 分层，后续按业务模块（如 `user`、`content`）扩展，优先模块化单体。
- **接口文档**：启动后访问 `/swagger-ui.html`（OpenAPI JSON：`/v3/api-docs`），供 `packages/api-client` 生成 SDK。

## 开发

```bash
cd services/api
.\mvnw.cmd spring-boot:run          # http://localhost:8080
.\mvnw.cmd test
.\mvnw.cmd -DskipTests package      # 打包 target/api-0.0.1-SNAPSHOT.jar
```

- 默认本地数据源为 H2 文件库 `jdbc:h2:file:./data/myhub`（PostgreSQL 兼容模式），控制台 `/h2-console`。
- 已提供 `PingController`（`GET /api/ping`）用于前后端联调验证。
- `SecurityConfig` 当前放行全部请求（仅用于初始化联调），TODO：接入 JWT / OAuth2 并收紧策略。

## 生产（PostgreSQL）

使用 `--spring.profiles.active=prod` 并设置环境变量：`DB_URL`、`DB_USERNAME`、`DB_PASSWORD`（未设置会直接启动失败，无默认凭证）。

```bash
SPRING_PROFILES_ACTIVE=prod DB_URL=jdbc:postgresql://<host>:5432/myhub DB_USERNAME=<user> DB_PASSWORD=<pwd> java -jar target/api-0.0.1-SNAPSHOT.jar
```
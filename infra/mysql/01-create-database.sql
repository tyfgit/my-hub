-- my-hub 实例级 provisioning：只建库，不建业务表。
-- 业务表 DDL 的唯一来源是 services/api/src/main/resources/db/migration（Flyway）。
CREATE DATABASE IF NOT EXISTS `my_hub`
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
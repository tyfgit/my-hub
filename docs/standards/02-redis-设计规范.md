# 02 · Redis 设计规范与原则

适用：my-hub 专属实例 `127.0.0.1:6380`（db0）。定位：**会话 + 必要缓存 + 计数器**，MySQL 是唯一业务事实源。

## 1. 定位与底线

- RD-1【必须】Redis 只存三类数据：登录会话、可回源缓存、短周期计数/限频。**禁止存任何不可丢失的业务事实**。
- RD-2【必须】系统必须容忍 Redis 全量丢失：会话失效→重新登录；缓存→回源 MySQL；不得出现"Redis 清了业务就错"的逻辑。
- RD-3【必须】只连本应用专属实例与 db0；禁止 `SELECT` 切库、禁止连接其他项目实例；密码走 `MY_HUB_REDIS_PASSWORD`。
- RD-4【禁止】把 Redis 当消息队列/事件总线做业务解耦（本项目用 Spring 应用内事件）；禁止业务代码执行 `FLUSHDB`/`FLUSHALL`/`CONFIG`。

## 2. Key 设计

- RD-5【必须】命名 `hub:<模块>:<业务>:<标识>`，全小写、冒号分层、总长 ≤ 128 字节；标识含用户输入时必须归一化（邮箱小写等）。
- RD-6【必须】**每个 key 必须设置 TTL**，无例外；续期类 key（会话滑动）在代码中显式续期。
- RD-7【必须】禁止 `KEYS`，遍历用 `SCAN`；按用户清理用显式索引集合（如 `hub:auth:user-sessions:{userId}`），不靠模式匹配扫库。
- RD-8【必须】TTL 加随机抖动（基准 ±10%）防雪崩；同类 key 的 TTL 策略写进代码常量，禁止散落魔法数字。

## 3. Value 设计

- RD-9【必须】结构化值用 JSON（Jackson，与 API 同一 ObjectMapper 配置）；验证码等短值直接字符串。
- RD-10【必须】单 value ≤ 10KB（硬上限 100KB）；集合元素 ≤ 5000；禁止 bigkey；大对象回源 MySQL 分页取。
- RD-11【必须】热路径禁止 O(N) 命令（`HGETALL` 大 hash、`SMEMBERS` 大 set、`LRANGE 0 -1`）。

## 4. 缓存模式

- RD-12【必须】Cache-Aside：读→miss 回源→回填；写→**先更 MySQL 再删缓存**（删而非改，避免并发脏写）。
- RD-13【必须】权限类缓存用**版本号失效**（会话带 `perm_version`，不符即回源），不做广播删除。
- RD-14【必须】穿透防护：不存在的 key 回源后空值短缓存（TTL ≤ 60s）或前置参数校验；击穿防护：热点回源加互斥（见 RD-16）。
- RD-15【建议】缓存命中率与回源耗时打点（Actuator/Micrometer），上线后据此调 TTL。

## 5. 原子性与锁

- RD-16【必须】"校验+消费"必须原子：验证码用 `GETDEL`/Lua；限频用 `INCR`+`EXPIRE`（Lua 保证首次设 TTL）；禁止 get→判断→set 的竞态写法。
- RD-17【必须】分布式锁仅用 `SET key token NX PX ttl` + Lua 校验 token 释放；能用 MySQL 唯一约束/乐观锁解决的不用分布式锁。
- RD-18【必须】锁与限频 key 也要有 TTL；锁 TTL 覆盖业务最长耗时并留余量。

## 6. 运维约定

- RD-19【必须】实例 `maxmemory` + `volatile-lru`（所有 key 均有 TTL）；绑定 127.0.0.1、protected-mode yes、requirepass。
- RD-20【建议】RDB 持久化即可（会话可丢）；不开 AOF always；实例目录/启停脚本遵循《存储隔离方案》。
- RD-21【必须】脚本统一维护：实例配置模板（requirepass 占位）、provision/启停/验收脚本集中在 `infra/redis/` 版本化管理；本机实例目录（`D:\dev\redis\instances\my-hub`）是生成产物，禁止只在本地手改配置而不回写仓库模板；脚本禁止含真实密码、执行输出不回显密码、幂等可重跑。

## 评审 Checklist

- [ ] key 命名合规、全部带 TTL（含抖动）；无 KEYS/SELECT/FLUSH
- [ ] 值 ≤10KB、无 bigkey、热路径无 O(N)
- [ ] 写路径先 DB 后删缓存；校验消费原子；Redis 清空后系统行为正确
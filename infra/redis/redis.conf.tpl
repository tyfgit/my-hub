# ================= my-hub 实例覆盖配置（由 infra/redis/provision.ps1 渲染，禁止手工修改实例文件） =================
bind 127.0.0.1
protected-mode yes
port 6380
requirepass {{REDIS_PASSWORD}}
daemonize no
dir {{INSTANCE_DIR_SLASH}}/data
logfile {{INSTANCE_DIR_SLASH}}/logs/redis.log
dbfilename dump.rdb
save 900 1
appendonly no
maxmemory 256mb
maxmemory-policy volatile-lru
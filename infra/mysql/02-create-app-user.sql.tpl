-- 应用账号模板：{{DB_USER}} / {{DB_PASSWORD}} 由 provision.ps1 在运行时从环境变量注入。
-- 禁止在本文件写入真实密码；只授予 my_hub 库权限，不授予全局权限与 GRANT OPTION。
CREATE USER IF NOT EXISTS '{{DB_USER}}'@'localhost' IDENTIFIED BY '{{DB_PASSWORD}}';
ALTER USER '{{DB_USER}}'@'localhost' IDENTIFIED BY '{{DB_PASSWORD}}';
REVOKE ALL PRIVILEGES, GRANT OPTION FROM '{{DB_USER}}'@'localhost';
GRANT ALL PRIVILEGES ON `my_hub`.* TO '{{DB_USER}}'@'localhost';
FLUSH PRIVILEGES;
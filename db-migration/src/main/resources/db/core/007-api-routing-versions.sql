-- 保留接口 ID 和菜单关联，将既有未声明接口归入稳定的兼容版本。
UPDATE sys_api SET api_version = '1.0.0'
WHERE api_version IS NULL OR LOWER(TRIM(api_version)) IN ('', 'default', '[]', '{}', 'null');
UPDATE sys_api SET api_version = TRIM(TRAILING '+' FROM TRIM(LEADING 'v' FROM LOWER(TRIM(api_version))));
UPDATE sys_api SET api_version = CONCAT(api_version, '.0.0')
WHERE api_version REGEXP '^[0-9]+$';
UPDATE sys_api SET api_version = CONCAT(api_version, '.0')
WHERE api_version REGEXP '^[0-9]+[.][0-9]+$';
UPDATE sys_api SET api_version = CONCAT(
    CAST(SUBSTRING_INDEX(api_version, '.', 1) AS UNSIGNED), '.',
    CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(api_version, '.', 2), '.', -1) AS UNSIGNED), '.',
    CAST(SUBSTRING_INDEX(api_version, '.', -1) AS UNSIGNED));

ALTER TABLE sys_api
    MODIFY COLUMN api_version varchar(50) NOT NULL DEFAULT '1.0.0' COMMENT '最近汇总的业务版本';

-- sys_api 继续保持服务、方法、路径唯一，菜单不按版本重复维护。
CREATE TABLE sys_api_version LIKE sys_api;
ALTER TABLE sys_api_version
    ADD COLUMN api_id bigint NOT NULL COMMENT '逻辑接口ID，权限和菜单沿用此ID',
    DROP INDEX uk_service_method_path,
    ADD UNIQUE KEY uk_api_runtime_version (api_id, api_version),
    ADD KEY idx_api_runtime_scope (service_name, api_version),
    COMMENT = '接口运行版本定义';
INSERT INTO sys_api_version SELECT api.*, api.id FROM sys_api api;

ALTER TABLE sys_api_revision
    ADD COLUMN api_version varchar(50) NOT NULL DEFAULT '1.0.0' COMMENT '本次修订所属业务版本';
UPDATE sys_api_revision revision JOIN sys_api api ON api.id=revision.api_id
SET revision.api_version=api.api_version;

ALTER TABLE sys_api_sync_state
    ADD COLUMN api_version varchar(50) NOT NULL DEFAULT '1.0.0' COMMENT '同步所属路由业务版本',
    DROP INDEX uk_sys_api_sync_state_service,
    ADD UNIQUE KEY uk_sys_api_sync_state_version (service_name, api_version);

ALTER TABLE sys_api
    ADD COLUMN revision bigint NOT NULL DEFAULT 0 COMMENT '接口定义修订号',
    ADD COLUMN change_type varchar(30) DEFAULT NULL COMMENT '最近定义变更类型',
    ADD COLUMN changed_at datetime DEFAULT NULL COMMENT '最近定义变更时间',
    ADD COLUMN contract_hash varchar(64) DEFAULT NULL COMMENT 'OpenAPI结构指纹',
    ADD COLUMN contract_json mediumtext COMMENT '当前OpenAPI定义';

ALTER TABLE sys_api_sync_state
    MODIFY COLUMN sync_time datetime DEFAULT NULL,
    ADD COLUMN generation bigint NOT NULL DEFAULT 0 COMMENT '已接受的部署批次',
    ADD COLUMN last_attempt_release_id varchar(100) DEFAULT NULL,
    ADD COLUMN last_attempt_time datetime DEFAULT NULL,
    ADD COLUMN last_error varchar(500) DEFAULT NULL,
    ADD COLUMN api_count int NOT NULL DEFAULT 0;

CREATE TABLE sys_api_revision (
    id bigint NOT NULL AUTO_INCREMENT,
    api_id bigint NOT NULL,
    revision bigint NOT NULL,
    change_type varchar(30) NOT NULL,
    release_id varchar(100) DEFAULT NULL,
    app_version varchar(100) DEFAULT NULL,
    generation bigint NOT NULL DEFAULT 0,
    summary varchar(500) NOT NULL,
    diff_json mediumtext NOT NULL,
    snapshot_json mediumtext NOT NULL,
    tenant_id bigint DEFAULT 0,
    version bigint DEFAULT 0,
    create_by bigint DEFAULT NULL,
    create_time datetime DEFAULT CURRENT_TIMESTAMP,
    update_by bigint DEFAULT NULL,
    update_time datetime DEFAULT CURRENT_TIMESTAMP,
    is_deleted tinyint NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_api_revision (api_id, revision)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='接口定义修订历史';

-- 仅绑定本次新增的只读入口，不修改任何已有接口策略或菜单关系。
INSERT INTO sys_api (service_name,http_method,path,description,module,perm_type,status,tenant_id)
VALUES
 ('system','GET','/management/api/sync-states','查询接口同步状态','接口管理',0,0,0),
 ('system','GET','/management/api/{id}/revisions','查询接口修订历史','接口管理',0,0,0),
 ('system','GET','/management/api/{id}/definition','查询接口当前定义','接口管理',0,0,0);
INSERT INTO sys_menu_api (menu_id,api_id,tenant_id)
SELECT menu_id,api.id,0 FROM
 (SELECT DISTINCT link.menu_id FROM sys_menu_api link JOIN sys_api old_api ON old_api.id=link.api_id
  WHERE old_api.service_name='system' AND old_api.path='/management/api/page' AND link.is_deleted=0) menus
CROSS JOIN sys_api api WHERE api.service_name='system' AND api.http_method='GET'
 AND api.path IN ('/management/api/sync-states','/management/api/{id}/revisions','/management/api/{id}/definition');

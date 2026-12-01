-- 仅写入框架目录，不初始化账号、用户资料或凭据。
INSERT INTO sys_tenant (id, tenant_code, name, status, tenant_id)
VALUES (1, 'PLATFORM', '默认组织', 0, 1);

INSERT INTO sys_dept (id, parent_id, ancestors, name, dept_code, dept_type, tenant_id)
VALUES (1, 0, '0', '默认组织', 'PLATFORM', 'company', 1);

INSERT INTO sys_role (id, name, flag, parent_id, ancestors, dept_id, data_scope, status, tenant_id)
VALUES (1, '平台管理员', 'ROLE_ADMIN', 0, '0', 1, 1, 0, 1),
       (2, '普通成员', 'ROLE_USER', 0, '0', 1, 5, 0, 1);

INSERT INTO sys_menu (id, pid, name, path, page_path, icon, sort_num, menu_type, tenant_id) VALUES
 (4,   0, '系统管理', NULL, NULL, 'Setting', 10, 'M', 0),
 (54,  4, '组织与权限', NULL, NULL, 'OfficeBuilding', 10, 'M', 0),
 (5,  54, '用户管理', '/user', 'user/index', 'User', 10, 'C', 0),
 (6,  54, '角色管理', '/role', 'user/role', 'UserFilled', 20, 'C', 0),
 (101,54, '部门管理', '/dept', 'user/dept', 'OfficeBuilding', 30, 'C', 0),
 (109,54, '菜单授权', '/user-menu', 'user/UserMenu', 'Key', 40, 'C', 0),
 (110,54, '菜单管理', '/menu', 'user/menu', 'Menu', 50, 'C', 0),
 (111,54, '接口管理', '/api-config', 'system/api', 'Connection', 60, 'C', 0),
 (116,54, '租户管理', '/tenant-management', 'system/tenant/index', 'OfficeBuilding', 70, 'C', 0),
 (117,54, 'API 密钥', '/api-key', 'system/apiKey/index', 'Key', 80, 'C', 0),
 (112, 4, '字典管理', '/dict', 'system/dict/index', 'Collection', 20, 'C', 0),
 (113, 4, '参数配置', '/config', 'system/config', 'Setting', 30, 'C', 0),
 (114, 4, '存储配置', '/upload-config', 'system/upload', 'Upload', 40, 'C', 0),
 (115, 4, '第三方登录', '/social-provider', 'system/social-provider', 'Link', 50, 'C', 0),
 (118, 4, '文件管理', '/files', 'file/index', 'Folder', 60, 'C', 0),
 (119, 0, '系统监控', NULL, NULL, 'Monitor', 20, 'M', 0),
 (120,119, '登录日志', '/login-log', 'log/login', 'Document', 10, 'C', 0),
 (121,119, '操作日志', '/operation-log', 'log/operation', 'Document', 20, 'C', 0),
 (122,119, '服务监控', '/server-monitor', 'monitor/server', 'Monitor', 30, 'C', 0),
 (123,119, '缓存监控', '/redis-monitor', 'monitor/redis', 'Coin', 40, 'C', 0),
 (124,119, '连接池监控', '/druid-monitor', 'monitor/druid', 'DataLine', 50, 'C', 0),
 (125,119, 'Nacos 监控', '/nacos-monitor', 'monitor/nacos', 'Connection', 60, 'C', 0),
 (127, 0, '通知维护', '/notify-maintenance', 'messaging/NotifyMaintenance', 'MessageBox', 30, 'C', 0),
 (128, 0, '我的通知', '/notification', 'notification/index', 'Bell', 40, 'C', 0);

INSERT INTO sys_menu (id, pid, name, sort_num, menu_type, button_type, perms, tenant_id) VALUES
 (201,5,'新增用户',10,'F','add','system:user:add',0),
 (202,5,'编辑用户',20,'F','edit','system:user:edit',0),
 (203,5,'删除用户',30,'F','delete','system:user:delete',0),
 (204,5,'查询用户',40,'F','view','system:user:view',0),
 (205,5,'导出用户',50,'F','export','system:user:export',0),
 (206,5,'导入用户',60,'F','import','system:user:import',0),
 (207,5,'重置密码',70,'F','resetPwd','system:user:reset-password',0),
 (211,6,'新增角色',10,'F','add','system:role:add',0),
 (212,6,'编辑角色',20,'F','edit','system:role:edit',0),
 (213,6,'删除角色',30,'F','delete','system:role:delete',0),
 (214,6,'查询角色',40,'F','view','system:role:view',0),
 (406,6,'分配角色菜单',50,'F','assign','system:role:assign',0),
 (241,101,'新增部门',10,'F','add','system:dept:add',0),
 (242,101,'编辑部门',20,'F','edit','system:dept:edit',0),
 (243,101,'删除部门',30,'F','delete','system:dept:delete',0),
 (244,101,'查询部门',40,'F','view','system:dept:view',0),
 (321,109,'查询用户授权',10,'F','view','system:user-menu:view',0),
 (322,109,'调整用户授权',20,'F','assign','system:user-menu:assign',0),
 (323,109,'删除用户授权',30,'F','delete','system:user-menu:delete',0),
 (251,110,'新增菜单',10,'F','add','system:menu:add',0),
 (252,110,'编辑菜单',20,'F','edit','system:menu:edit',0),
 (253,110,'删除菜单',30,'F','delete','system:menu:delete',0),
 (254,111,'编辑权限',10,'F','edit','system:api:edit',0),
 (255,111,'同步接口',20,'F','refresh','system:api:sync',0),
 (256,111,'绑定菜单',30,'F','bind','system:api:bind',0),
 (261,112,'新增字典',10,'F','add','system:dict:add',0),
 (262,112,'编辑字典',20,'F','edit','system:dict:edit',0),
 (263,112,'删除字典',30,'F','delete','system:dict:delete',0),
 (271,128,'标为已读',10,'F','markRead','system:notification:read',0),
 (272,128,'删除通知',20,'F','delete','system:notification:delete',0),
 (281,113,'新增参数',10,'F','add','system:config:add',0),
 (282,113,'编辑参数',20,'F','edit','system:config:edit',0),
 (283,113,'删除参数',30,'F','delete','system:config:delete',0),
 (284,113,'刷新参数',40,'F','refresh','system:config:refresh',0),
 (291,114,'新增存储',10,'F','add','system:storage:add',0),
 (292,114,'编辑存储',20,'F','edit','system:storage:edit',0),
 (293,114,'删除存储',30,'F','delete','system:storage:delete',0),
 (301,116,'查询租户',10,'F','view','system:tenant:list',0),
 (302,116,'新增租户',20,'F','add','system:tenant:add',0),
 (303,116,'编辑租户',30,'F','edit','system:tenant:edit',0),
 (304,116,'启停租户',40,'F','status','system:tenant:status',0),
 (311,118,'上传文件',10,'F','add','system:file:add',0),
 (312,118,'删除文件',20,'F','delete','system:file:delete',0),
 (331,120,'删除登录日志',10,'F','delete','system:login-log:delete',0),
 (332,121,'删除操作日志',10,'F','delete','system:oper-log:delete',0);

INSERT INTO sys_role_menu (role_id, menu_id, tenant_id)
SELECT 1, id, 1 FROM sys_menu;
INSERT INTO sys_role_menu (role_id, menu_id, tenant_id) VALUES (2,128,1), (2,271,1), (2,272,1);

INSERT INTO sys_upload_config (name, storage_type, is_default, status, max_size, tenant_id)
VALUES ('本地文件存储', 'local', 1, 0, 10485760, 0);

INSERT INTO sys_dict (name, value, type, tenant_id) VALUES
 ('设置','Setting','icon',0), ('菜单','Menu','icon',0), ('用户','User','icon',0),
 ('组织','OfficeBuilding','icon',0), ('通知','Bell','icon',0), ('文件','Folder','icon',0);

INSERT INTO sys_dict_type (name, type, tenant_id) VALUES
 ('通用状态','sys_common_status',0), ('启用状态','sys_yes_no',0),
 ('权限范围','sys_data_scope',0), ('菜单类型','sys_menu_type',0), ('按钮类型','sys_button_type',0),
 ('接口方法','sys_http_method',0), ('接口策略','sys_perm_type',0),
 ('参数类型','sys_config_type',0), ('存储方式','sys_storage_type',0),
 ('通知类型','sys_notice_type',0), ('阅读状态','sys_read_status',0),
 ('操作状态','sys_oper_status',0), ('操作类型','sys_oper_type',0), ('验证状态','sys_verify_status',0),
 ('部门类型','sys_dept_type',0), ('租户状态','sys_tenant_status',0),
 ('第三方平台','sys_social_provider_type',0), ('身份协议','sys_social_protocol_type',0),
 ('通知业务类型','notify_business_type',0), ('通知渠道','notify_channel',0), ('投递状态','notify_delivery_status',0);

INSERT INTO sys_dict_data (type, label, value, order_num, list_class, tenant_id) VALUES
 ('sys_common_status','正常','0',1,'success',0), ('sys_common_status','停用','1',2,'info',0),
 ('sys_yes_no','是','1',1,'success',0), ('sys_yes_no','否','0',2,'info',0),
 ('sys_data_scope','全部数据','1',1,'primary',0), ('sys_data_scope','指定部门','2',2,'info',0),
 ('sys_data_scope','本部门','3',3,'info',0), ('sys_data_scope','本部门及下级','4',4,'info',0), ('sys_data_scope','仅本人','5',5,'info',0),
 ('sys_menu_type','目录','M',1,'info',0), ('sys_menu_type','页面','C',2,'primary',0), ('sys_menu_type','按钮','F',3,'warning',0),
 ('sys_button_type','新增','add',1,'',0), ('sys_button_type','编辑','edit',2,'',0), ('sys_button_type','删除','delete',3,'',0),
 ('sys_button_type','查询','view',4,'',0), ('sys_button_type','导出','export',5,'',0), ('sys_button_type','导入','import',6,'',0),
 ('sys_button_type','分配','assign',7,'',0), ('sys_button_type','绑定','bind',8,'',0), ('sys_button_type','重置密码','resetPwd',9,'',0),
 ('sys_button_type','刷新','refresh',10,'',0), ('sys_button_type','启停','status',11,'',0), ('sys_button_type','标为已读','markRead',12,'',0),
 ('sys_http_method','GET','GET',1,'success',0), ('sys_http_method','POST','POST',2,'primary',0),
 ('sys_http_method','PUT','PUT',3,'warning',0), ('sys_http_method','DELETE','DELETE',4,'danger',0),
 ('sys_perm_type','菜单授权','0',1,'primary',0), ('sys_perm_type','登录可用','1',2,'warning',0), ('sys_perm_type','公开','2',3,'info',0),
 ('sys_config_type','系统','S',1,'primary',0), ('sys_config_type','业务','B',2,'info',0),
 ('sys_storage_type','本地存储','local',1,'info',0), ('sys_storage_type','阿里云 OSS','oss',2,'primary',0),
 ('sys_notice_type','系统','1',1,'primary',0), ('sys_notice_type','业务','2',2,'warning',0), ('sys_notice_type','个人','3',3,'info',0),
 ('sys_read_status','未读','0',1,'warning',0), ('sys_read_status','已读','1',2,'info',0),
 ('sys_oper_status','成功','0',1,'success',0), ('sys_oper_status','失败','1',2,'danger',0),
 ('sys_oper_type','新增','INSERT',1,'success',0), ('sys_oper_type','修改','UPDATE',2,'primary',0), ('sys_oper_type','删除','DELETE',3,'danger',0),
 ('sys_verify_status','未验证','0',1,'warning',0), ('sys_verify_status','已验证','1',2,'success',0),
 ('sys_dept_type','公司','company',1,'primary',0), ('sys_dept_type','部门','dept',2,'info',0), ('sys_dept_type','团队','team',3,'info',0),
 ('sys_tenant_status','正常','0',1,'success',0), ('sys_tenant_status','停用','1',2,'info',0), ('sys_tenant_status','待审批','2',3,'warning',0),
 ('sys_social_provider_type','GitHub','github',1,'info',0), ('sys_social_provider_type','Gitee','gitee',2,'info',0),
 ('sys_social_provider_type','GitLab','gitlab',3,'info',0), ('sys_social_provider_type','微信','wechat',4,'info',0),
 ('sys_social_protocol_type','OAuth 2.0','OAUTH2',1,'primary',0), ('sys_social_protocol_type','LDAP','LDAP',2,'info',0), ('sys_social_protocol_type','SAML','SAML',3,'info',0),
 ('notify_business_type','系统通知','NOTIFICATION',1,'primary',0),
 ('notify_channel','站内信','site',1,'primary',0), ('notify_channel','邮件','email',2,'info',0), ('notify_channel','短信','sms',3,'info',0),
 ('notify_delivery_status','待投递','PENDING',1,'warning',0), ('notify_delivery_status','已投递','SUCCESS',2,'success',0), ('notify_delivery_status','失败','FAILED',3,'danger',0);

-- 补齐基座表单使用的词典，不覆盖已有类型、标签或停用状态。
INSERT INTO sys_dict_type (name, type, tenant_id)
SELECT seed.name, seed.type, 0
FROM (
    SELECT '用户性别' AS name, 'sys_user_sex' AS type
    UNION ALL SELECT '菜单可见性', 'sys_visible'
    UNION ALL SELECT '目录显示方式', 'sys_always_show'
    UNION ALL SELECT '菜单缓存', 'sys_cache'
    UNION ALL SELECT '字典数据结构', 'sys_data_type'
    UNION ALL SELECT '通知变量类型', 'notify_variable_data_type'
) seed
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type existing WHERE existing.type = seed.type);

INSERT INTO sys_dict_data (type, label, value, order_num, list_class, tenant_id)
SELECT seed.type, seed.label, seed.value, seed.order_num, seed.list_class, 0
FROM (
    SELECT 'sys_user_sex' AS type, '男' AS label, '0' AS value, 1 AS order_num, 'info' AS list_class
    UNION ALL SELECT 'sys_user_sex', '女', '1', 2, 'info'
    UNION ALL SELECT 'sys_user_sex', '未知', '2', 3, 'info'
    UNION ALL SELECT 'sys_visible', '显示', '0', 1, 'success'
    UNION ALL SELECT 'sys_visible', '隐藏', '1', 2, 'info'
    UNION ALL SELECT 'sys_always_show', '按子菜单数量显示', '0', 1, 'info'
    UNION ALL SELECT 'sys_always_show', '总是显示', '1', 2, 'success'
    UNION ALL SELECT 'sys_cache', '缓存', '0', 1, 'success'
    UNION ALL SELECT 'sys_cache', '不缓存', '1', 2, 'info'
    UNION ALL SELECT 'sys_data_type', '平级列表', 'L', 1, 'primary'
    UNION ALL SELECT 'sys_data_type', '树形结构', 'T', 2, 'success'
    UNION ALL SELECT 'notify_variable_data_type', '文本', 'STRING', 1, 'primary'
    UNION ALL SELECT 'notify_variable_data_type', '数字', 'NUMBER', 2, 'success'
    UNION ALL SELECT 'notify_variable_data_type', '日期时间', 'DATE', 3, 'warning'
    UNION ALL SELECT 'notify_variable_data_type', '布尔值', 'BOOLEAN', 4, 'info'
) seed
JOIN sys_dict_type dict ON dict.type = seed.type AND dict.tenant_id = 0 AND dict.is_deleted = 0
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data existing
    WHERE existing.type = seed.type AND existing.value = seed.value AND existing.tenant_id = 0
);

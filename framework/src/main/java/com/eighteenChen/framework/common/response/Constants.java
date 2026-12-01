package com.eighteenChen.framework.common.response;

public interface Constants {

    // ==================== HTTP 标准状态码 ====================
    Integer CODE_200 = 200;   // 成功
    Integer CODE_400 = 400;   // 参数错误（通用）
    Integer CODE_401 = 401;   // 未认证
    Integer CODE_403 = 403;   // 权限不足
    Integer CODE_404 = 404;   // 资源不存在
    Integer CODE_409 = 409;   // 数据冲突（重复/版本不一致）
    Integer CODE_422 = 422;   // 请求格式正确但语义错误
    Integer CODE_429 = 429;   // 请求过于频繁
    Integer CODE_500 = 500;   // 系统错误
    Integer CODE_502 = 502;   // 外部服务调用失败
    Integer CODE_503 = 503;   // 服务不可用

    // ==================== 业务异常 600~699 ====================
    Integer CODE_600 = 600;   // 通用业务异常
    Integer CODE_601 = 601;   // 数据已存在（重复提交/唯一键冲突）
    Integer CODE_602 = 602;   // 数据不存在（查询/操作目标为空）
    Integer CODE_603 = 603;   // 数据状态不允许当前操作
    Integer CODE_604 = 604;   // 操作次数/数量超限
    Integer CODE_605 = 605;   // 余额/配额不足

    // ==================== 参数校验 700~799 ====================
    Integer CODE_700 = 700;   // 通用参数校验失败
    Integer CODE_701 = 701;   // 参数格式错误（手机号/邮箱/身份证等）
    Integer CODE_702 = 702;   // 参数长度不合法
    Integer CODE_703 = 703;   // 参数值不在允许范围
    Integer CODE_704 = 704;   // 密码强度不足
    Integer CODE_705 = 705;   // 两次输入不一致（密码/确认密码）

    // ==================== 通用业务 800~899 ====================
    Integer CODE_800 = 800;   // 通用业务异常（保留）

    // ==================== 认证/客户端 1000~1099 ====================
    Integer CODE_1000 = 1000; // 验证码错误/发送过于频繁
    Integer CODE_1001 = 1001; // 该账号未激活
    Integer CODE_1002 = 1002; // 新设备需要验证
    Integer CODE_1003 = 1003; // 账号已被禁用
    Integer CODE_1004 = 1004; // 密码错误次数过多，账号已锁定
    Integer CODE_1005 = 1005; // 登录已过期，请重新登录

    // ==================== 文件/上传 1100~1199 ====================
    Integer CODE_1100 = 1100; // 文件上传失败
    Integer CODE_1101 = 1101; // 文件类型不支持
    Integer CODE_1102 = 1102; // 文件大小超限
    Integer CODE_1103 = 1103; // 文件不存在或已过期

    // ==================== 第三方服务 1200~1299 ====================
    Integer CODE_1200 = 1200; // 短信发送失败
    Integer CODE_1201 = 1201; // 邮件发送失败
    Integer CODE_1202 = 1202; // OSS存储服务异常
    Integer CODE_1203 = 1203; // 支付服务异常
    Integer CODE_1204 = 1204; // LLM/AI服务调用失败

    // ==================== 常量 ====================
    String DICT_TYPE_ICON = "icon";
    String FILES_KEY = "FILES_FRONT_ALL";

}

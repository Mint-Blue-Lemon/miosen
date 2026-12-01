package com.eighteenChen.framework.common.util;

/**
 * 预留类。
 *
 * 当前 BeanConvert 已统一替代 BeanUtil.copyProperties，
 * 启动期全量校验将通过“编译期扫描 BeanConvert 使用点并生成元数据”的方式实现。
 *
 * 之所以保留该类，是为了后续接入生成文件读取逻辑时有明确落点。
 */
public final class BeanConvertRegistry {

    private BeanConvertRegistry() {
    }
}

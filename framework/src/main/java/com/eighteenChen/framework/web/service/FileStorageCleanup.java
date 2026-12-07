package com.eighteenChen.framework.web.service;

import java.util.List;

/** 由存储模块提供物理删除能力，框架无需反射或猜测文件目录。 */
public interface FileStorageCleanup {
    void deleteBatch(Long configId, List<String> urls);
}

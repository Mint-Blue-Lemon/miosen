package com.eighteenChen.controller;

import com.eighteenChen.framework.common.response.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.*;

@Tag(name = "Redis监控")
@RestController
@RequestMapping("/monitor/redis")
public class RedisController {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Operation(summary = "获取Redis监控信息")
    @GetMapping
    public Result getRedisInfo() {
        Map<String, Object> result = new LinkedHashMap<>();

        // 查询 Redis 信息
        Properties info = stringRedisTemplate.execute(
                (RedisConnection conn) -> conn.serverCommands().info());
        result.put("info", parseRedisInfo(info));

        // 查询当前数据库大小
        Long dbSize = stringRedisTemplate.execute(
                (RedisConnection conn) -> conn.serverCommands().dbSize());
        result.put("dbSize", dbSize != null ? dbSize : 0);

        // 命令统计
        Properties commandStats = stringRedisTemplate.execute(
                (RedisConnection conn) -> conn.serverCommands().info("commandstats"));
        result.put("commandStats", parseCommandStats(commandStats));

        return Result.success(result);
    }

    private Map<String, String> parseRedisInfo(Properties info) {
        Map<String, String> map = new LinkedHashMap<>();
        if (info == null || info.isEmpty()) return map;

        String[] keys = {
                "redis_version", "redis_mode", "tcp_port", "connected_clients",
                "uptime_in_seconds", "used_memory_human", "used_cpu_sys",
                "maxmemory_human", "aof_enabled", "rdb_last_bgsave_status",
                "keyspace_hits", "keyspace_misses", "instantaneous_input_kbps",
                "instantaneous_output_kbps"
        };
        for (String key : keys) {
            map.put(key, info.getProperty(key, "-"));
        }
        return map;
    }

    private List<Map<String, String>> parseCommandStats(Properties stats) {
        List<Map<String, String>> list = new ArrayList<>();
        if (stats == null || stats.isEmpty()) return list;

        for (String name : stats.stringPropertyNames()) {
            if (!name.startsWith("cmdstat_")) continue;
            String value = stats.getProperty(name, "");
            String cmd = name.replace("cmdstat_", "");

            String calls = "";
            String usec = "";
            for (String part : value.split(",")) {
                if (part.startsWith("calls=")) calls = part.substring(6);
                if (part.startsWith("usec=")) usec = part.substring(5);
            }

            Map<String, String> item = new LinkedHashMap<>();
            item.put("command", cmd);
            item.put("calls", calls);
            item.put("usec", usec);
            list.add(item);
        }
        return list;
    }
}

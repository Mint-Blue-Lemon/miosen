package com.eighteenChen.controller;

import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.ServerMonitorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "服务器监控")
@RestController
@RequestMapping("/monitor/server")
public class ServerController {

    private final ServerMonitorService serverMonitorService;

    public ServerController(ServerMonitorService serverMonitorService) {
        this.serverMonitorService = serverMonitorService;
    }

    @Operation(summary = "获取服务器信息")
    @GetMapping
    public Result getServerInfo() {
        Map<String, Object> result = new LinkedHashMap<>();

        // JVM 信息
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();
        Map<String, Object> jvm = new LinkedHashMap<>();
        jvm.put("name", runtime.getVmName());
        jvm.put("version", runtime.getVmVersion());
        jvm.put("startTime", runtime.getStartTime());
        jvm.put("uptime", runtime.getUptime());
        jvm.put("inputArguments", runtime.getInputArguments());
        result.put("jvm", jvm);

        // 内存信息
        MemoryMXBean memory = ManagementFactory.getMemoryMXBean();
        Map<String, Object> mem = new LinkedHashMap<>();
        long heapUsed = memory.getHeapMemoryUsage().getUsed();
        long heapMax = memory.getHeapMemoryUsage().getMax();
        long nonHeapUsed = memory.getNonHeapMemoryUsage().getUsed();
        mem.put("heapUsed", heapUsed);
        mem.put("heapMax", heapMax);
        mem.put("heapUsedPercent", heapMax > 0 ? Math.round(heapUsed * 100.0 / heapMax) : 0);
        mem.put("nonHeapUsed", nonHeapUsed);
        result.put("memory", mem);

        // 线程信息
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        Map<String, Object> thread = new LinkedHashMap<>();
        thread.put("count", threads.getThreadCount());
        thread.put("daemonCount", threads.getDaemonThreadCount());
        thread.put("peakCount", threads.getPeakThreadCount());
        thread.put("totalStarted", threads.getTotalStartedThreadCount());
        result.put("thread", thread);

        // 系统信息
        Runtime rt = Runtime.getRuntime();
        Map<String, Object> sys = new LinkedHashMap<>();
        sys.put("availableProcessors", rt.availableProcessors());
        sys.put("totalMemory", rt.totalMemory());
        sys.put("freeMemory", rt.freeMemory());
        sys.put("maxMemory", rt.maxMemory());
        result.put("system", sys);

        // 操作系统信息
        com.sun.management.OperatingSystemMXBean os = ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class);
        Map<String, Object> osInfo = new LinkedHashMap<>();
        osInfo.put("name", System.getProperty("os.name"));
        osInfo.put("arch", System.getProperty("os.arch"));
        osInfo.put("version", System.getProperty("os.version"));
        osInfo.put("systemCpuLoad", os.getSystemCpuLoad());
        osInfo.put("processCpuLoad", os.getProcessCpuLoad());
        osInfo.put("totalPhysicalMemory", os.getTotalPhysicalMemorySize());
        osInfo.put("freePhysicalMemory", os.getFreePhysicalMemorySize());
        osInfo.put("totalSwapSpace", os.getTotalSwapSpaceSize());
        osInfo.put("freeSwapSpace", os.getFreeSwapSpaceSize());
        result.put("os", osInfo);

        return Result.success(result);
    }

    @Operation(summary = "获取微服务运行汇总")
    @GetMapping("/services")
    public Result getServiceSummary(@RequestParam(defaultValue = "1") int pageNo,
                                    @RequestParam(defaultValue = "20") int pageSize) {
        return Result.success(serverMonitorService.services(pageNo, pageSize));
    }

    @Operation(summary = "获取微服务实例详情")
    @GetMapping("/services/{serviceName}/instances")
    public Result getServiceInstances(@PathVariable String serviceName,
                                      @RequestParam(required = false) String groupName,
                                      @RequestParam(defaultValue = "1") int pageNo,
                                      @RequestParam(defaultValue = "20") int pageSize) {
        return Result.success(serverMonitorService.instances(serviceName, groupName, pageNo, pageSize));
    }
}

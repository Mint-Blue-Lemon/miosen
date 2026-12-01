package com.eighteenChen.framework.common.util.thread;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 线程池工具类
 */
@Slf4j
public class ThreadPoolUtils {

    /** CPU 核心数 */
    private static final int CPU_COUNT = Runtime.getRuntime().availableProcessors();

    /** 通用线程池 */
    private static final ThreadPoolExecutor COMMON_POOL = new ThreadPoolExecutor(
            CPU_COUNT + 1,
            CPU_COUNT * 2,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(1000),
            new NamedThreadFactory("common-"),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    /** IO 密集型线程池 */
    private static final ThreadPoolExecutor IO_POOL = new ThreadPoolExecutor(
            CPU_COUNT * 2,
            CPU_COUNT * 4,
            60L, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(2000),
            new NamedThreadFactory("io-"),
            new ThreadPoolExecutor.CallerRunsPolicy()
    );

    /** 定时任务线程池 */
    private static final ScheduledExecutorService SCHEDULED_POOL = Executors.newScheduledThreadPool(
            CPU_COUNT + 1,
            new NamedThreadFactory("scheduled-")
    );

    /** 获取通用线程池 */
    public static ThreadPoolExecutor getCommonPool() {
        return COMMON_POOL;
    }

    /** 获取 IO 线程池 */
    public static ThreadPoolExecutor getIoPool() {
        return IO_POOL;
    }

    /** 获取定时任务线程池 */
    public static ScheduledExecutorService getScheduledPool() {
        return SCHEDULED_POOL;
    }

    /** 提交任务到通用线程池 */
    public static void execute(Runnable task) {
        COMMON_POOL.execute(task);
    }

    /** 提交任务到 IO 线程池 */
    public static void executeIo(Runnable task) {
        IO_POOL.execute(task);
    }

    /** 提交带返回值的任务 */
    public static <T> Future<T> submit(Callable<T> task) {
        return COMMON_POOL.submit(task);
    }

    /** 延迟执行 */
    public static ScheduledFuture<?> schedule(Runnable task, long delay, TimeUnit unit) {
        return SCHEDULED_POOL.schedule(task, delay, unit);
    }

    /** 定时执行（固定间隔） */
    public static ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long initialDelay, long period, TimeUnit unit) {
        return SCHEDULED_POOL.scheduleAtFixedRate(task, initialDelay, period, unit);
    }

    /** 定时执行（固定延迟） */
    public static ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, long initialDelay, long delay, TimeUnit unit) {
        return SCHEDULED_POOL.scheduleWithFixedDelay(task, initialDelay, delay, unit);
    }

    /** 获取线程池状态信息 */
    public static String getPoolStatus(ThreadPoolExecutor pool) {
        return String.format("active=%d, completed=%d, task=%d, queue=%d, poolSize=%d",
                pool.getActiveCount(),
                pool.getCompletedTaskCount(),
                pool.getTaskCount(),
                pool.getQueue().size(),
                pool.getPoolSize());
    }

    /**
     * 命名线程工厂
     */
    public static class NamedThreadFactory implements ThreadFactory {
        private final AtomicInteger counter = new AtomicInteger(0);
        private final String prefix;

        public NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable r) {
            Thread thread = new Thread(r, prefix + counter.incrementAndGet());
            thread.setDaemon(false);
            return thread;
        }
    }
}

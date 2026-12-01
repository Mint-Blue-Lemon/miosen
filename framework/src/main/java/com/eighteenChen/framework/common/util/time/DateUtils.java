package com.eighteenChen.framework.common.util.time;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Date;

/**
 * 日期时间工具类（基于 Java 8 Time API）
 */
public class DateUtils {

    public static final String YYYY = "yyyy";
    public static final String YYYY_MM = "yyyy-MM";
    public static final String YYYY_MM_DD = "yyyy-MM-dd";
    public static final String YYYYMMDDHHMMSS = "yyyyMMddHHmmss";
    public static final String YYYY_MM_DD_HH_MM_SS = "yyyy-MM-dd HH:mm:ss";

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern(YYYY_MM_DD);
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern(YYYY_MM_DD_HH_MM_SS);

    /** 当前日期字符串 yyyy-MM-dd */
    public static String today() {
        return LocalDate.now().format(DATE_FMT);
    }

    /** 当前日期时间字符串 yyyy-MM-dd HH:mm:ss */
    public static String now() {
        return LocalDateTime.now().format(DATETIME_FMT);
    }

    /** 格式化日期 */
    public static String format(LocalDate date, String pattern) {
        return date.format(DateTimeFormatter.ofPattern(pattern));
    }

    /** 格式化日期时间 */
    public static String format(LocalDateTime dateTime, String pattern) {
        return dateTime.format(DateTimeFormatter.ofPattern(pattern));
    }

    /** 解析日期字符串 */
    public static LocalDate parseDate(String text) {
        return LocalDate.parse(text, DATE_FMT);
    }

    /** 解析日期时间字符串 */
    public static LocalDateTime parseDateTime(String text) {
        return LocalDateTime.parse(text, DATETIME_FMT);
    }

    /** 字符串转 Date */
    public static Date toDate(String text) {
        return Date.from(parseDateTime(text).atZone(ZoneId.systemDefault()).toInstant());
    }

    /** Date 转 LocalDateTime */
    public static LocalDateTime toLocalDateTime(Date date) {
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    /** LocalDateTime 转 Date */
    public static Date toDate(LocalDateTime dateTime) {
        return Date.from(dateTime.atZone(ZoneId.systemDefault()).toInstant());
    }

    /** 两个时间之间的差（单位由 ChronoUnit 决定） */
    public static long between(LocalDateTime start, LocalDateTime end, ChronoUnit unit) {
        return unit.between(start, end);
    }

    /** 计算年龄 */
    public static int calculateAge(LocalDate birthday) {
        return Period.between(birthday, LocalDate.now()).getYears();
    }

    /** 今天的开始时间 00:00:00 */
    public static LocalDateTime todayStart() {
        return LocalDate.now().atStartOfDay();
    }

    /** 今天的结束时间 23:59:59 */
    public static LocalDateTime todayEnd() {
        return LocalDate.now().atTime(LocalTime.MAX);
    }

    /** 本周一 */
    public static LocalDate thisMonday() {
        return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** 本月第一天 */
    public static LocalDate firstDayOfMonth() {
        return LocalDate.now().with(TemporalAdjusters.firstDayOfMonth());
    }

    /** 本月最后一天 */
    public static LocalDate lastDayOfMonth() {
        return LocalDate.now().with(TemporalAdjusters.lastDayOfMonth());
    }

    /** 是否是今天 */
    public static boolean isToday(LocalDate date) {
        return LocalDate.now().equals(date);
    }

    /** 是否是工作日（周一到周五） */
    public static boolean isWorkday(LocalDate date) {
        DayOfWeek dow = date.getDayOfWeek();
        return dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY;
    }

    /** 获取时间戳（秒） */
    public static long epochSecond() {
        return Instant.now().getEpochSecond();
    }

    /** 获取时间戳（毫秒） */
    public static long epochMilli() {
        return Instant.now().toEpochMilli();
    }
}

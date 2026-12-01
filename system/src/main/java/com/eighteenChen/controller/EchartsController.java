package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.util.*;

@Tag(name = "数据统计")
@RestController
@RequestMapping("/echarts")
public class EchartsController {

    @Resource
    private IUserService userService;

    @Operation(summary = "获取会员统计")
    @GetMapping("/members")
    public Result members() {
        List<User> users = userService.list();
        int[] totalByQuarter = new int[4];
        int[] annualByQuarter = new int[4];

        Calendar cal = Calendar.getInstance();
        int currentYear = cal.get(Calendar.YEAR);

        for (User user : users) {
            if (user.getCreateTime() == null) continue;
            cal.setTime(user.getCreateTime());
            int month = cal.get(Calendar.MONTH);
            int year = cal.get(Calendar.YEAR);
            int quarter = month / 3;

            totalByQuarter[quarter]++;

            if (year == currentYear) {
                annualByQuarter[quarter]++;
            }
        }

        // 语义化字段：totalByQuarter=累计按季度新增，currentYearByQuarter=今年按季度新增。
        // TNOP/NOAR 为历史缩写字段，保留以兼容既有前端版本。
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("labels", List.of("Q1", "Q2", "Q3", "Q4"));
        data.put("totalByQuarter", totalByQuarter);
        data.put("currentYearByQuarter", annualByQuarter);
        data.put("total", Arrays.stream(totalByQuarter).sum());
        data.put("currentYearTotal", Arrays.stream(annualByQuarter).sum());
        data.put("TNOP", totalByQuarter);
        data.put("NOAR", annualByQuarter);
        return Result.success(data);
    }
}

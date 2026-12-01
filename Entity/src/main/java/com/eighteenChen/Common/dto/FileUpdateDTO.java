package com.eighteenChen.Common.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class FileUpdateDTO {
    @NotNull(message = "文件ID不能为空")
    private Integer id;
    private Boolean enable;
}

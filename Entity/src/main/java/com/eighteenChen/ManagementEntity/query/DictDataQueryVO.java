package com.eighteenChen.ManagementEntity.query;

import com.eighteenChen.Common.query.PageParam;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DictDataQueryVO extends PageParam {
    @NotBlank(message = "字典类型不能为空")
    private String type;
    private String label;
}

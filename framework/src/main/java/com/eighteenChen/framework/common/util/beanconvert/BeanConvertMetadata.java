package com.eighteenChen.framework.common.util.beanconvert;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BeanConvertMetadata {
    private String sourceClass;
    private String targetClass;
    private Set<String> ignoredFields;
}

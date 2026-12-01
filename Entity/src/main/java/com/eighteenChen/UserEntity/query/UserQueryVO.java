package com.eighteenChen.UserEntity.query;

import com.eighteenChen.Common.query.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class UserQueryVO extends PageParam {
    private Long tenantId;
    /** 部门筛选，包含所选部门及其下级部门 */
    private Long deptId;
    private String username;
    private String nickname;
    private String phone;
    private String email;
    private String address;
}

package com.eighteenChen.MessagingEntity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.extension.activerecord.Model;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户通知实体
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("sys_user_notification")
public class UserNotification extends Model<UserNotification> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 乐观锁版本号。该平台表不参与租户隔离，但仍使用公共审计字段。 */
    @Version
    private Long version;

    /** 创建者ID。站内信由系统投递时通常为空。 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;

    /** 创建时间。 */
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;

    /** 更新者ID。 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;

    /** 更新时间。 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updateTime;

    /** 逻辑删除标识。 */
    @TableLogic(value = "0", delval = "1")
    private Integer isDeleted;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 对应的渠道投递记录，用于重试幂等。 */
    private Long deliveryId;

    /** 渠道模板快照来源。 */
    private Long channelTemplateId;

    /** 渲染时使用的模板参数 JSON。 */
    private String templateParams;

    /** 接收用户ID */
    private Long userId;

    /** 模板编码 */
    private String templateCode;

    /** 配置编码 */
    private String configCode;

    /** 通知标题 */
    private String title;

    /** 通知内容 */
    private String content;

    /** 通知类型（1系统 2业务 3个人） */
    private Integer type;

    /** 通知渠道 */
    private String channel;

    /** 业务类型 */
    private String bizType;

    /** 是否已读（0未读 1已读） */
    private Integer isRead;

    /** 阅读时间 */
    private Date readTime;

    /** 跳转类型（route路由 url外链 none不跳转） */
    private String linkType;

    /** 跳转地址 */
    private String linkValue;

}

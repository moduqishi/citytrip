package com.citytrip.model.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AdminUserVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 id、username、nickname、role、status、createTime、updateTime。
 */
@Data
public class AdminUserVO {
    private Long id;
    private String username;
    private String nickname;
    private Integer role;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

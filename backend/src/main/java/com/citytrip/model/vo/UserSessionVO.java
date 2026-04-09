package com.citytrip.model.vo;

import lombok.Data;

/**
 * UserSessionVO 返回对象，封装后端返回给前端页面展示的数据，字段包括 id、username、nickname、role、token。
 */
@Data
public class UserSessionVO {
    private Long id;
    private String username;
    private String nickname;
    private Integer role;
    private String token;
}

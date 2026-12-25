package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import java.io.IOException;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

/**
 * 统一会话登录/恢复单接口聚合返回 VO（包含 Token + 用户资料 + 权限集合 + 菜单树）。
 * 使用显式序列化器输出会话令牌与 TOTP 临时令牌，避免被全局 SensitiveBeanSerializerModifier 自动脱敏为 ******。
 */
@Data
@JsonSerialize(using = AuthSessionLoginVO.Serializer.class)
public class AuthSessionLoginVO implements Serializable {
    private static final long serialVersionUID = 1L;

    private boolean requiresTotp;
    private String tempToken;
    private String userEmailMasked;
    private String token;
    private boolean forcePasswordChange;
    private AuthUserProfileVO user;
    private List<String> roles;
    private List<String> permissions;
    private List<AuthMenuNodeVO> menus;

    @Override
    public String toString() {
        Long userId = user != null ? user.getUserId() : null;
        return "AuthSessionLoginVO[requiresTotp=" + requiresTotp
                + ", forcePasswordChange=" + forcePasswordChange
                + ", userId=" + userId + "]";
    }

    public static final class Serializer extends StdSerializer<AuthSessionLoginVO> {
        public Serializer() {
            super(AuthSessionLoginVO.class);
        }

        @Override
        public void serialize(AuthSessionLoginVO value,
                              JsonGenerator output,
                              SerializerProvider provider) throws IOException {
            output.writeStartObject();
            output.writeBooleanField("requiresTotp", value.isRequiresTotp());
            output.writeObjectField("tempToken", value.getTempToken());
            output.writeObjectField("userEmailMasked", value.getUserEmailMasked());
            output.writeObjectField("token", value.getToken());
            output.writeBooleanField("forcePasswordChange", value.isForcePasswordChange());
            output.writeObjectField("user", value.getUser());
            output.writeObjectField("roles", value.getRoles());
            output.writeObjectField("permissions", value.getPermissions());
            output.writeObjectField("menus", value.getMenus());
            output.writeEndObject();
        }
    }
}

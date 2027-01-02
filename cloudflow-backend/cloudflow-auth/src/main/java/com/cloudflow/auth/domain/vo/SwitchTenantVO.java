package com.cloudflow.auth.domain.vo;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import java.io.IOException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 切换租户响应视图。
 * 使用显式序列化器输出切换后的新会话令牌，避免被全局 SensitiveBeanSerializerModifier 自动脱敏为 ******。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonSerialize(using = SwitchTenantVO.Serializer.class)
public class SwitchTenantVO {
    private String token;
    private Long tenantId;
    private String tenantCode;
    private String message;

    @Override
    public String toString() {
        return "SwitchTenantVO[tenantId=" + tenantId + ", tenantCode=" + tenantCode + "]";
    }

    public static final class Serializer extends StdSerializer<SwitchTenantVO> {
        public Serializer() {
            super(SwitchTenantVO.class);
        }

        @Override
        public void serialize(SwitchTenantVO value,
                              JsonGenerator output,
                              SerializerProvider provider) throws IOException {
            output.writeStartObject();
            output.writeObjectField("token", value.getToken());
            output.writeObjectField("tenantId", value.getTenantId());
            output.writeObjectField("tenantCode", value.getTenantCode());
            output.writeObjectField("message", value.getMessage());
            output.writeEndObject();
        }
    }
}

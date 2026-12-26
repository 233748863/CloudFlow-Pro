package com.cloudflow.common.sensitive.jackson;

import com.cloudflow.common.sensitive.annotation.Sensitive;
import com.cloudflow.common.sensitive.context.SensitiveContext;
import com.cloudflow.common.sensitive.enums.SensitiveType;
import com.cloudflow.common.sensitive.utils.SensitiveUtils;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

/**
 * 敏感字段序列化器。
 * <p>
 * 默认对所有角色统一脱敏；仅在以下两种场景输出明文：
 * 1. 内部消息负载序列化（cloudflow.message.internal-payload = true）；
 * 2. 经权限校验与审计留痕开启 {@link SensitiveContext} 且字段非凭据类、允许业务明文展示。
 */
public class SensitiveJsonSerializer extends StdSerializer<Object> implements ContextualSerializer {

    private final SensitiveType sensitiveType;
    private final String fieldName;
    private final Collection<String> extraSensitiveFields;
    private final boolean allowPlaintext;

    public SensitiveJsonSerializer() {
        this(SensitiveType.AUTO, null, Collections.emptyList(), true);
    }

    public SensitiveJsonSerializer(SensitiveType sensitiveType, String fieldName, Collection<String> extraSensitiveFields) {
        this(sensitiveType, fieldName, extraSensitiveFields, true);
    }

    public SensitiveJsonSerializer(SensitiveType sensitiveType,
                                   String fieldName,
                                   Collection<String> extraSensitiveFields,
                                   boolean allowPlaintext) {
        super(Object.class);
        this.sensitiveType = sensitiveType;
        this.fieldName = fieldName;
        this.extraSensitiveFields = extraSensitiveFields == null ? Collections.emptyList() : extraSensitiveFields;
        this.allowPlaintext = allowPlaintext;
    }

    @Override
    public void serialize(Object value, JsonGenerator gen, SerializerProvider provider) throws IOException {
        if (value == null) {
            provider.defaultSerializeNull(gen);
            return;
        }
        String text = String.valueOf(value);
        if (Boolean.TRUE.equals(provider.getAttribute("cloudflow.message.internal-payload"))) {
            gen.writeString(text);
            return;
        }
        if (canUnmaskInBusinessContext() && SensitiveContext.isPlaintextAllowed()) {
            gen.writeString(text);
            return;
        }
        gen.writeString(SensitiveUtils.maskByType(sensitiveType, fieldName, text, extraSensitiveFields));
    }

    @Override
    public JsonSerializer<?> createContextual(SerializerProvider provider, BeanProperty property) throws JsonMappingException {
        if (property == null) {
            return this;
        }
        Sensitive sensitive = property.getAnnotation(Sensitive.class);
        if (sensitive == null) {
            sensitive = property.getContextAnnotation(Sensitive.class);
        }
        if (sensitive == null) {
            return provider.findValueSerializer(property.getType(), property);
        }
        return new SensitiveJsonSerializer(
            sensitive.type(),
            property.getName(),
            Arrays.asList(sensitive.extraSensitiveFields()),
            sensitive.allowPlaintext()
        );
    }

    private boolean canUnmaskInBusinessContext() {
        if (!allowPlaintext || sensitiveType == null || sensitiveType.isCredential()) {
            return false;
        }
        if (sensitiveType == SensitiveType.AUTO && SensitiveUtils.isSecretField(fieldName, extraSensitiveFields)) {
            return false;
        }
        return true;
    }
}

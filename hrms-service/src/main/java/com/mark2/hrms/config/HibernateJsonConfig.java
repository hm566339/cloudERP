package com.mark2.hrms.config;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.type.descriptor.java.JavaType;
import org.hibernate.type.format.FormatMapper;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Type;

@Configuration
public class HibernateJsonConfig {

    @Bean
    public HibernatePropertiesCustomizer jackson3JsonFormatMapperCustomizer(JsonMapper jsonMapper) {
        FormatMapper mapper = new Jackson3FormatMapper(jsonMapper);
        return properties -> properties.put(AvailableSettings.JSON_FORMAT_MAPPER, mapper);
    }

    static final class Jackson3FormatMapper implements FormatMapper {
        private final JsonMapper jsonMapper;

        Jackson3FormatMapper(JsonMapper jsonMapper) {
            this.jsonMapper = jsonMapper;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> T fromString(CharSequence charSequence, JavaType<T> javaType, WrapperOptions wrapperOptions) {
            if (charSequence == null) {
                return null;
            }
            Type type = javaType.getJavaType();
            return (T) jsonMapper.readValue(charSequence.toString(), jsonMapper.constructType(type));
        }

        @Override
        public <T> String toString(T value, JavaType<T> javaType, WrapperOptions wrapperOptions) {
            if (value == null) {
                return null;
            }
            return jsonMapper.writeValueAsString(value);
        }
    }
}

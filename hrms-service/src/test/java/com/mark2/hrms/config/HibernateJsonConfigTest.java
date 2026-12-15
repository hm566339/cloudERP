package com.mark2.hrms.config;

import org.hibernate.type.descriptor.java.JavaType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HibernateJsonConfigTest {

    @Test
    @SuppressWarnings("unchecked")
    void jackson3FormatMapperRoundTripsToolsJacksonJsonNode() {
        JsonMapper jsonMapper = JsonMapper.builder().build();
        HibernateJsonConfig.Jackson3FormatMapper mapper = new HibernateJsonConfig.Jackson3FormatMapper(jsonMapper);

        JsonNode original = jsonMapper.createObjectNode().put("event", "ATTENDANCE_ANOMALY").put("count", 2);
        JavaType<JsonNode> jsonNodeJavaType = mock(JavaType.class);
        when(jsonNodeJavaType.getJavaType()).thenReturn(JsonNode.class);

        String serialized = mapper.toString(original, jsonNodeJavaType, null);
        JsonNode deserialized = mapper.fromString(serialized, jsonNodeJavaType, null);

        assertThat(deserialized).isNotNull();
        assertThat(deserialized.get("event").asString()).isEqualTo("ATTENDANCE_ANOMALY");
        assertThat(deserialized.get("count").asInt()).isEqualTo(2);
    }
}

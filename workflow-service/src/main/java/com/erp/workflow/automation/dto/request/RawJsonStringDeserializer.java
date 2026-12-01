package com.erp.workflow.automation.dto.request;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.ObjectCodec;
import com.fasterxml.jackson.core.TreeNode;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;

/**
 * Jackson deserializer that accepts either a pre-serialized JSON string or a raw JSON object/array
 * and converts it into a compact JSON string representation.
 */
public class RawJsonStringDeserializer extends JsonDeserializer<String> {

    private static final ObjectMapper FALLBACK_MAPPER = new ObjectMapper();

    @Override
    public String deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
        JsonToken token = p.currentToken();
        if (token == null || token == JsonToken.VALUE_NULL) {
            return null;
        }
        if (token == JsonToken.VALUE_STRING) {
            return p.getValueAsString();
        }
        if (token.isScalarValue()) {
            return p.getValueAsString();
        }
        TreeNode tree = p.readValueAsTree();
        if (tree == null) {
            return null;
        }
        ObjectCodec codec = p.getCodec();
        if (codec instanceof ObjectMapper mapper) {
            return mapper.writeValueAsString(tree);
        }
        return FALLBACK_MAPPER.writeValueAsString(tree);
    }
}

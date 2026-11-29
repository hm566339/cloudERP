package com.erp.workflow.automation.engine.node;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@Slf4j
public class AutomationNodeRegistry {

    private final Map<String, NodeExecutionHandler> handlers = new HashMap<>();

    public AutomationNodeRegistry(List<NodeExecutionHandler> handlerList) {
        if (handlerList != null) {
            for (NodeExecutionHandler handler : handlerList) {
                register(handler);
            }
        }
    }

    public void register(NodeExecutionHandler handler) {
        String key = handler.getNodeType().toLowerCase();
        handlers.put(key, handler);
        log.info("Registered automation node handler for type: '{}'", key);
    }

    public Optional<NodeExecutionHandler> getHandler(String nodeType) {
        if (nodeType == null) {
            return Optional.empty();
        }
        String key = nodeType.toLowerCase().trim();
        NodeExecutionHandler direct = handlers.get(key);
        if (direct != null) {
            return Optional.of(direct);
        }

        // Fuzzy match: if nodeType contains "trigger" -> return trigger handler
        if (key.contains("trigger")) {
            return Optional.ofNullable(handlers.get("trigger"));
        }
        // If nodeType contains "condition" or "if" -> return if condition handler
        if (key.contains("condition") || key.contains("if")) {
            return Optional.ofNullable(handlers.get("condition:if"));
        }
        // If nodeType contains "transform" or "set" -> return set handler
        if (key.contains("transform") || key.contains("set")) {
            return Optional.ofNullable(handlers.get("transform:set"));
        }
        // If nodeType contains "delay" -> return delay handler
        if (key.contains("delay")) {
            return Optional.ofNullable(handlers.get("delay"));
        }

        return Optional.empty();
    }

    public boolean isSupported(String nodeType) {
        return getHandler(nodeType).isPresent();
    }

    public Set<String> getRegisteredNodeTypes() {
        return Collections.unmodifiableSet(handlers.keySet());
    }
}

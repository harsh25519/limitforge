package dev.hkb.limitforge.config;

import dev.hkb.limitforge.constants.AlgorithmType;
import dev.hkb.limitforge.constants.FailureMode;
import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.constants.StorageType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LimitForgePropertiesTest {

    @Test
    void defaults_are_populated_for_standard_configuration() {
        LimitForgeProperties properties = new LimitForgeProperties();

        assertTrue(properties.isEnabled());
        assertEquals(StorageType.IN_MEMORY, properties.getStorage());
        assertEquals(AlgorithmType.TOKEN_BUCKET, properties.getDefaults().getAlgorithm());
        assertEquals(100L, properties.getDefaults().getLimit());
        assertEquals(10L, properties.getDefaults().getRefillRate());
        assertEquals(Duration.ofSeconds(60), properties.getDefaults().getWindow());
        assertEquals(KeyType.IP, properties.getDefaults().getKeyType());
        assertEquals(List.of("/**"), properties.getDefaults().getPaths());
        assertEquals(FailureMode.FAIL_OPEN, properties.getDefaults().getFailureMode());
        assertNotNull(properties.getPolicies());
    }

    @Test
    void setters_update_nested_policy_and_global_values() {
        LimitForgeProperties properties = new LimitForgeProperties();

        properties.setEnabled(false);
        properties.setStorage(StorageType.REDIS);

        LimitForgeProperties.Policy defaults = new LimitForgeProperties.Policy();
        defaults.setAlgorithm(AlgorithmType.SLIDING_WINDOW);
        defaults.setLimit(50L);
        defaults.setRefillRate(5L);
        defaults.setWindow(Duration.ofSeconds(30));
        defaults.setKeyType(KeyType.USER);
        defaults.setPaths(List.of("/api/**"));
        defaults.setMethods(List.of("GET", "POST"));
        defaults.setPriority(3);
        defaults.setFailureMode(FailureMode.FAIL_CLOSED);
        Map<String, String> metadata = new HashMap<>();
        metadata.put("team", "platform");
        defaults.setMetadata(metadata);
        properties.setDefaults(defaults);

        LimitForgeProperties.Policy custom = new LimitForgeProperties.Policy();
        custom.setAlgorithm(AlgorithmType.TOKEN_BUCKET);
        custom.setLimit(15L);
        custom.setRefillRate(2L);
        custom.setWindow(Duration.ofSeconds(10));
        custom.setKeyType(KeyType.USER);
        custom.setPaths(List.of("/checkout"));
        custom.setMethods(List.of("POST"));
        custom.setPriority(7);
        custom.setFailureMode(FailureMode.FAIL_CLOSED);

        Map<String, LimitForgeProperties.Policy> policies = new HashMap<>();
        policies.put("checkout", custom);
        properties.setPolicies(policies);

        assertFalse(properties.isEnabled());
        assertEquals(StorageType.REDIS, properties.getStorage());
        assertEquals(AlgorithmType.SLIDING_WINDOW, properties.getDefaults().getAlgorithm());
        assertEquals(50L, properties.getDefaults().getLimit());
        assertEquals(5L, properties.getDefaults().getRefillRate());
        assertEquals(Duration.ofSeconds(30), properties.getDefaults().getWindow());
        assertEquals(KeyType.USER, properties.getDefaults().getKeyType());
        assertEquals(List.of("/api/**"), properties.getDefaults().getPaths());
        assertEquals(List.of("GET", "POST"), properties.getDefaults().getMethods());
        assertEquals(3, properties.getDefaults().getPriority());
        assertEquals(FailureMode.FAIL_CLOSED, properties.getDefaults().getFailureMode());
        assertEquals("platform", properties.getDefaults().getMetadata().get("team"));
        assertEquals(1, properties.getPolicies().size());
        assertEquals(List.of("/checkout"), properties.getPolicies().get("checkout").getPaths());
        assertEquals(7, properties.getPolicies().get("checkout").getPriority());
    }
}

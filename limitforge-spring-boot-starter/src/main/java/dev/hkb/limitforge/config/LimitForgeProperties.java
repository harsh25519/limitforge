package dev.hkb.limitforge.config;

import dev.hkb.limitforge.constants.AlgorithmType;
import dev.hkb.limitforge.constants.FailureMode;
import dev.hkb.limitforge.constants.KeyType;
import dev.hkb.limitforge.constants.StorageType;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ConfigurationProperties(prefix = "limitforge")
public class LimitForgeProperties {

    private boolean enabled = true;
    private StorageType storage = StorageType.IN_MEMORY;

    private Policy defaults = new Policy();

    private Map<String, Policy> policies = new HashMap<>();

    private Redis redis = new Redis();

    public static class Policy {
        private AlgorithmType algorithm = AlgorithmType.TOKEN_BUCKET;
        private long limit = 100;
        private long refillRate = 10;
        private Duration window = Duration.ofSeconds(60);
        private KeyType keyType = KeyType.IP;
        private List<String> paths = List.of("/**");
        private List<String> methods = List.of();
        private Map<String, String> metadata = new HashMap<>();
        private int priority = 0;
        private FailureMode failureMode = FailureMode.FAIL_OPEN;

        // Getters and Setters
        public AlgorithmType getAlgorithm() { return algorithm; }
        public void setAlgorithm(AlgorithmType algorithm) { this.algorithm = algorithm; }

        public long getLimit() { return limit; }
        public void setLimit(long limit) { this.limit = limit; }

        public long getRefillRate() { return refillRate; }
        public void setRefillRate(long refillRate) { this.refillRate = refillRate; }

        public Duration getWindow() { return window; }
        public void setWindow(Duration window) { this.window = window; }

        public KeyType getKeyType() { return keyType; }
        public void setKeyType(KeyType keyType) { this.keyType = keyType; }

        public List<String> getPaths() { return paths; }
        public void setPaths(List<String> paths) { this.paths = paths; }

        public List<String> getMethods() { return methods; }
        public void setMethods(List<String> methods) { this.methods = methods; }

        public Map<String, String> getMetadata() { return metadata; }
        public void setMetadata(Map<String, String> metadata) { this.metadata = metadata; }

        public int getPriority() { return priority; }
        public void setPriority(int priority) { this.priority = priority; }

        public FailureMode getFailureMode() { return failureMode; }
        public void setFailureMode(FailureMode failureMode) { this.failureMode = failureMode; }
    }

    public static class Redis {
        private String host = "localhost";
        private int port = 6379;
        private int timeoutMs = 2000;
        private String password;

        public String getHost() { return host; }
        public void setHost(String host) { this.host = host; }
        public int getPort() { return port; }
        public void setPort(int port) { this.port = port; }
        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
    }

    public boolean isEnabled() {
        return enabled;
    }
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public StorageType getStorage() {
        return storage;
    }
    public void setStorage(StorageType storage) {
        this.storage = storage;
    }

    public Policy getDefaults() {
        return defaults;
    }
    public void setDefaults(Policy defaults) {
        this.defaults = defaults;
    }

    public Map<String, Policy> getPolicies() {
        return policies;
    }
    public void setPolicies(Map<String, Policy> policies) {
        this.policies = policies;
    }
    public Redis getRedis() {
        return redis;
    }
    public void setRedis(Redis redis) {
        this.redis = redis;
    }
}
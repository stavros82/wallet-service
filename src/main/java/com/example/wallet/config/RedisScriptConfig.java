package com.example.wallet.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.script.RedisScript;

/**
 * Redis Lua script configuration for atomic operations.
 * These scripts ensure lock operations are atomic and race-condition-free.
 */
@Configuration
public class RedisScriptConfig {

    /**
     * Lua script for atomic lock release with ownership verification.
     * Ensures only the lock owner can release the lock.
     *
     * Returns: 1 if lock was released, 0 if lock was not owned by caller
     */
    @Bean
    public RedisScript<Long> releaseLockScript() {
        return new InlineRedisScript<>(
                "if redis.call('get', KEYS[1]) == ARGV[1] then " +
                        "  return redis.call('del', KEYS[1]) " +
                        "else " +
                        "  return 0 " +
                        "end",
                Long.class
        );
    }

    /**
     * Inline implementation of RedisScript for Lua script execution.
     */
    public static class InlineRedisScript<T> implements RedisScript<T> {
        private final String script;
        private final Class<T> resultType;

        public InlineRedisScript(String script, Class<T> resultType) {
            this.script = script;
            this.resultType = resultType;
        }

        @Override
        public String getSha1() {
            return org.springframework.util.DigestUtils.md5DigestAsHex(script.getBytes());
        }

        @Override
        public Class<T> getResultType() {
            return resultType;
        }

        @Override
        public String getScriptAsString() {
            return script;
        }
    }
}

package me.geon.tx.order.application;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
public class RedisLockService {
    private final StringRedisTemplate redisTemplate;

    public RedisLockService(StringRedisTemplate stringRedisTemplate) {
        this.redisTemplate = stringRedisTemplate;
    }

    public boolean tryLock(String key, String value) {
        return redisTemplate.opsForValue().setIfAbsent(key, value);
    }

    public void releaseLock(String key) {
        redisTemplate.delete(key);
    }
}

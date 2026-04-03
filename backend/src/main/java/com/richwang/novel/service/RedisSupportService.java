package com.richwang.novel.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisSupportService {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private final Map<String, Long> counterFallback = new ConcurrentHashMap<>();
    private final Map<String, List<String>> listFallback = new ConcurrentHashMap<>();

    public long increaseDailyCount(String keyPrefix, Long userId) {
        String key = keyPrefix + ":" + userId + ":" + LocalDate.now();
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            redisTemplate.expire(key, Duration.ofDays(2));
            return count == null ? 0 : count;
        } catch (Exception e) {
            return counterFallback.merge(key, 1L, Long::sum);
        }
    }

    public void saveContext(String key, List<String> context, Duration duration) {
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(context), duration);
        } catch (Exception e) {
            listFallback.put(key, new ArrayList<>(context));
            log.warn("Redis写入上下文失败，已使用内存兜底");
        }
    }

    public List<String> getContext(String key) {
        try {
            String value = redisTemplate.opsForValue().get(key);
            if (value == null || value.isBlank()) {
                return new ArrayList<>();
            }
            return objectMapper.readValue(value, new TypeReference<>() {
            });
        } catch (Exception e) {
            return new ArrayList<>(listFallback.getOrDefault(key, new ArrayList<>()));
        }
    }

    public void deleteKey(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception ignored) {
            // ignore
        }
        listFallback.remove(key);
    }
}

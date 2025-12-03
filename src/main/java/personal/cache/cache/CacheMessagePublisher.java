package personal.cache.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class CacheMessagePublisher {

    private final StringRedisTemplate stringRedisTemplate;
    private final JsonMapper mapper;

    public void publish(String redisKey) {
        try {
            CacheMessage msg = new CacheMessage(redisKey);
            String json = mapper.writeValueAsString(msg);
            stringRedisTemplate.convertAndSend("cache-invalidate", json);
        } catch (Exception e) {
            log.error("Error while publishing cache sync message", e);
        }
    }
}

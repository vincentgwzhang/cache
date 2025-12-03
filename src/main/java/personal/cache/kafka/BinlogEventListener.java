package personal.cache.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import personal.cache.cache.CacheTemplate;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(value = "binlog.listener.enabled", havingValue = "true")
public class BinlogEventListener {

    private final JsonMapper jsonMapper;
    private final CacheTemplate cacheTemplate;

    @KafkaListener(topics = "binlog-product-topic", groupId = "cache-sync-group")
    public void onMessage(String json) {

        try {
            BinlogEventMessage msg = jsonMapper.readValue(json, BinlogEventMessage.class);

            if (!"product".equals(msg.getTable())) {
                return;
            }

            Object id = msg.getData().get("id");
            if (id == null) return;

            String redisKey = "product:" + id;
            cacheTemplate.deleteKeyFromAllLevels(redisKey, false);
            log.info("[BINLOG] Evicted cache key={} because DB changed", redisKey);
        } catch (Exception e) {
            log.error("[BINLOG] Failed to process message: {}", json, e);
        }
    }
}

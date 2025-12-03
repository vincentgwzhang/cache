package personal.cache.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
@Slf4j
public class CacheMessageSubscriber {

    private final CacheLevel1 cacheLevel1;

    private final JsonMapper mapper;

    public void handleMessage(String json) {
        try {
            CacheMessage msg = mapper.readValue(json, CacheMessage.class);
            cacheLevel1.delete(msg.getKey());
            log.info("[Cache Sync] L1 cleared for key: {}", msg.getKey());
        } catch (Exception e) {
            log.error("Error while processing cache sync message", e);
        }
    }
}

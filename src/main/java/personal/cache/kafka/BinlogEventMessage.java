package personal.cache.kafka;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class BinlogEventMessage {
    private String database;
    private String table;
    private String type;
    private Map<String, Object> data;
}
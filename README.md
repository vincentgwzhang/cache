L2 TTL 必须至少是 L1 TTL 的 3–5 倍。

```sql
CREATE TABLE `product` (
    `id` BIGINT PRIMARY KEY AUTO_INCREMENT,
    `name` VARCHAR(255) NOT NULL,
    `price` DECIMAL(10,2) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```


kafka-topics --create --topic binlog-product-topic --bootstrap-server localhost:9092 --partitions 1 --replication-factor 1
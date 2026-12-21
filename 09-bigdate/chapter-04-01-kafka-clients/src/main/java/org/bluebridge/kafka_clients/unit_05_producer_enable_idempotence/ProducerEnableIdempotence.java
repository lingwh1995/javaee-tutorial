package org.bluebridge.kafka_clients.unit_05_producer_enable_idempotence;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

/**
 * 在生产者端启用幂等性
 *
 * @author lingwh
 * @date 2026/12/16 11:17
 */
public class ProducerEnableIdempotence {

    // 12小时制
    private static final DateTimeFormatter DATE_TIME_12H_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm:ss");

    // 24小时制
    private static final DateTimeFormatter DATE_TIME_24H_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) {
        // 1. 创建 kafka 生产者的配置对象
        Properties properties = new Properties();

        // 2. 给 kafka 配置对象添加配置信息：bootstrap.servers
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "hadoop21:9092");

        // key,value 序列化（必须）：key.serializer，value.serializer
        //properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, "org.apache.kafka.common.serialization.StringSerializer");
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        //properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, "org.apache.kafka.common.serialization.StringSerializer");
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());

        // ----------------------------- 开启幂等性配置开始 -----------------------------
        // 幂等性下面三个参数都要配置，不要只开启幂等性

        // 开启幂等性
        properties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, "true");
        // 设置 acks
        properties.put(ProducerConfig.ACKS_CONFIG, "all");
        /**
         * 客户端在单条连接上，最多可以发送多少个尚未收到应答的请求，达到该数量后客户端会阻塞。
         * 注意：
         * 1. 如果该配置大于 1，并且 enable.idempotence 为 false，开启重试时，发送失败后存在消息乱序风险，如果关闭重试，或者 enable.idempotence 为 true，则会保证顺序。
         * 2. 开启幂等性要求该值 ≤ 5，因为 Broker 只为每个生产者最多保留 5 个批次；大于 5 时，Broker 端旧批次可能被清理。
         */
        properties.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        // retries 推荐不硬写，交给 delivery.timeout.ms 控制
        // ----------------------------- 开启幂等性配置结束 -----------------------------

        // 3. 创建 kafka 生产者对象
        KafkaProducer<String, String> kafkaProducer = new KafkaProducer<String, String>(properties);

        // 4. 调用 send 方法,发送消息
        for (int i = 0; i < 10; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-idempotence",
                            "producer async " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
                    )
            );
        }

        // 5. 关闭资源
        kafkaProducer.close();
    }

}

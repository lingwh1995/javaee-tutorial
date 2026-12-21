package org.bluebridge.kafka_clients.unit_02_producer_partition.demo_01_kafka_partitioner;

import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

/**
 * 测试 kafka 提供的五种分区方案
 *
 * # 删除 test-partition 主题
 * kafka-topics.sh --bootstrap-server hadoop21:9092 --delete --topic test-partition
 *
 * # 创建一个带有 3 分区 3 副本的 test-partition 主题
 * kafka-topics.sh --bootstrap-server hadoop21:9092 --create --partitions 3 --replication-factor 3 --topic test-partition
 *
 * public class ProducerRecord<K, V> {
 *
 *     public ProducerRecord(String topic, Integer partition, Long timestamp, K key, V value, Iterable<Header> headers) { }
 *
 *     public ProducerRecord(String topic, Integer partition, Long timestamp, K key, V value) { }
 *
 *     public ProducerRecord(String topic, Integer partition, K key, V value, Iterable<Header> headers) { }
 *
 *     public ProducerRecord(String topic, Integer partition, K key, V value) { } - 固定分区
 *
 *     public ProducerRecord(String topic, K key, V value) { } - 根据 key 的 hash 值分区，为 null 时走粘性分区
 *
 *     public ProducerRecord(String topic, V value) { } - 粘性分区
 *
 * }
 *
 * @author lingwh
 * @date 2026/12/12 15:32
 */
public class ProducerPartition {

    // 12小时制
    private static final DateTimeFormatter DATE_TIME_12H_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd hh:mm:ss");

    // 24小时制
    private static final DateTimeFormatter DATE_TIME_24H_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void main(String[] args) throws InterruptedException {
        // 1. 创建 kafka 生产者的配置对象
        Properties properties = new Properties();

        // 2. 给 kafka 配置对象添加配置信息：bootstrap.servers
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "hadoop21:9092");

        // key,value 序列化（必须）：key.serializer，value.serializer
        //properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, "org.apache.kafka.common.serialization.StringSerializer");
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        //properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, "org.apache.kafka.common.serialization.StringSerializer");
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());

        // 3. 创建 kafka 生产者对象
        KafkaProducer<String, String> kafkaProducer = new KafkaProducer<String, String>(properties);

        long start = System.currentTimeMillis();

        // 4. 调用send方法,发送消息（每次只调用其中一个方法，其余两个注掉）
        //sendWithFixedPartition(kafkaProducer);  // 方案1：固定分区
        //sendWithKeyHashPartition(kafkaProducer);  // 方案2：根据 key 的 hash 分区，key 为 null 时走粘性分区
        sendWithStickyPartition(kafkaProducer); // 方案3：粘性分区

        long end = System.currentTimeMillis();

        // 异步发送时，这条日志第一行就输出了
        System.out.println(Thread.currentThread().getName() + " 发送数据一共用了 " + (end - start) + " ms");

        // 5. 关闭资源
        kafkaProducer.close();
    }

    /**
     * 共享的回调：该方法在 Producer 收到 ack 时调用，为异步调用
     */
    private static final Callback CALLBACK = new Callback() {
        @Override
        public void onCompletion(RecordMetadata metadata, Exception exception) {
            if (exception == null) {
                // 没有异常,输出信息到控制台
                System.out.println("线程名：" + Thread.currentThread().getName()
                        + ", 主题：" + metadata.topic()
                        + ", 分区：" + metadata.partition()
                        + ", 时间戳：" + metadata.timestamp());
            } else {
                // 出现异常打印
                exception.printStackTrace();
            }
        }
    };

    /**
     * 方案3：public ProducerRecord(String topic, Integer partition, K key, V value) { } - 固定分区
     *
     * @param kafkaProducer kafka 生产者
     */
    private static void sendWithFixedPartition(KafkaProducer<String, String> kafkaProducer) {
        for (int i = 0; i < 30; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-partition",
                            1,
                            null,
                            "producer async callback " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
                    ),
                    CALLBACK
            );
        }
    }

    /**
     * 方案4：public ProducerRecord(String topic, K key, V value) { } - 根据 key 的 hash 值分区，为 null 时走粘性分区
     *
     * @param kafkaProducer kafka 生产者
     */
    private static void sendWithKeyHashPartition(KafkaProducer<String, String> kafkaProducer) {
        for (int i = 0; i < 30; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-partition",
                            null,
                            "producer async callback " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
                    ),
                    CALLBACK
            );
        }
    }

    /**
     * 方案5：public ProducerRecord(String topic, V value) { } - 粘性分区
     *
     * @param kafkaProducer kafka 生产者
     */
    private static void sendWithStickyPartition(KafkaProducer<String, String> kafkaProducer) {
        for (int i = 0; i < 30; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-partition",
                            "producer async callback " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
                    ),
                    CALLBACK
            );
        }
    }
}
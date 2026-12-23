package org.bluebridge.kafka_clients.unit_08_consumer_commit_offset_mode.demo_03_consumer_commit_offset_by_hand_async;

import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

/**
 * 测试 消费者 用的生产者（测试手动同步提交 offset）
 *
 * @author lingwh
 * @date 2026/12/21 16:57
 */
public class ProducerTestCommitOffsetByHandAsync {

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

        // 4. 调用send方法,发送消息
        for (int i = 0; i < 1; i++) {
            kafkaProducer.send(
                    // 指定分区号 0~5，(topic, partition, key, value) 中第二个参数是分区号
                    // 注意：主题 test-consumer-range 必须至少有 6 个分区，否则指定不存在的分区会导致对应消息发送失败
                    new ProducerRecord<>(
                            "test-consumer-offset",
                            i,
                            null,
                            "kafka " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
                    ),
                    new Callback() {
                        // 该方法在 Producer 收到 ack 时调用，为异步调用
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
                    }
            );
        }

        long end = System.currentTimeMillis();

        // 异步发送时，这条日志第一行就输出了
        System.out.println(Thread.currentThread().getName() + " 发送数据一共用了 " + (end - start) + " ms");

        // 5. 关闭资源
        kafkaProducer.close();
    }
}

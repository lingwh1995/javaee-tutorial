package org.bluebridge.kafka_clients.unit_02_producer_partition.demo_02_custom_partitioner;

import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

/**
 * 使用自定义分区器发送数据
 *
 * @author lingwh
 * @date 2026/12/14 17:22
 */
public class ProducerPartitionMyPartitioner {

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

        // 3. 添加自定义分区器
        properties.put(ProducerConfig.PARTITIONER_CLASS_CONFIG, "org.bluebridge.kafka_clients.unit_02_partition.demo_02_custom_partitioner.MyPartitioner");

        // 4. 创建 kafka 生产者对象
        KafkaProducer<String, String> kafkaProducer = new KafkaProducer<String, String>(properties);

        long start = System.currentTimeMillis();

        // 5. 调用send方法,发送消息
        for (int i = 0; i < 20; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-partition",
                            "i am kafka " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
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

        for (int i = 0; i < 20; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-partition",
                            "i am nginx " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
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
package org.bluebridge.kafka_clients.unit_03_producer_parameter_optimization;

import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.StringSerializer;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Properties;

/**
 * 生产者优化参数（提高生产者吞吐量）
 *
 * @author lingwh
 * @date 2026/12/14 17:50
 */
public class ProducerOptimizeParameters {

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

        // ----------------------------- 生产者参数调优开始 -----------------------------
        // batch.size：批次大小，默认 16 K
        properties.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);

        /**
         * 按场景参考值
         *
         * 1. 低延迟业务（订单、实时事件，对时延敏感）
         *    - 老版本：0～5
         *    - 新版本保持默认 5 一般足够；不要开很大。
         * 2. 通用平衡（大部分业务）
         *    - 5～20：兼顾延迟和批量效率。
         * 3. 追求更高吞吐量、日志 / 埋点、ETL，能接受一点延迟
         *    - 50～100 很常用；部分云厂商文档推荐 100～1000（适合非实时数据流）
         *    - 再继续加大收益会慢慢变平缓，同时空载时单条消息最大延迟就是这个值。
         *
         * 配套提醒
         *
         * - 和 batch.size（默认 16384）配合一起调，只调一个效果有限；
         * - 不是越大越好：高值会拉高空载消息延迟、占用更多 batch 内存；
         * - 最终要压测：看 p99 延迟、batch 利用率、broker 请求量。
         */
        // linger.ms：等待时间，默认 0
        properties.put(ProducerConfig.LINGER_MS_CONFIG, 5);

        // RecordAccumulator：缓冲区大小，默认 32M：buffer.memory
        properties.put(ProducerConfig.BUFFER_MEMORY_CONFIG, 33554432);

        // compression.type：压缩，默认none，可配置值 gzip、snappy、lz4 和 zstd
        properties.put(ProducerConfig.COMPRESSION_TYPE_CONFIG,"snappy");
        // ----------------------------- 生产者参数调优结束 -----------------------------

        long start = System.currentTimeMillis();

        // 4. 调用send方法,发送消息
        for (int i = 0; i < 30; i++) {
            kafkaProducer.send(
                    new ProducerRecord<>(
                            "test-ppo",
                            "producer async callback " + String.format("%02d", i) + " " + LocalDateTime.now().format(DATE_TIME_24H_FORMATTER)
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

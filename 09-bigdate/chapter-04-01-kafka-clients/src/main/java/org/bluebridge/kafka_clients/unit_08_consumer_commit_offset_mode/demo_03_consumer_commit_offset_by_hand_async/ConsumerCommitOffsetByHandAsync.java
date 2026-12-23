package org.bluebridge.kafka_clients.unit_08_consumer_commit_offset_mode.demo_03_consumer_commit_offset_by_hand_async;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Properties;

/**
 * 消费者（测试手动异步提交 offset）
 *
 * @author lingwh
 * @date 2026/12/21 16:58
 */
public class ConsumerCommitOffsetByHandAsync {

    public static void main(String[] args) {

        // 1.创建消费者的配置对象
        Properties properties = new Properties();

        // 2.给消费者配置对象添加参数
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "hadoop21:9092");

        // 配置序列化 必须
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        // 配置消费者组 必须
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "group-consumer-offset");

        // 是否自动提交 offset
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        // 创建消费者对象
        KafkaConsumer<String, String> kafkaConsumer = new KafkaConsumer<String, String>(properties);

        // 注册主题
        ArrayList<String> topics = new ArrayList<>();
        topics.add("test-consumer-offset");
        kafkaConsumer.subscribe(topics);

        // 拉取数据打印
        // try-catch 包住整个循环体：poll、业务处理都可能抛异常，不能让异常打死消费者进程；
        // 未提交的 offset 会被下一轮 poll 重新消费到（at-least-once 语义）
        while (true) {
            try {
                // 设置1s中消费一批数据
                ConsumerRecords<String, String> consumerRecords = kafkaConsumer.poll(Duration.ofMillis(100));

                // 打印消费到的数据
                for (ConsumerRecord<String, String> consumerRecord : consumerRecords) {
                    System.out.println("ConsumerRecord(topic = " + consumerRecord.topic()
                            + ", partition = " + consumerRecord.partition()
                            + ", leaderEpoch = " + consumerRecord.leaderEpoch().orElse(-1)
                            + ", offset = " + consumerRecord.offset()
                            + ", CreateTime = " + consumerRecord.timestamp()
                            + ", key = " + consumerRecord.key()
                            + ", value = " + consumerRecord.value() + ")");
                }

                // 异步提交 offset
                // 1. commitAsync 立即返回不阻塞主循环，提交结果通过回调异步通知，吞吐量比 commitSync 高
                // 2. 与 commitSync 不同：提交失败不会抛异常、也不会自动重试（重试可能把已过期 generation 的
                //    offset 提交回去造成数据错乱），失败只能通过回调拿到并记录日志
                // 3. 回调中收到 CommitFailedException 同样说明发生了 rebalance，等下一轮 poll 重新入组即可
                kafkaConsumer.commitAsync((offsets, exception) -> {
                    if (exception != null) {
                        System.out.println("异步提交失败：本批次 offset 未提交，下一轮 poll 会重新拉取本批数据！offsets = " + offsets);
                        exception.printStackTrace();
                    }
                });
            } catch (Exception e) {
                // 兜底：poll、业务处理等环节的任何意外异常都不允许终止消费者
                e.printStackTrace();
            }
        }
    }

}

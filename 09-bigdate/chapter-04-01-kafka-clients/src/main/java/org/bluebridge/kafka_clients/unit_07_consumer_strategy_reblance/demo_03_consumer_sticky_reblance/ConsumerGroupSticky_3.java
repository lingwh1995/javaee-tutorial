package org.bluebridge.kafka_clients.unit_07_consumer_strategy_reblance.demo_03_consumer_sticky_reblance;

import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Properties;

/**
 * 消费者组成员-3（使用 Sticky 消费策略和再平衡策略）
 *
 * @author lingwh
 * @date 2026/12/19 17:03
 */
public class ConsumerGroupSticky_3 {

    public static void main(String[] args) {

        // 1.创建消费者的配置对象
        Properties properties = new Properties();

        // 2.给消费者配置对象添加参数
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "hadoop21:9092");

        // 配置序列化 必须
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        // 配置消费者组 必须
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "consumer-group-sticky");

        // 配置消费者组消费策略
        properties.put(ConsumerConfig.PARTITION_ASSIGNMENT_STRATEGY_CONFIG, StickyAssignor.class.getName());

        // 创建消费者对象
        KafkaConsumer<String, String> kafkaConsumer = new KafkaConsumer<String, String>(properties);

        // 注册主题
        ArrayList<String> topics = new ArrayList<>();
        topics.add("test-consumer-sticky");
        kafkaConsumer.subscribe(topics);

        // 拉取数据打印
        while (true) {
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
        }
    }

}

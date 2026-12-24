package org.bluebridge.kafka_clients.unit_09_consumer_offset_by_mysql_transaction;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Properties;

/**
 * 消费者（使用 mysql 作为事务介质解决重复消费和漏消费问题，两张表方案）
 *
 * 核心思路：不用 kafka 原生的 offset 提交（enable.auto.commit=false 且从不调用 commit*），
 * 让 mysql 中的两张表分工协作，并且保证它们的操作在同一个事务里原子提交：
 *     consumer_offset（位移表）：记录消费进度，负责幂等预检查和进度查询
 *     order_message（纯业务表）：order_no + content 纯业务字段，与消息中间件解耦
 *
 * 为什么能同时解决两个问题：
 * 1. 解决漏消费：业务入库与位移更新在同一个 mysql 事务里，要么都成功要么都失败，不存在
 *    "位移已提交、业务没落库"的中间状态；消费中途宕机重启后，未提交事务的消息会被 kafka 重新投递
 * 2. 解决重复消费：重新投递的消息到达时，先查 consumer_offset 表做幂等预检查，位移已存在直接跳过。
 *    注意防重不依赖业务表唯一键：正确系统里 uk_order_no 触发率恒为 0，一旦触发即说明方案有 bug
 *
 * 消息体格式：订单号|订单内容，如 ORDER-0001|商品-1
 * 订单号是确定性业务唯一号（消费前就存在于消息体中，同一消息重投多少次解析结果相同），
 * 落库为业务表 uk_order_no 唯一键
 *
 * 测试步骤：
 * 1. 先运行 ProducerTestOffsetByMysqlTransaction 发送 10 条消息
 * 2. 运行本类开始消费，中途直接 kill 掉进程（模拟宕机）
 * 3. 重新运行本类：能看到已消费过的 offset 被跳过（幂等），未消费的消息继续消费
 * 4. 消费结束后查看 mysql：order_message 无重复数据、无遗漏数据，printConsumerOffsets 打印消费进度
 *
 * @author lingwh
 * @date 2026/12/23 17:31
 */
public class ConsumerOffsetByMysqlTransaction {

    public static void main(String[] args) throws SQLException {

        // 1.创建消费者的配置对象
        Properties properties = new Properties();

        // 2.给消费者配置对象添加参数
        properties.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, "hadoop21:9092");

        // 配置序列化 必须
        properties.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        // 配置消费者组 必须
        properties.put(ConsumerConfig.GROUP_ID_CONFIG, "group-mysql-transaction");

        // 关闭自动提交 offset：位移改由 mysql 事务管理，kafka 原生 commit* 全程不再使用
        properties.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        // 创建消费者对象
        KafkaConsumer<String, String> kafkaConsumer = new KafkaConsumer<String, String>(properties);

        // 注册主题
        ArrayList<String> topics = new ArrayList<>();
        topics.add("test-mysql-transaction");
        kafkaConsumer.subscribe(topics);

        // mysql 位移存储器：位移表管消费进度和幂等，业务表模拟业务落库（两张表方案）
        MysqlTransactionOffsetStore offsetStore = new MysqlTransactionOffsetStore();

        try {
            // 拉取数据并处理
            while (true) {
                // 设置1s中消费一批数据
                ConsumerRecords<String, String> consumerRecords = kafkaConsumer.poll(Duration.ofMillis(100));

                // 逐条处理：每条消息一个 mysql 事务（业务入库 + 位移提交）
                for (ConsumerRecord<String, String> consumerRecord : consumerRecords) {
                    // 解析消息体：订单号|订单内容
                    String value = consumerRecord.value();
                    String[] parts = value.split("\\|", 2);
                    if (parts.length != 2) {
                        System.err.println("消息体格式不合法(应为 订单号|订单内容), 跳过: " + value);
                        continue;
                    }
                    String orderNo = parts[0];
                    String content = parts[1];

                    try {
                        boolean consumed = offsetStore.consumeMessage(
                                consumerRecord.topic(),
                                consumerRecord.partition(),
                                consumerRecord.offset(),
                                orderNo,
                                content
                        );
                        if (consumed) {
                            System.out.println("消费成功: partition=" + consumerRecord.partition()
                                    + ", offset=" + consumerRecord.offset()
                                    + ", orderNo=" + orderNo
                                    + ", content=" + content);
                        } else {
                            // 重复消费被位移预检查拦截：位移已存在，直接跳过
                            System.out.println("重复消费, 幂等跳过: partition=" + consumerRecord.partition()
                                    + ", offset=" + consumerRecord.offset()
                                    + ", orderNo=" + orderNo);
                        }
                    } catch (Exception e) {
                        // 单条处理失败：mysql 事务已回滚，位移未提交，下轮 poll 会重新消费本条（解决漏消费）
                        System.out.println("消费失败, 事务已回滚, 等待重新消费: partition=" + consumerRecord.partition()
                                + ", offset=" + consumerRecord.offset());
                        e.printStackTrace();
                    }
                }
            }
        } finally {
            offsetStore.printConsumerOffsets();
            offsetStore.close();
            kafkaConsumer.close();
        }
    }
}

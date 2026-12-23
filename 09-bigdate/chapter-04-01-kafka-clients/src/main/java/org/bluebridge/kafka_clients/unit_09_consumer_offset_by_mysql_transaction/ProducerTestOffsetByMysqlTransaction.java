package org.bluebridge.kafka_clients.unit_09_consumer_offset_by_mysql_transaction;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;

import java.util.Properties;

/**
 * 生产者（配合测试 mysql 事务介质的消费者）
 *
 * 发送 10 条模拟订单消息到 test-mysql-transaction 主题
 *
 * 消息体格式：订单号|订单内容，如 ORDER-0001|商品-1
 * 订单号是确定性业务唯一号（同一消息重投多少次解析结果相同），消费方用它落库为业务表的唯一键
 *
 * @author lingwh
 * @date 2026/12/23 17:31
 */
public class ProducerTestOffsetByMysqlTransaction {

    public static void main(String[] args) {

        // 1.创建 kafka 生产者的配置对象
        Properties properties = new Properties();

        // 2.给 kafka 配置对象添加配置信息：bootstrap.servers
        properties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, "hadoop21:9092");

        // key,value 序列化（必须）：key.serializer，value.serializer
        properties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        properties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());

        // 3.创建 kafka 生产者对象
        KafkaProducer<String, String> kafkaProducer = new KafkaProducer<String, String>(properties);

        // 4.调用 send 方法,发送 10 条模拟订单消息（消息体格式：订单号|订单内容）
        for (int i = 0; i < 10; i++) {
            String orderNo = String.format("ORDER-%04d", i);
            kafkaProducer.send(new ProducerRecord<>("test-mysql-transaction", orderNo + "|商品-" + i));
        }

        // 5.关闭资源
        kafkaProducer.close();
    }
}

package org.bluebridge.sendapi;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * 普通异步发送接口
 *
 * 对应原生 API 写法：
 * kafkaProducer.send(new ProducerRecord<>("hello", "asynchronous send " + i));
 * 即只调用 send 不传回调，也不调用 get() 等待结果，只关心发送动作本身，不关心发送结果
 *
 * SpringBoot 版使用 KafkaTemplate 发送，send() 默认就是异步发送：
 * 1. 消息先写入发送缓冲区（RecordAccumulator），由 Sender 线程异步批量发送到 broker
 * 2. send() 立即返回一个 Future，不阻塞当前线程
 * 3. 与同步发送（调用 get() 等待结果）、带回调的异步发送（注册 Callback）的区别：
 *    本方式既不等待也不回调，发送失败也不会感知，适合对可靠性要求不高的场景（如日志采集）
 *
 * @author lingwh
 * @date 2026/12/9 18:12
 */
@Component
public class AsyncSendProducer {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    /**
     * 普通异步发送：循环发送 5 条消息，不传回调、不调用 get()，不关心发送结果
     */
    public void sendNormalAsync() {
        for (int i = 0; i < 5; i++) {
            // send() 立即返回，不阻塞当前线程；消息实际由 Sender 线程异步发送到 broker
            kafkaTemplate.send("hello", "asynchronous send " + i);
        }
    }
}

package org.bluebridge.sendapi;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.util.concurrent.ListenableFuture;

import java.util.concurrent.ExecutionException;

/**
 * 同步发送接口
 *
 * 对应原生 API 写法：
 * kafkaProducer.send(new ProducerRecord<>("hello", "synchronous send " + i)).get();
 * 即在 send() 返回的 Future 上调用 get()，阻塞等待发送结果后再发下一条
 *
 * SpringBoot 版使用 KafkaTemplate 发送，在返回的 ListenableFuture 上调用 get()：
 * 1. get() 会阻塞当前线程，直到 Producer 收到 broker 的 ack（或超时/失败）才返回 SendResult
 * 2. 从 SendResult 的 RecordMetadata 中可以拿到主题、分区、offset 等发送结果
 * 3. 三种发送方式的区别：
 *    - 同步发送：get() 阻塞等待，逐条确认，吞吐最低但可靠性最高，适合对顺序/可靠性要求严格的场景
 *    - 普通异步发送：不等待不回调，吞吐最高，失败无感知
 *    - 带回调的异步发送：不等待但注册回调，异步感知结果，吞吐与可靠性的折中
 *
 * @author lingwh
 * @date 2026/12/9 18:14
 */
@Component
public class SyncSendProducer {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    /**
     * 同步发送：循环发送 10 条消息，每条调用 get() 阻塞等待发送结果后再发下一条
     *
     * @throws InterruptedException 等待过程中线程被中断
     * @throws ExecutionException   发送过程中出现异常
     */
    public void sendSync() throws ExecutionException, InterruptedException {
        for (int i = 0; i < 10; i++) {
            // get() 阻塞等待，直到 Producer 收到 broker 的 ack 才返回结果，然后才发下一条
            ListenableFuture<SendResult<String, String>> future =
                    kafkaTemplate.send("hello", "synchronous send " + i);
            SendResult<String, String> result = future.get();
            System.out.println("发送完成：主题：" + result.getRecordMetadata().topic() + "->"
                    + "分区：" + result.getRecordMetadata().partition() + "->"
                    + "offset：" + result.getRecordMetadata().offset());
        }
    }
}

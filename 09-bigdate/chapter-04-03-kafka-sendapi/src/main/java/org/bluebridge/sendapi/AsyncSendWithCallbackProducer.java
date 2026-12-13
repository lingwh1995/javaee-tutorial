package org.bluebridge.sendapi;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.util.concurrent.ListenableFuture;
import org.springframework.util.concurrent.ListenableFutureCallback;

/**
 * 带有回调的异步发送接口
 *
 * 对应原生 API 写法：
 * kafkaProducer.send(new ProducerRecord<>("hello", "asynchronous send with callback " + i), new Callback() {
 *     @Override
 *     public void onCompletion(RecordMetadata metadata, Exception exception) {
 *         if (exception == null) {
 *             System.out.println("主题：" + metadata.topic() + "->" + "分区：" + metadata.partition());
 *         } else {
 *             exception.printStackTrace();
 *         }
 *     }
 * });
 *
 * SpringBoot 版使用 KafkaTemplate 发送，send() 返回 ListenableFuture，通过 addCallback 注册回调：
 * 1. 回调在 Producer 收到 broker 的 ack 时异步调用，不会阻塞发送线程
 * 2. 成功回调拿到 SendResult（含 RecordMetadata：主题、分区、offset 等）
 * 3. 失败回调拿到异常，可以感知发送失败，比普通异步发送可靠
 *
 * @author lingwh
 * @date 2026/12/9 18:12
 */
@Component
public class AsyncSendWithCallbackProducer {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    /**
     * 带回调的异步发送：循环发送 5 条消息，回调中处理发送成功/失败的结果
     */
    public void sendAsyncWithCallback() {
        for (int i = 0; i < 5; i++) {
            // send() 立即返回 ListenableFuture，不阻塞当前线程
            ListenableFuture<SendResult<String, String>> future =
                    kafkaTemplate.send("hello", "asynchronous send with callback " + i);

            // 添加回调：该方法在 Producer 收到 ack 时调用，为异步调用
            future.addCallback(new ListenableFutureCallback<SendResult<String, String>>() {

                /**
                 * 发送失败时调用
                 */
                @Override
                public void onFailure(Throwable ex) {
                    // 出现异常打印
                    ex.printStackTrace();
                }

                /**
                 * 发送成功时调用
                 */
                @Override
                public void onSuccess(SendResult<String, String> result) {
                    // 没有异常，输出信息到控制台
                    System.out.println("主题：" + result.getRecordMetadata().topic() + "->"
                            + "分区：" + result.getRecordMetadata().partition() + "->"
                            + "offset：" + result.getRecordMetadata().offset());
                }
            });
        }
    }
}

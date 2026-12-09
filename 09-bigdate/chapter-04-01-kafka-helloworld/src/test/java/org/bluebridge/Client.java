package org.bluebridge;

import org.bluebridge.producer.MessageProducer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

@RunWith(SpringRunner.class)
@SpringBootTest
public class Client {

    @Autowired
    private MessageProducer messageProducer;

    /**
     * 测试生产者
     *      使用 String 封装消息
     */
    @Test
    public void testProduceByString() {
        messageProducer.produceByString();
    }

    /**
     * 测试生产者
     *      使用 Message 对象封装消息
     */
    @Test
    public void testProduceByMessage() {
        messageProducer.produceByMessage();
    }

    /**
     * 测试生产者
     *      使用 ProducerRecord 封装消息
     */
    @Test
    public void testProduceByProducerRecord() {
        messageProducer.produceByProducerRecord();
    }

    /**
     * 测试生产者
     *      使用 send 方法参数封装消息
     */
    @Test
    public void testProduceBySendFunctionParams() {
        messageProducer.produceBySendFunctionParams();
    }

    /**
     * 测试生产者
     *      使用 sendDefault 方法封装消息
     */
    @Test
    public void testProduceBySendDefaultFunction() {
        messageProducer.produceBysSendDefaultFunction();
    }
}

package org.bluebridge;

import org.bluebridge.sendapi.AsyncSendProducer;
import org.bluebridge.sendapi.AsyncSendWithCallbackProducer;
import org.bluebridge.sendapi.SyncSendProducer;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

/**
 * 测试 kafka 生产者三种发送 API
 *
 * @author lingwh
 * @date 2025/8/20 14:22
 */
@RunWith(SpringRunner.class)
@SpringBootTest
public class Client {

    @Autowired
    private AsyncSendProducer asyncSendProducer;

    @Autowired
    private AsyncSendWithCallbackProducer asyncSendWithCallbackProducer;

    @Autowired
    private SyncSendProducer syncSendProducer;

    /**
     * 测试普通异步发送接口
     *      只调用 send()，不传回调、不调用 get()，不关心发送结果，吞吐最高，失败无感知
     */
    @Test
    public void testSendNormalAsync() {
        asyncSendProducer.sendNormalAsync();
    }

    /**
     * 测试带有回调的异步发送接口
     *      注册回调，在 Producer 收到 ack 时异步输出发送结果，不阻塞发送线程，可感知失败
     */
    @Test
    public void testSendAsyncWithCallback() throws InterruptedException {
        asyncSendWithCallbackProducer.sendAsyncWithCallback();
        // 回调是异步执行的，等待一下让回调有机会执行完，否则测试线程提前结束看不到回调输出
        Thread.sleep(3000);
    }

    /**
     * 测试同步发送接口
     *      send() 后调用 get() 阻塞等待发送结果，逐条确认，可靠性最高但吞吐最低
     */
    @Test
    public void testSendSync() throws Exception {
        syncSendProducer.sendSync();
    }
}

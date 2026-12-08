package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator;

import io.netty.bootstrap.Bootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import lombok.extern.slf4j.Slf4j;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec.HexMessageEncoder;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec.MeterFrame;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.util.MessageConfigLoader;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.util.SimulatorConfig;

import java.util.concurrent.TimeUnit;

/**
 * 简单燃气表水表上报模拟器客户端（全部配置从 message.yml 读取）
 *
 * message.yml 中的配置项：
 * 1. simulator.default：指定要模拟的厂商和消息组，如 default: 'chinagas_zr-106-wl-b-03:message-1:'
 * 2. simulator.project.<厂商>.host / port：服务端地址和端口，缺失时使用默认值 127.0.0.1:8080
 * 3. simulator.project.<厂商>.<消息组>.content：要发送的报文列表，
 *    其中 hex 为报文内容，desc 为描述，delay 为本帧发送完成后延迟多少毫秒再发送下一帧
 *
 * 配置加载逻辑见 util.MessageConfigLoader
 *
 * @author lingwh
 * @date 2025/9/23 11:58
 */
@Slf4j
public class NettyHexMessageClient {

    public static void main(String[] args) throws Exception {
        // 加载 message.yml 中的全部配置（厂商、消息组、host、port、报文列表）
        SimulatorConfig config = MessageConfigLoader.loadSimulatorConfig();

        Channel channel = new Bootstrap()
            .group(new NioEventLoopGroup())
            .channel(NioSocketChannel.class)
            .handler(new ChannelInitializer<NioSocketChannel>() {
                @Override
                protected void initChannel(NioSocketChannel ch) {
                    ChannelPipeline pipeline = ch.pipeline();
                    // 出站方向：先经过 LoggingHandler 再经过编码器（出站是从尾到头），日志看到的是编码后的字节
                    pipeline.addLast(new LoggingHandler(LogLevel.DEBUG));
                    pipeline.addLast(new HexMessageEncoder());
                }
            })
            // host/port 来自 yml 中厂商配置（缺失时 MessageConfigLoader 已回退为默认值）
            .connect(config.getHost(), config.getPort())
            .sync()
            .channel();

        // delay 语义：本帧报文发送完成后，延迟 delay 毫秒再发送下一帧，所以按累计延迟逐帧调度
        int total = config.getFrames().size();
        long cumulativeDelay = 0;
        for (int i = 0; i < total; i++) {
            MeterFrame frame = config.getFrames().get(i);
            final int index = i;
            channel.eventLoop().schedule(() ->
                channel.writeAndFlush(frame.getHex())
                    .addListener(future -> log.info("发送结果: {}, 帧[{}] {}, hex: {}",
                            future.isSuccess(), index, frame.getDesc(), frame.getHex())),
                cumulativeDelay, TimeUnit.MILLISECONDS);
            cumulativeDelay += frame.getDelay();
        }
        log.info("执行链路 - 全部 {} 条报文已调度完成, 预计总耗时 {}ms", total, cumulativeDelay);
    }
}

package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import lombok.extern.slf4j.Slf4j;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec.HexMessageDecoder;

/**
 * 独立编解码器版本的 hex 报文服务端
 *
 * 与 unit_01（不使用编解码器）的区别：
 * 1. unit_01：业务 handler 直接接收 ByteBuf，手动 hexDump 打印
 * 2. unit_02：pipeline 中加入独立的 HexMessageDecoder，业务 handler 直接接收 hex 字符串
 *
 * 入站流程：socket
 *   -> LoggingHandler（打印原始字节 dump）
 *   -> HexMessageDecoder（二进制 ByteBuf => hex 字符串）
 *   -> SimpleChannelInboundHandler<String>（业务处理）
 *
 * @author lingwh
 * @date 2025/9/23 11:58
 */
@Slf4j
public class NettyHexMessageServer {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 8080;

    public static void main(String[] args) throws InterruptedException {
        new ServerBootstrap()
            .group(new NioEventLoopGroup())
            .channel(NioServerSocketChannel.class)
            .childHandler(new ChannelInitializer<NioSocketChannel>() {
                @Override
                protected void initChannel(NioSocketChannel ch) {
                    ChannelPipeline pipeline = ch.pipeline();
                    pipeline.addLast(new LoggingHandler(LogLevel.DEBUG));
                    // 入站方向：先解码，再走业务 handler
                    pipeline.addLast(new HexMessageDecoder());
                    pipeline.addLast(new SimpleChannelInboundHandler<String>() {
                        @Override
                        protected void channelRead0(ChannelHandlerContext ctx, String hexMessage) {
                            // 此时收到的是解码后的 hex 字符串，直接就是报文内容
                            log.info("收到报文(HEX): {}", hexMessage);
                        }
                    });
                }
            })
            .bind(HOST, PORT)
            .sync(); // 保证端口绑定完成后再继续
    }
}

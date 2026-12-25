package org.bluebridge.netty;

import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.bytes.ByteArrayDecoder;
import io.netty.handler.logging.LogLevel;
import io.netty.handler.logging.LoggingHandler;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

/**
 * Netty 通道初始化器：为每个新连接的 pipeline 装配编解码器和业务 handler
 *
 * SpringBoot 整合的关键点：
 * 1. 本类是 @Component，由 Spring 容器创建，TcpNettyServer 通过 @Resource 注入使用
 * 2. 它内部的 TcpDataHandler 也是注入的 Spring Bean —— 因此业务 handler 里可以
 *    自由使用 @Value 读配置、@Resource 注入 Service 等 Spring 能力，
 *    这是"纯 Netty"做不到的（纯 Netty 的 handler 是 main 里 new 出来的，不在容器中）
 *
 * 注意：ChannelInitializer 每个新连接都会回调一次 initChannel()，但它本身只负责
 * 往 pipeline 添加 handler，不保存连接状态，所以不需要 @Sharable
 *
 * pipeline 装配结果（日志排障时按此顺序阅读）：
 * LoggingHandler（hex dump） → ByteArrayDecoder（ByteBuf => byte[]） → TcpDataHandler（业务）
 * LoggingHandler 放在最前，能同时看到解码前的原始字节和解码后回写的应答字节
 *
 * @author lingwh
 * @date 2026/12/25 17:43
 */
@Component
public class TcpChannelInitializer extends ChannelInitializer<SocketChannel> {

    /**
     * 业务处理器（Spring Bean，标注了 @Sharable，可被所有连接共享）
     */
    @Resource
    private TcpDataHandler tcpDataHandler;

    @Override
    protected void initChannel(SocketChannel ch) {
        ChannelPipeline pipeline = ch.pipeline();
        // Netty 自带日志 handler：打印连接建立/断开、读写事件及报文 hex dump（出站入站都会记录）
        pipeline.addLast(new LoggingHandler(LogLevel.DEBUG));
        // 把 ByteBuf 解码成 byte[] 方便业务使用（下一个 handler 收到的就是 byte[]）
        pipeline.addLast(new ByteArrayDecoder());
        // 业务处理
        pipeline.addLast(tcpDataHandler);
    }
}

package org.bluebridge.netty;

import cn.hutool.core.util.HexUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * TCP 数据业务处理器（Spring Bean 版）
 *
 * 收到设备推送的原始报文后，打印 hex 并回写一条应答（演示业务位置，真实项目在这里调 Service）
 *
 * SpringBoot 整合的关键点：
 * 1. @Component：handler 由 Spring 容器创建，可以用 @Value 读配置（如 appId），
 *    也可以 @Resource 注入任何业务 Service —— 业务逻辑不再和 Netty 代码耦合
 * 2. @ChannelHandler.Sharable：标注本 handler 无状态、可被该服务端的【所有连接】共享，
 *    必须加！否则 Netty 拒绝把同一个 handler 实例添加到多个 pipeline（NotSharableException）
 * 3. SimpleChannelInboundHandler<byte[]>：泛型匹配 ByteArrayDecoder 的输出 byte[]，
 *    且 channelRead0 结束后框架自动释放消息，无需手动管 ByteBuf 引用计数
 *
 * @author lingwh
 * @date 2026/12/25 17:43
 */
@Slf4j
@Component
@ChannelHandler.Sharable
public class TcpDataHandler extends SimpleChannelInboundHandler<byte[]> {

    /**
     * 应用标识（演示 handler 中使用 @Value 读 application.yml 配置）
     */
    @Value("${spring.application.name}")
    private String appId;

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, byte[] msg) {
        // 二进制报文用 hex 字符串展示（参考 chapter-02-01 的 hex 报文系列 demo）
        String hex = HexUtil.encodeHexStr(msg);
        String remoteAddress = ctx.channel().remoteAddress() != null
                ? ctx.channel().remoteAddress().toString()
                : "";
        log.info("TCP[{}] 收到设备数据：{}", remoteAddress, hex);

        // 回写一条应答（演示出站：直接发 ByteBuf，无需编码器）
        String response = "server[" + appId + "] received " + msg.length + " bytes";
        ctx.writeAndFlush(Unpooled.wrappedBuffer(response.getBytes(StandardCharsets.UTF_8)));
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        log.info("TCP 客户端连接：{}", ctx.channel().remoteAddress());
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        log.info("TCP 客户端断开：{}", ctx.channel().remoteAddress());
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("TCP 通道异常", cause);
        ctx.close();
    }
}

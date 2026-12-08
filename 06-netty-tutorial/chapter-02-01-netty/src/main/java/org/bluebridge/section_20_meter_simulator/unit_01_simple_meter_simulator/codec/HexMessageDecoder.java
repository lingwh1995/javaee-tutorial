package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * 独立的 hex 解码器：把二进制 ByteBuf 转成 hex 字符串
 *
 * 入站方向：ByteBuf(二进制报文) ----解码----> String(hex)
 *
 * 继承 MessageToMessageDecoder<ByteBuf> 的含义：
 * 1. 泛型指定要解码的消息类型为 ByteBuf，只处理入站的 ByteBuf 消息，其它类型直接放行
 * 2. decode() 的 out 参数是解码结果列表，往里 add 什么，下一个 handler 就收到什么
 * 3. 入站的 ByteBuf 由 Netty 自动释放，无需手动 release
 *
 * 说明：本示例假设"一次读取 = 一个完整报文"（客户端每条报文间隔 500ms），
 * 真实场景需要在解码器前再加帧解码器（如 LengthFieldBasedFrameDecoder）解决粘包/半包
 *
 * @author lingwh
 * @date 2025/12/14 10:30
 */
@Slf4j
public class HexMessageDecoder extends MessageToMessageDecoder<ByteBuf> {

    @Override
    protected void decode(ChannelHandlerContext ctx, ByteBuf buf, List<Object> out) {
        // 转成 hex 字符串传给下一个 handler，同时打印可读的调试信息
        String hex = ByteBufUtil.hexDump(buf);
        log.info("解码器处理完成: 二进制字节({}字节) => hex字符串({}字符)", buf.readableBytes(), hex.length());
        out.add(hex);
    }
}

package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec;

import cn.hutool.core.util.HexUtil;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToByteEncoder;
import lombok.extern.slf4j.Slf4j;

/**
 * 独立的 hex 编码器：把 hex 字符串解码成二进制 ByteBuf
 *
 * 出站方向：String(hex) ----编码----> ByteBuf(二进制报文)
 *
 * 继承 MessageToByteEncoder<String> 的含义：
 * 1. 泛型指定要编码的消息类型为 String，只处理出站的 String 消息，其它类型直接放行
 * 2. encode() 的 out 参数是 Netty 自动分配的 ByteBuf，把编码后的字节写入即可，无需手动释放
 *
 * @author lingwh
 * @date 2025/12/14 10:30
 */
@Slf4j
public class HexMessageEncoder extends MessageToByteEncoder<String> {

    @Override
    protected void encode(ChannelHandlerContext ctx, String hexMessage, ByteBuf out) {
        byte[] bytes = HexUtil.decodeHex(hexMessage);
        out.writeBytes(bytes);
        log.info("编码器处理完成: hex字符串({}字符) => 二进制字节({}字节)", hexMessage.length(), bytes.length);
    }
}

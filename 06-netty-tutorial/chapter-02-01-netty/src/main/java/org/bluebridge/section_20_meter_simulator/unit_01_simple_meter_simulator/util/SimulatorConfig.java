package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.util;

import lombok.Data;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec.MeterFrame;

import java.util.List;

/**
 * 模拟器配置（由 MessageConfigLoader 从 message.yml 解析而来）
 *
 * @author lingwh
 * @date 2025/12/14 13:40
 */
@Data
public class SimulatorConfig {

    /** 模拟的协议厂商，如 chinagas_zr-106-wl-b-03 */
    private String vendor;

    /** 模拟的消息组，如 message-1 */
    private String messageGroup;

    /** 服务端地址 */
    private String host;

    /** 服务端端口 */
    private int port;

    /** 要按序发送的报文列表 */
    private List<MeterFrame> frames;
}

package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec;

import lombok.Data;

/**
 * message.yml 中 content 列表里的单帧报文配置
 *
 * 使用 snakeyaml 把 yml 解析成 Map 后，再由 hutool 的 BeanUtil 映射成本类实例，
 * 业务代码直接操作强类型对象，避免到处强转 Map
 *
 * @author lingwh
 * @date 2025/12/14 11:20
 */
@Data
public class MeterFrame {

    /** 要发送的 hex 报文 */
    private String hex;

    /** 报文描述，如：注册帧、1001上行第一帧 */
    private String desc;

    /** 本帧发送完成后延迟多少毫秒再发送下一帧 */
    private int delay = 500;
}

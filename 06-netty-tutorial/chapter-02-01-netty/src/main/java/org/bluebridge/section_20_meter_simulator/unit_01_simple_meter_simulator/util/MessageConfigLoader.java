package org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.util;

import cn.hutool.core.bean.BeanUtil;
import lombok.extern.slf4j.Slf4j;
import org.bluebridge.section_20_meter_simulator.unit_01_simple_meter_simulator.codec.MeterFrame;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 模拟器配置加载工具
 *
 * 从 message.yml 中加载模拟器运行所需的全部配置，包含：
 * 1. simulator.default 配置：指定要模拟的厂商和消息组，格式 '厂商:消息组:'
 * 2. simulator.project.<厂商>.host / port：服务端地址和端口，缺失时使用默认值
 * 3. simulator.project.<厂商>.<消息组>.content：要按序发送的报文列表
 *
 * yml 解析方式（纯库解析，无手写解析逻辑）：
 * 1. snakeyaml 把 message.yml 解析成嵌套 Map
 * 2. hutool 的 BeanUtil 把 content 列表中的每一项映射成强类型的 MeterFrame 对象
 *
 * @author lingwh
 * @date 2025/12/14 13:40
 */
@Slf4j
public class MessageConfigLoader {

    /** 服务端地址默认值（yml 中未配置或配置不合法时使用） */
    public static final String DEFAULT_HOST = "127.0.0.1";

    /** 服务端端口默认值（yml 中未配置或配置不合法时使用） */
    public static final int DEFAULT_PORT = 8080;

    /** message.yml 相对模块根目录的路径 */
    private static final String MESSAGE_YML =
            "src/main/java/org/bluebridge/section_20_meter_simulator/unit_01_simple_meter_simulator/message.yml";

    /** 仓库根目录到模块根目录的相对路径（工作目录是仓库根目录时使用） */
    private static final String MODULE_DIR = "06-netty-tutorial/chapter-02-01-netty";

    private MessageConfigLoader() {
    }

    /**
     * 加载模拟器配置
     *
     * @return 模拟器配置（厂商、消息组、host、port、报文列表）
     */
    @SuppressWarnings("unchecked")
    public static SimulatorConfig loadSimulatorConfig() throws IOException {
        Path path = locateMessageYml();
        try (InputStream in = Files.newInputStream(path)) {
            // 1. snakeyaml：把整个 yml 解析成嵌套 Map
            Map<String, Object> root = new Yaml().load(in);

            // 2. 读取 simulator 层级下的 default 配置，格式 '厂商:消息组:'，容忍末尾多余的冒号
            Map<String, Object> simulator = (Map<String, Object>) root.get("simulator");
            if (simulator == null) {
                throw new IOException("message.yml 中缺少 simulator 配置块");
            }
            String defaultConf = String.valueOf(simulator.get("default"));
            if (defaultConf == null || "null".equals(defaultConf)) {
                throw new IOException("message.yml 中缺少 simulator.default 配置, 示例: default: 'chinagas_zr-106-wl-b-03:message-1'");
            }
            List<String> keys = Arrays.stream(defaultConf.split(":"))
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toList());
            if (keys.size() < 2) {
                throw new IOException("simulator.default 配置格式不正确: " + defaultConf
                        + ", 示例: default: 'chinagas_zr-106-wl-b-03:message-1'");
            }
            String vendor = keys.get(0);
            String messageGroup = keys.get(1);

            // 3. 按 default 解析出的 key 逐层定位厂商配置：simulator.project.<厂商>
            Map<String, Object> project = (Map<String, Object>) simulator.get("project");
            if (project == null) {
                throw new IOException("message.yml 中缺少 simulator.project 配置块");
            }
            Map<String, Object> vendorConfig = (Map<String, Object>) project.get(vendor);
            if (vendorConfig == null) {
                throw new IOException("simulator.project 下不存在厂商配置: " + vendor + ", 可用厂商: " + project.keySet());
            }

            // 4. 读取厂商下的 host/port，缺失或格式不合法时使用默认值
            String host = resolveHost(vendorConfig);
            int port = resolvePort(vendorConfig);

            // 5. 定位消息组下的报文列表：simulator.project.<厂商>.<消息组>.content
            Map<String, Object> groupConfig = (Map<String, Object>) vendorConfig.get(messageGroup);
            if (groupConfig == null) {
                throw new IOException(vendor + " 下不存在消息组: " + messageGroup
                        + ", 可用消息组: " + vendorConfig.keySet());
            }
            List<Map<String, Object>> content = (List<Map<String, Object>>) groupConfig.get("content");
            if (content == null || content.isEmpty()) {
                throw new IOException(messageGroup + ".content 中没有配置任何报文");
            }

            // 6. hutool BeanUtil：把每个 Map 映射成强类型的 MeterFrame
            List<MeterFrame> frames = new ArrayList<>();
            for (Map<String, Object> item : content) {
                frames.add(BeanUtil.toBean(item, MeterFrame.class));
            }

            log.info("执行链路 - 按 simulator.default 配置模拟, 厂商: {}, 消息组: {}, host: {}, port: {}, 报文数: {}",
                    vendor, messageGroup, host, port, frames.size());
            SimulatorConfig config = new SimulatorConfig();
            config.setVendor(vendor);
            config.setMessageGroup(messageGroup);
            config.setHost(host);
            config.setPort(port);
            config.setFrames(frames);
            return config;
        }
    }

    /**
     * 解析厂商配置下的 host，缺失或格式不合法时使用默认值
     */
    private static String resolveHost(Map<String, Object> vendorConfig) {
        Object host = vendorConfig.get("host");
        if (host instanceof String && !((String) host).trim().isEmpty()) {
            return (String) host;
        }
        log.warn("执行链路 - yml 中未配置合法的 host, 使用默认值: {}", DEFAULT_HOST);
        return DEFAULT_HOST;
    }

    /**
     * 解析厂商配置下的 port，缺失或格式不合法时使用默认值
     */
    private static int resolvePort(Map<String, Object> vendorConfig) {
        Object port = vendorConfig.get("port");
        if (port instanceof Number && ((Number) port).intValue() > 0 && ((Number) port).intValue() <= 65535) {
            return ((Number) port).intValue();
        }
        log.warn("执行链路 - yml 中未配置合法的 port, 使用默认值: {}", DEFAULT_PORT);
        return DEFAULT_PORT;
    }

    /**
     * 定位 message.yml 文件，依次尝试多个候选位置，兼容不同的运行工作目录：
     * 1. IDEA 默认工作目录 = 模块根目录（chapter-02-01-netty）
     * 2. 工作目录 = 仓库根目录（javaee-tutorial）
     * 3. 基于 class 输出目录(target/classes)向上推导出模块根目录
     *
     * @return message.yml 的绝对路径
     */
    private static Path locateMessageYml() throws IOException {
        List<Path> candidates = new ArrayList<>();
        // 候选1：当前工作目录直接拼接（IDEA 默认工作目录 = 模块根目录）
        candidates.add(Paths.get(MESSAGE_YML));
        // 候选2：当前工作目录是仓库根目录
        candidates.add(Paths.get(MODULE_DIR, MESSAGE_YML));
        // 候选3：基于 class 输出目录向上推导模块根目录（target/classes -> 模块根目录）
        try {
            Path classDir = Paths.get(MessageConfigLoader.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (classDir.getParent() != null && classDir.getParent().getParent() != null) {
                candidates.add(classDir.getParent().getParent().resolve(MESSAGE_YML));
            }
        } catch (Exception ignore) {
            // class 位置不可用时跳过该候选
        }
        for (Path candidate : candidates) {
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        throw new IOException("message.yml 不存在, 已尝试以下位置: " + candidates);
    }
}

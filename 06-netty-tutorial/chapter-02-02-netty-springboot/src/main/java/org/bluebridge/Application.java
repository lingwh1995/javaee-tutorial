package org.bluebridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Netty 与 SpringBoot 整合 启动类
 *
 * SpringBoot 容器启动时，TcpNettyServer 的 @PostConstruct 方法会随 Bean 初始化自动执行，
 * 从而完成 Netty 服务端的启动 —— 即 "Netty 随 Spring 容器一起启动、一起销毁"
 *
 * 与 chapter-02-01-netty（纯 Netty，main 方法手动启动）的区别：
 * 1. 启动方式：main 手动 new Bootstrap → Spring 容器托管，@PostConstruct/@PreDestroy 管理生命周期
 * 2. 依赖注入：handler 通过 @Component + @Resource 注入，可自由使用 @Value 配置、注入业务 Service
 * 3. 配置管理：端口等参数来自 application.yml，而非硬编码
 *
 * @author lingwh
 * @date 2026/12/25 17:43
 */
@SpringBootApplication
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}

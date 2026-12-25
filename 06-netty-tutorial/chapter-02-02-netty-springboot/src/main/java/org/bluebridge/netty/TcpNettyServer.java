package org.bluebridge.netty;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * Netty TCP 服务端启动类（SpringBoot 托管版本）
 *
 * 与纯 Netty 版（chapter-02-01-netty 的 main 方法启动）的区别：
 * 1. 生命周期由 Spring 容器管理：@PostConstruct 启动、@PreDestroy 销毁，Netty 随容器一起启停
 * 2. 端口来自 application.yml（@Value("${tcp.port:8888}")，冒号后为缺省值）
 * 3. childHandler 注入的是 Spring Bean（TcpChannelInitializer），其内部又能继续注入业务 Bean
 *
 * 生命周期管理的两个关键点（对照纯 Netty 版的写法）：
 * 1. bind().sync()：同步等待端口绑定完成，失败（如端口被占用）在启动阶段立刻抛出并打告警，
 *    同时优雅关闭已创建的线程池——不让 Netty 启动失败拖垮整个 Web 应用
 * 2. stop() 中先主动 close 监听通道再 shutdownGracefully：只 closeFuture.sync() 会永久阻塞，
 *    必须主动 close 让端口立即释放
 *
 * @author lingwh
 * @date 2026/12/25 17:43
 */
@Slf4j
@Component
public class TcpNettyServer {

    /**
     * 服务端监听端口，来自 application.yml 的 tcp.port 配置
     */
    @Value("${tcp.port:8888}")
    private int port;

    /**
     * 通道初始化器（Spring Bean），负责为每个新连接装配 pipeline
     */
    @Resource
    private TcpChannelInitializer tcpChannelInitializer;

    private EventLoopGroup bossGroup;
    private EventLoopGroup workerGroup;
    private ChannelFuture serverChannel;

    /**
     * Spring 容器初始化完成本 Bean 后调用，启动 Netty 服务端
     * （等价于纯 Netty 版 main 方法里的启动代码）
     */
    @PostConstruct
    public void start() {
        bossGroup = new NioEventLoopGroup(1);
        workerGroup = new NioEventLoopGroup();
        try {
            ServerBootstrap bootstrap = new ServerBootstrap()
                    .group(bossGroup, workerGroup)
                    .channel(NioServerSocketChannel.class)
                    .option(ChannelOption.SO_BACKLOG, 1024)
                    .childOption(ChannelOption.SO_KEEPALIVE, true)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childHandler(tcpChannelInitializer);

            // sync()：阻塞等待端口绑定完成，失败立刻抛异常（保证"启动成功"日志可信）
            serverChannel = bootstrap.bind(port).sync();
            log.info("TCP 服务端启动成功，端口：{}", port);
        } catch (Exception e) {
            // 端口被占用等异常不影响 Web 应用启动，只打告警日志
            log.error("TCP 服务端启动失败（端口 {} 可能已被占用），Web 应用仍可正常访问。请检查是否有残留进程占用该端口", port, e);
            // 优雅关闭已创建的线程池，避免资源泄漏
            if (bossGroup != null) {
                bossGroup.shutdownGracefully();
            }
            if (workerGroup != null) {
                workerGroup.shutdownGracefully();
            }
            bossGroup = null;
            workerGroup = null;
        }
    }

    /**
     * Spring 容器销毁本 Bean 前调用，关闭 Netty 服务端
     * （等价于纯 Netty 版 finally 块里的 shutdownGracefully）
     */
    @PreDestroy
    public void stop() {
        log.info("TCP 服务端关闭中...");
        if (serverChannel != null && serverChannel.channel() != null) {
            // 主动关闭监听通道，端口立即释放（不能只等 closeFuture，否则会永久阻塞）
            serverChannel.channel().close().syncUninterruptibly();
            serverChannel = null;
        }
        if (bossGroup != null) {
            bossGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
            bossGroup = null;
        }
        if (workerGroup != null) {
            workerGroup.shutdownGracefully(0, 5, TimeUnit.SECONDS).syncUninterruptibly();
            workerGroup = null;
        }
        log.info("TCP 服务端已关闭");
    }
}

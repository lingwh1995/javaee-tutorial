package org.bluebridge.kafka_clients.unit_09_consumer_offset_by_mysql_transaction;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;

/**
 * mysql 位移存储器（两张表方案）：业务表 + 位移表，业务入库和位移提交放进同一个 mysql 事务
 *
 * 两张表的分工：
 * 1. consumer_offset（解决问题的表）：记录每个分区已消费到的最大位移，替代 kafka 原生 commit 的职责，
 *    同时是幂等预检查的依据和消费进度查询的来源
 * 2. order_message（业务表）：order_no + content 是业务字段；msg_ref 一列仅作消费溯源记录
 *    （格式 topic:partition:offset）；
 *    防重判定不依赖业务表——由位移表预检查在逻辑层完成，uk_order_no 唯一索引首先是业务完整性要求
 *    （订单号本来就不许重复），它不参与防重——正确系统里触发率恒为 0，
 *    一旦被触发即说明防重主方案存在 bug（它是方案正确性的断言/探测器，不是防重手段）
 *
 * 解决的两个问题（对比 unit_08 的 kafka 原生提交方式）：
 *
 * 1. 漏消费（消息丢失）
 *    - 原生方案的问题：业务处理完成与 offset 提交是两个动作，存在中间状态：
 *      "offset 已提交、业务没落库"，此时消息就永远丢了
 *    - 本方案：业务 insert 和位移 upsert 在同一个事务里，要么都成功要么都失败，
 *      不存在中间状态；处理失败/宕机时事务回滚，重启后 kafka 重新投递、重新处理（解决漏消费）
 *
 * 2. 重复消费
 *    - 原生方案的问题：at-least-once 语义下，宕机/提交失败必然导致部分消息被重新消费，业务侧重复入库
 *    - 本方案：重新消费时先查 consumer_offset 表做幂等预检查，位移已存在直接跳过（解决重复消费）
 *
 * 消息身份说明：消息体自带确定性业务唯一号 order_no（如 ORDER-0001，同一消息重投多少次解析结果相同），
 * 它落库为业务表的 uk_order_no 唯一键——生产中这就是"订单号/消息ID"等业务标识；
 * msg_ref 列在业务表中只作溯源记录（记录业务数据来自哪条消息），
 * 没有唯一约束、不参与防重判定
 *
 * 建表脚本见同目录 mysql_transaction_init.sql（库表需提前手动创建，代码不做 DDL）
 *
 * 注意：demo 使用单个 jdbc 连接 + DriverManager，生产环境应替换为连接池（druid/hikari）
 *
 * @author lingwh
 * @date 2026/12/23 17:31
 */
public class MysqlTransactionOffsetStore {

    /** 数据库连接地址（按实际环境修改 host/端口/账号密码） */
    private static final String URL = "jdbc:mysql://hadoop21:3306/kafka_offset"
            + "?useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&characterEncoding=utf8";

    /** 数据库账号（按实际环境修改） */
    private static final String USER = "root";

    /** 数据库密码（按实际环境修改） */
    private static final String PASSWORD = "root";

    /** 单连接复用（demo 用法，生产环境请使用连接池） */
    private Connection connection;

    public MysqlTransactionOffsetStore() throws SQLException {
        // 建立长连接（库表需提前按 mysql_transaction_init.sql 手动创建）
        connection = DriverManager.getConnection(URL, USER, PASSWORD);
        // 关闭自动提交：每条消息的处理都由我们手动控制事务边界
        connection.setAutoCommit(false);
        System.out.println("mysql 位移存储器初始化完成（两张表方案）");
    }

    /**
     * 处理一条消息：幂等预检查 + 业务入库 + 位移提交，三步在同一个 mysql 事务中原子完成
     * （"事务提交"是本类的固有职责，方法名只描述业务动作，不再重复体现 commit）
     *
     * @param topic    主题
     * @param partition 分区
     * @param offset   消息位移
     * @param orderNo  消息体中的业务唯一号（订单号）
     * @param content  消息内容（模拟业务数据）
     * @return true = 本次实际处理入库；false = 位移已存在，判定为重复消费，幂等跳过
     */
    public boolean consumeMessage(String topic, int partition, long offset, String orderNo, String content)
            throws SQLException {
        // 连接断了先重连
        ensureConnection();

        try {
            connection.setAutoCommit(false);

            // 1. 幂等预检查：该分区已成功消费的最大 offset >= 当前 offset，说明已消费过，跳过
            if (isAlreadyConsumed(topic, partition, offset)) {
                connection.rollback();
                return false;
            }

            // 2. 业务数据入库（模拟真实业务：消费一条消息 = 落一条订单；
            //    msg_ref 仅作消费溯源记录，防重判定不依赖它）
            insertOrder(topic, partition, offset, orderNo, content);

            // 3. 提交消费位移
            upsertConsumerOffset(topic, partition, offset);

            // 4. 提交事务：业务数据 + 位移 原子生效，这是解决漏消费的关键
            connection.commit();
            return true;
        } catch (SQLIntegrityConstraintViolationException e) {
            // 正常系统这里永远不会被触发：防重已由上面的位移预检查在逻辑层完成，
            // uk_order_no 被触发即说明防重主方案存在 bug（如并发窗口、事务边界被改动），必须告警排查
            connection.rollback();
            System.err.println("[方案bug信号] uk_order_no 被触发, 说明防重主方案存在bug, 请排查: "
                    + "topic=" + topic + ", partition=" + partition + ", offset=" + offset + ", orderNo=" + orderNo);
            return false;
        } catch (Exception e) {
            // 任何异常都回滚：位移和业务数据都不会落库，重启后重新消费（解决漏消费）
            connection.rollback();
            throw (e instanceof SQLException) ? (SQLException) e : new SQLException(e);
        }
    }

    /**
     * 幂等预检查：判断该消息是否已被消费过（consumer_offset 表中该分区的最大 offset >= 当前 offset）
     * （"已消费过" 比 "已处理过" 更准确——主语是消息，判定依据是位移）
     */
    private boolean isAlreadyConsumed(String topic, int partition, long offset) throws SQLException {
        String sql = "SELECT consumer_offset FROM consumer_offset WHERE topic = ? AND partition_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, topic);
            ps.setInt(2, partition);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1) >= offset;
                }
                return false;
            }
        }
    }

    /**
     * 业务订单入库（模拟真实业务：消费一条消息 = 落一条订单；
     * msg_ref 一列仅作消费溯源记录，格式 topic:partition:offset，用 ':' 分隔是因为
     * kafka 主题名合法字符 [a-zA-Z0-9._-] 中不含 ':'，反解析零歧义；
     * 防重由位移表预检查负责，uk_order_no 是业务唯一键兼方案正确性断言）
     */
    private void insertOrder(String topic, int partition, long offset, String orderNo, String content)
            throws SQLException {
        String msgRef = topic + ":" + partition + ":" + offset;
        String sql = "INSERT INTO order_message(msg_ref, order_no, content) VALUES(?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, msgRef);
            ps.setString(2, orderNo);
            ps.setString(3, content);
            ps.executeUpdate();
        }
    }

    /**
     * 提交消费位移（不存在则插入，存在则只允许增大，防止位移回退）
     */
    private void upsertConsumerOffset(String topic, int partition, long offset) throws SQLException {
        String sql = "INSERT INTO consumer_offset(topic, partition_id, consumer_offset) VALUES(?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE consumer_offset = IF(VALUES(consumer_offset) > consumer_offset, "
                + "VALUES(consumer_offset), consumer_offset)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, topic);
            ps.setInt(2, partition);
            ps.setLong(3, offset);
            ps.executeUpdate();
        }
    }

    /**
     * 查询并打印当前已消费进度（直接查 consumer_offset 位移表，供演示观察使用）
     * （与表名对齐：consumer_offset 表的操作统一叫 ConsumerOffset）
     */
    public void printConsumerOffsets() throws SQLException {
        ensureConnection();
        connection.setAutoCommit(true);
        String sql = "SELECT topic, partition_id, consumer_offset FROM consumer_offset ORDER BY topic, partition_id";
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            System.out.println("========== mysql 中的消费位移 ==========");
            while (rs.next()) {
                System.out.println("topic=" + rs.getString(1)
                        + ", partition=" + rs.getInt(2)
                        + ", offset=" + rs.getLong(3));
            }
            System.out.println("======================================");
        } finally {
            connection.setAutoCommit(false);
        }
    }

    /**
     * 连接失效时重连
     */
    private void ensureConnection() throws SQLException {
        if (connection == null || connection.isClosed() || !connection.isValid(3)) {
            connection = DriverManager.getConnection(URL, USER, PASSWORD);
            connection.setAutoCommit(false);
        }
    }

    /**
     * 关闭资源
     */
    public void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException ignore) {
            }
        }
    }
}

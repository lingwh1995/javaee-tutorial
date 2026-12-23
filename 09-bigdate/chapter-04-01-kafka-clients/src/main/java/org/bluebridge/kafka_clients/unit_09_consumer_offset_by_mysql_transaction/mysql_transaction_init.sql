-- unit_09 使用 mysql 作为事务介质解决重复消费和漏消费问题的建表脚本（两张表方案）
-- 库表需提前手动执行本脚本创建，代码不做 DDL（代码连接的库名见 MysqlTransactionOffsetStore.URL）
--
-- 两张表的分工：
-- 1. consumer_offset：解决问题的表（消费位移 + 幂等预检查依据 + 消费进度查询）
-- 2. order_message：业务表（order_no + content 是业务字段；msg_ref 一列仅作消费溯源记录）
-- 两张表的操作在同一个 mysql 事务里提交，保证原子性
--
-- 防重判定的说明：
-- 1. 防重由 consumer_offset 位移预检查在逻辑层完成，不依赖业务表
-- 2. 业务表的 msg_ref 列只是溯源记录（记录这条业务数据来自哪条消息），没有唯一约束
-- 3. uk_order_no 是业务唯一键（订单号本来就不许重复），正确系统里触发率恒为 0，
--    一旦被触发即说明防重主方案存在 bug（它是方案正确性的断言/探测器，不是防重手段）

-- 业务库
CREATE DATABASE IF NOT EXISTS kafka_offset DEFAULT CHARACTER SET utf8mb4;

USE kafka_offset;

-- 消费位移表：每个 topic 的每个分区一行，记录已成功消费的最大 offset
-- 与 kafka 原生 offset 的区别：它和业务数据在同一个 mysql 事务里提交，保证原子性
CREATE TABLE IF NOT EXISTS consumer_offset (
    topic           VARCHAR(64) NOT NULL COMMENT '主题',
    partition_id    INT         NOT NULL COMMENT '分区',
    consumer_offset BIGINT      NOT NULL COMMENT '已成功消费的最大 offset',
    update_time     DATETIME    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (topic, partition_id)
) ENGINE = InnoDB COMMENT '消费位移表';

-- 业务订单表：模拟真实业务中"消费一条消息 = 落一条业务数据"
-- msg_ref 一列是消费溯源记录（记录业务数据来自哪条消息，格式 topic:partition:offset），无唯一约束、不参与防重；
--   用 ':' 分隔是因为 kafka 主题名合法字符 [a-zA-Z0-9._-] 中不含 ':'，反解析零歧义
-- 消息体自带确定性业务唯一号 order_no（同一消息重投多少次解析结果相同），落库为业务唯一键
CREATE TABLE IF NOT EXISTS order_message (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增主键（处理后产生的物理标识，不参与防重）',
    msg_ref     VARCHAR(128) NOT NULL COMMENT '消费溯源：消息来源定位，格式 topic:partition:offset',
    order_no    VARCHAR(64)  NOT NULL COMMENT '业务唯一号（消费前就存在于消息体中，防重身份的来源）',
    content     VARCHAR(255) NOT NULL COMMENT '订单内容（模拟业务数据）',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_no (order_no)
) ENGINE = InnoDB COMMENT '业务订单表';

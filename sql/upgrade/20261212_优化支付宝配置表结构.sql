-- 支付宝配置表结构及历史演示数据清理脚本（幂等）
-- 说明：修正字段注释，清理早期硬编码演示私钥记录，并规范编码格式大小写

ALTER TABLE `tool_alipay_config`
  COMMENT='支付宝配置',
  MODIFY COLUMN `gateway_url` varchar(255) DEFAULT NULL COMMENT '支付宝网关地址',
  MODIFY COLUMN `notify_url` varchar(255) DEFAULT NULL COMMENT '异步通知地址',
  MODIFY COLUMN `private_key` text DEFAULT NULL COMMENT '应用私钥（加密存储）',
  MODIFY COLUMN `public_key` text DEFAULT NULL COMMENT '支付宝公钥',
  MODIFY COLUMN `return_url` varchar(255) DEFAULT NULL COMMENT '同步回调地址',
  MODIFY COLUMN `sys_service_provider_id` varchar(255) DEFAULT NULL COMMENT '系统商编号（ISV服务商返佣PID，选填）';

-- 仅清理原初始化 SQL 带入的 2016 废弃沙箱演示记录，不影响用户真实配置
DELETE FROM `tool_alipay_config`
WHERE `config_id` = 1
  AND `app_id` = '2016091700532697'
  AND `notify_url` = 'http://api.auauz.net/api/aliPay/notify';

-- 规范编码格式大小写
UPDATE `tool_alipay_config`
SET `charset` = 'UTF-8'
WHERE LOWER(TRIM(`charset`)) = 'utf-8' AND BINARY `charset` <> 'UTF-8';

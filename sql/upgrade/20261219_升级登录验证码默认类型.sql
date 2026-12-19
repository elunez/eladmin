-- 将仍停留在旧默认值 arithmetic 的登录验证码类型升级为更高熵的 spec，并同步安全锁定参数说明
UPDATE `sys_config`
SET `config_value` = 'spec',
    `remark` = '登录图形验证码样式：spec（字符，推荐）、gif（动图）、arithmetic（算术）、chinese（中文）、chinese_gif（中文动图），配置无效或留空默认使用 spec'
WHERE `config_key` = 'sys.account.captchaType'
  AND (`config_value` IS NULL OR `config_value` = '' OR LOWER(TRIM(`config_value`)) = 'arithmetic');

UPDATE `sys_config`
SET `remark` = '登录图形验证码样式：spec（字符，推荐）、gif（动图）、arithmetic（算术）、chinese（中文）、chinese_gif（中文动图），配置无效或留空默认使用 spec'
WHERE `config_key` = 'sys.account.captchaType';

UPDATE `sys_config`
SET `remark` = '同一来源连续登录失败达到该次数后临时限制该来源登录（填 0 表示关闭锁定，默认 5 次）'
WHERE `config_key` = 'sys.account.loginMaxFailCount';

UPDATE `sys_config`
SET `remark` = '同一来源触发登录失败限制后的自动解锁时长（单位：分钟，需为正整数，默认 10 分钟）'
WHERE `config_key` = 'sys.account.loginLockMinutes';

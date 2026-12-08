package vip.eladmin.common.api;

import vip.eladmin.common.model.MailMessage;

/**
 * 邮件发送跨模块 SPI 接口（定义在 eladmin-common，由 eladmin-tools 实现）
 */
public interface MailApi {

    /**
     * 发送邮件
     *
     * @param message 邮件消息载荷
     */
    void send(MailMessage message);
}

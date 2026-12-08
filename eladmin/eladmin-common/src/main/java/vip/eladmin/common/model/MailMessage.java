package vip.eladmin.common.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 邮件发送通用消息模型（供跨模块 {@link vip.eladmin.common.api.MailApi} 使用）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MailMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 收件人邮箱列表
     */
    private List<String> tos;

    /**
     * 邮件主题
     */
    private String subject;

    /**
     * 邮件 HTML 内容
     */
    private String content;
}

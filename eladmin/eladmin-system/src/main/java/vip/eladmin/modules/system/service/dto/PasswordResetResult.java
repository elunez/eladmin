package vip.eladmin.modules.system.service.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 管理员重置用户密码后返回的一次性随机密码结果 DTO
 */
@Getter
@AllArgsConstructor
public class PasswordResetResult {
    private final String username;
    private final String password;
}

package vip.eladmin.modules.system.service.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class PasswordResetResult {
    private final String username;
    private final String password;
}

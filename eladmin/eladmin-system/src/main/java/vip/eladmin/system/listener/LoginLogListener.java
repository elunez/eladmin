package vip.eladmin.system.listener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import vip.eladmin.common.model.LoginLogEvent;
import vip.eladmin.system.model.entity.SysLoginLog;
import vip.eladmin.system.service.SysLoginLogService;

/**
 * 登录日志事件异步监听器：消费 {@link LoginLogEvent} 并持久化到独立登录日志表
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginLogListener {

    private final SysLoginLogService sysLoginLogService;

    @Async
    @EventListener
    public void onLoginLog(LoginLogEvent event) {
        if (event == null) {
            return;
        }
        try {
            SysLoginLog loginLog = new SysLoginLog();
            loginLog.setUsername(event.getUsername());
            loginLog.setStatus(event.getStatus());
            loginLog.setMsg(event.getMsg());
            loginLog.setRequestIp(event.getRequestIp());
            loginLog.setBrowser(event.getBrowser());
            loginLog.setOs(event.getOs());
            loginLog.setCreateTime(event.getCreateTime());
            sysLoginLogService.saveRecord(loginLog);
        } catch (Exception e) {
            log.error("异步记录登录日志失败，username={}", event.getUsername(), e);
        }
    }
}

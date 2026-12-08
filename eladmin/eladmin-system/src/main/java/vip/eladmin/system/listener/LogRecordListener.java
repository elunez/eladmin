package vip.eladmin.system.listener;

import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import vip.eladmin.common.model.LogRecordEvent;
import vip.eladmin.system.model.entity.SysLog;
import vip.eladmin.system.service.SysLogService;

import java.nio.charset.StandardCharsets;

/**
 * 操作日志事件异步监听器：消费 {@link LogRecordEvent} 并持久化到系统日志表
 */
@Component
@RequiredArgsConstructor
public class LogRecordListener {

    private final SysLogService sysLogService;

    @Async
    @EventListener
    public void onLogRecord(LogRecordEvent event) {
        if (event == null) {
            return;
        }
        SysLog sysLog = new SysLog(event.getLogType(), event.getTime());
        sysLog.setMethod(event.getMethod());
        sysLog.setParams(event.getParams());
        sysLog.setDescription(event.getDescription());
        sysLog.setUsername(event.getUsername());
        sysLog.setRequestIp(event.getRequestIp());
        sysLog.setBrowser(event.getBrowser());
        if (event.getExceptionDetail() != null) {
            sysLog.setExceptionDetail(event.getExceptionDetail().getBytes(StandardCharsets.UTF_8));
        }
        sysLogService.saveRecord(sysLog);
    }
}

package vip.eladmin.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.system.auth.service.LoginSecurityService;
import vip.eladmin.system.model.entity.SysLoginLog;
import vip.eladmin.system.model.query.SysLoginLogQueryCriteria;
import vip.eladmin.system.model.resp.SysLoginLogExportVo;
import vip.eladmin.system.repository.SysLoginLogRepository;
import vip.eladmin.system.service.SysLoginLogService;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 系统登录日志服务实现
 */
@Service
@RequiredArgsConstructor
public class SysLoginLogServiceImpl implements SysLoginLogService {

    private final SysLoginLogRepository sysLoginLogRepository;
    private final LoginSecurityService loginSecurityService;

    @Override
    public PageResult<SysLoginLog> queryAll(SysLoginLogQueryCriteria criteria, Pageable pageable) {
        Page<SysLoginLog> page = sysLoginLogRepository.findAll(
                (root, query, cb) -> QueryHelp.getPredicate(root, criteria, cb), pageable);
        List<SysLoginLog> content = page.getContent();
        enrichLockStatus(content);
        return PageUtil.toPage(content, page.getTotalElements());
    }

    @Override
    public PageResult<SysLoginLog> queryAllByUser(SysLoginLogQueryCriteria criteria, Pageable pageable) {
        Page<SysLoginLog> page = sysLoginLogRepository.findAll(
                (root, query, cb) -> QueryHelp.getPredicate(root, criteria, cb), pageable);
        return PageUtil.toPage(page.getContent(), page.getTotalElements());
    }

    @Override
    public List<SysLoginLog> queryAll(SysLoginLogQueryCriteria criteria) {
        return sysLoginLogRepository.findAll(
                (root, query, cb) -> QueryHelp.getPredicate(root, criteria, cb),
                Sort.by(Sort.Direction.DESC, "id"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveRecord(SysLoginLog loginLog) {
        if (loginLog == null) {
            throw new IllegalArgumentException("LoginLog 不能为 null!");
        }
        loginLog.setUsername(truncate(loginLog.getUsername(), 100));
        loginLog.setMsg(truncate(loginLog.getMsg(), 255));
        loginLog.setRequestIp(truncate(loginLog.getRequestIp(), 64));
        loginLog.setBrowser(truncate(loginLog.getBrowser(), 100));
        loginLog.setOs(truncate(loginLog.getOs(), 100));
        if (loginLog.getStatus() == null) {
            loginLog.setStatus(Boolean.FALSE);
        }
        if (loginLog.getCreateTime() == null) {
            loginLog.setCreateTime(new Timestamp(System.currentTimeMillis()));
        }
        if (StringUtils.isNotBlank(loginLog.getRequestIp())) {
            loginLog.setAddress(truncate(StringUtils.getCityInfo(loginLog.getRequestIp()), 255));
        }
        sysLoginLogRepository.save(loginLog);
    }

    @Override
    public void download(List<SysLoginLog> loginLogs, HttpServletResponse response) throws IOException {
        List<SysLoginLogExportVo> list = new ArrayList<>();
        if (loginLogs != null) {
            for (SysLoginLog item : loginLogs) {
                SysLoginLogExportVo vo = new SysLoginLogExportVo();
                vo.setUsername(item.getUsername());
                vo.setStatus(Boolean.TRUE.equals(item.getStatus()) ? "成功" : "失败");
                vo.setRequestIp(item.getRequestIp());
                vo.setAddress(item.getAddress());
                vo.setBrowser(item.getBrowser());
                vo.setOs(item.getOs());
                vo.setMsg(item.getMsg());
                vo.setCreateTime(item.getCreateTime());
                list.add(vo);
            }
        }
        ExcelUtil.exportExcel(list, SysLoginLogExportVo.class, response);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        sysLoginLogRepository.deleteAllByIdIn(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearAll() {
        sysLoginLogRepository.deleteAllInBatch();
    }

    @Override
    public void unlockAccount(String username) {
        loginSecurityService.unlock(username);
    }

    private void enrichLockStatus(List<SysLoginLog> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Map<String, Boolean> lockStateCache = new HashMap<>();
        for (SysLoginLog record : records) {
            if (record == null || StringUtils.isBlank(record.getUsername())) {
                if (record != null) {
                    record.setLocked(Boolean.FALSE);
                }
                continue;
            }
            String normalized = record.getUsername().trim().toLowerCase(Locale.ROOT);
            Boolean locked = lockStateCache.get(normalized);
            if (locked == null) {
                locked = loginSecurityService.isLocked(record.getUsername());
                lockStateCache.put(normalized, locked);
            }
            record.setLocked(locked);
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}

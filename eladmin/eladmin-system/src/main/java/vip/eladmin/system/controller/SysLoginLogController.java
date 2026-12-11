package vip.eladmin.system.controller;

import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.system.model.entity.SysLoginLog;
import vip.eladmin.system.model.query.SysLoginLogQueryCriteria;
import vip.eladmin.system.service.SysLoginLogService;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;

/**
 * 系统登录日志控制器
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/login-logs")
@Api(tags = "系统：登录日志管理")
public class SysLoginLogController {

    private final SysLoginLogService sysLoginLogService;

    @GetMapping
    @ApiOperation("分页查询登录日志")
    @PreAuthorize("@el.check('loginLog:list')")
    public ResponseEntity<PageResult<SysLoginLog>> queryLoginLog(
            SysLoginLogQueryCriteria criteria,
            @AllowedSortFields({"id", "username", "status", "requestIp", "address", "browser", "os", "createTime"})
            Pageable pageable) {
        return new ResponseEntity<>(sysLoginLogService.queryAll(criteria, pageable), HttpStatus.OK);
    }

    @GetMapping(value = "/user")
    @ApiOperation("查询当前用户登录日志")
    public ResponseEntity<PageResult<SysLoginLog>> queryUserLoginLog(
            SysLoginLogQueryCriteria criteria,
            @AllowedSortFields({"id", "status", "requestIp", "address", "browser", "os", "createTime"})
            Pageable pageable) {
        criteria.setBlurry(null);
        criteria.setUsername(SecurityUtils.getCurrentUsername());
        return new ResponseEntity<>(sysLoginLogService.queryAllByUser(criteria, pageable), HttpStatus.OK);
    }

    @Log("导出登录日志")
    @ApiOperation("导出登录日志")
    @GetMapping(value = "/download")
    @PreAuthorize("@el.check('loginLog:list')")
    public void exportLoginLog(HttpServletResponse response, SysLoginLogQueryCriteria criteria) throws IOException {
        sysLoginLogService.download(sysLoginLogService.queryAll(criteria), response);
    }

    @Log("删除登录日志")
    @ApiOperation("批量删除登录日志")
    @DeleteMapping
    @PreAuthorize("@el.check('loginLog:del')")
    public ResponseEntity<Object> deleteLoginLog(@RequestBody Set<Long> ids) {
        sysLoginLogService.delete(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log("清空登录日志")
    @ApiOperation("清空全部登录日志")
    @DeleteMapping(value = "/clear")
    @PreAuthorize("@el.check('loginLog:del')")
    public ResponseEntity<Object> clearLoginLog() {
        sysLoginLogService.clearAll();
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log("解锁登录账号")
    @ApiOperation("解锁被登录失败锁定的账号")
    @DeleteMapping(value = "/unlock")
    @PreAuthorize("@el.check('loginLog:unlock')")
    public ResponseEntity<Object> unlockAccount(@RequestParam("username") String username) {
        sysLoginLogService.unlockAccount(username);
        return new ResponseEntity<>(HttpStatus.OK);
    }
}

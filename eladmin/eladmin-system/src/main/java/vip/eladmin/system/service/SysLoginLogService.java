package vip.eladmin.system.service;

import org.springframework.data.domain.Pageable;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.SysLoginLog;
import vip.eladmin.system.model.query.SysLoginLogQueryCriteria;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * 系统登录日志服务接口
 */
public interface SysLoginLogService {

    /**
     * 分页查询登录日志（并回填账号锁定标记）
     *
     * @param criteria 查询条件
     * @param pageable 分页参数
     * @return 分页结果
     */
    PageResult<SysLoginLog> queryAll(SysLoginLogQueryCriteria criteria, Pageable pageable);

    /**
     * 分页查询个人登录日志（不做锁定状态聚合）
     *
     * @param criteria 查询条件
     * @param pageable 分页参数
     * @return 分页结果
     */
    PageResult<SysLoginLog> queryAllByUser(SysLoginLogQueryCriteria criteria, Pageable pageable);

    /**
     * 查询全部匹配的登录日志
     *
     * @param criteria 查询条件
     * @return 登录日志列表
     */
    List<SysLoginLog> queryAll(SysLoginLogQueryCriteria criteria);

    /**
     * 保存单条登录日志（自动解析 IP 归属地与字段长度截断）
     *
     * @param loginLog 登录日志实体
     */
    void saveRecord(SysLoginLog loginLog);

    /**
     * 导出登录日志
     *
     * @param loginLogs 登录日志列表
     * @param response HTTP 响应
     * @throws IOException IO 异常
     */
    void download(List<SysLoginLog> loginLogs, HttpServletResponse response) throws IOException;

    /**
     * 按 ID 集合批量删除登录日志
     *
     * @param ids 登录日志 ID 集合
     */
    void delete(Set<Long> ids);

    /**
     * 清空全部登录日志
     */
    void clearAll();

    /**
     * 管理员手动解锁指定账号
     *
     * @param username 登录用户名
     */
    void unlockAccount(String username);
}

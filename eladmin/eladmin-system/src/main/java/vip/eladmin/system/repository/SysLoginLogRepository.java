package vip.eladmin.system.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import vip.eladmin.system.model.entity.SysLoginLog;

import java.util.Set;

/**
 * 系统登录日志 Repository
 */
public interface SysLoginLogRepository extends JpaRepository<SysLoginLog, Long>, JpaSpecificationExecutor<SysLoginLog> {

    /**
     * 按 ID 集合批量删除登录日志
     *
     * @param ids 登录日志 ID 集合
     */
    void deleteAllByIdIn(Set<Long> ids);
}

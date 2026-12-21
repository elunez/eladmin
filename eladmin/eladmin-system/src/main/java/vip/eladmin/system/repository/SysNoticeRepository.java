package vip.eladmin.system.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import vip.eladmin.system.model.entity.SysNotice;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import java.util.List;
import java.util.Set;

/**
 * 系统通知公告 Repository
 */
public interface SysNoticeRepository extends JpaRepository<SysNotice, Long>, JpaSpecificationExecutor<SysNotice> {

    // 存量记录统一迁为第 0 轮，需用接收人名单排除混入的旧已读关系。
    String VISIBLE_TO_USER = "(n.target_type = 'ALL' or (n.target_type = 'USER' and nu.id is not null " +
            "and (n.publish_version != 0 or find_in_set(nu.user_id, n.target_user_ids) > 0)))";

    /** 查询单条公告并加写锁，用于变更发布状态或编辑。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from SysNotice n where n.id = :id")
    Optional<SysNotice> findForUpdate(@Param("id") Long id);

    /** 按 ID 集合查询并锁定通知公告，用于批量删除前检查状态。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from SysNotice n where n.id in :ids order by n.id")
    List<SysNotice> findAllForUpdate(@Param("ids") Set<Long> ids);

    /**
     * 按 ID 集合批量删除通知公告
     */
    void deleteAllByIdIn(Set<Long> ids);

    /**
     * 分页查询指定用户的个人站内信列表（原生投影，列序：id,title,type,level,content,targetType,publishTime,createBy,isRead,readTime,publishVersion）
     */
    @Query(value = "select n.notice_id, n.title, n.type, n.level, n.content, n.target_type, " +
            "n.publish_time, n.create_by, ifnull(nu.is_read, 0), nu.read_time, n.publish_version " +
            "from sys_notice n " +
            "left join sys_notice_user nu on nu.notice_id = n.notice_id and nu.user_id = :userId and nu.publish_version = n.publish_version " +
            "where n.status = 'PUBLISHED' " +
            "and " + VISIBLE_TO_USER + " " +
            "and (:type is null or :type = '' or n.type = :type) " +
            "and (:readState is null or (:readState = 1 and nu.is_read = 1) or (:readState = 0 and (nu.is_read is null or nu.is_read = 0))) " +
            "order by n.publish_time desc, n.notice_id desc",
            countQuery = "select count(1) " +
                    "from sys_notice n " +
                    "left join sys_notice_user nu on nu.notice_id = n.notice_id and nu.user_id = :userId and nu.publish_version = n.publish_version " +
                    "where n.status = 'PUBLISHED' " +
                    "and " + VISIBLE_TO_USER + " " +
                    "and (:type is null or :type = '' or n.type = :type) " +
                    "and (:readState is null or (:readState = 1 and nu.is_read = 1) or (:readState = 0 and (nu.is_read is null or nu.is_read = 0)))",
            nativeQuery = true)
    Page<Object[]> queryMine(@Param("userId") Long userId,
                             @Param("type") String type,
                             @Param("readState") Integer readState,
                             Pageable pageable);

    /**
     * 统计指定用户当前未读消息总数
     */
    @Query(value = "select count(1) " +
            "from sys_notice n " +
            "left join sys_notice_user nu on nu.notice_id = n.notice_id and nu.user_id = :userId and nu.publish_version = n.publish_version " +
            "where n.status = 'PUBLISHED' " +
            "and " + VISIBLE_TO_USER + " and (nu.is_read is null or nu.is_read = 0)",
            nativeQuery = true)
    long countUnread(@Param("userId") Long userId);

    /**
     * 查询单条对指定用户可见的已发布通知详情
     */
    @Query(value = "select n.notice_id, n.title, n.type, n.level, n.content, n.target_type, " +
            "n.publish_time, n.create_by, ifnull(nu.is_read, 0), nu.read_time, n.publish_version " +
            "from sys_notice n " +
            "left join sys_notice_user nu on nu.notice_id = n.notice_id and nu.user_id = :userId and nu.publish_version = n.publish_version " +
            "where n.notice_id = :noticeId and n.status = 'PUBLISHED' " +
            "and " + VISIBLE_TO_USER,
            nativeQuery = true)
    List<Object[]> findMineById(@Param("noticeId") Long noticeId, @Param("userId") Long userId);

    /**
     * 按关键字搜索启用的可选接收用户（最多返回 50 条）
     */
    @Query(value = "select u.user_id, u.username, u.nick_name, d.name " +
            "from sys_user u left join sys_dept d on u.dept_id = d.dept_id " +
            "where u.enabled = 1 " +
            "and (:blurry is null or :blurry = '' or u.username like concat('%', :blurry, '%') or u.nick_name like concat('%', :blurry, '%')) " +
            "order by u.user_id asc limit 50",
            nativeQuery = true)
    List<Object[]> findSelectableUsers(@Param("blurry") String blurry);

    /**
     * 按 ID 集合查询启用的用户信息
     */
    @Query(value = "select u.user_id, u.username, u.nick_name, d.name " +
            "from sys_user u left join sys_dept d on u.dept_id = d.dept_id " +
            "where u.enabled = 1 and u.user_id in (:userIds) " +
            "order by u.user_id asc",
            nativeQuery = true)
    List<Object[]> findEnabledUsersByIds(@Param("userIds") Collection<Long> userIds);
}

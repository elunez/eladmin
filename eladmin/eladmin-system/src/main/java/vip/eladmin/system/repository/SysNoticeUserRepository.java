package vip.eladmin.system.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vip.eladmin.system.model.entity.SysNoticeUser;

import java.util.Collection;
import java.util.List;

/**
 * 用户通知阅读记录 Repository
 */
public interface SysNoticeUserRepository extends JpaRepository<SysNoticeUser, Long> {

    String CURRENT_READER = "nu.publish_version = n.publish_version and " + SysNoticeRepository.VISIBLE_TO_USER;

    /**
     * 批量统计通知已读人数
     */
    @Query(value = "select nu.notice_id, count(1) from sys_notice_user nu " +
            "inner join sys_notice n on n.notice_id = nu.notice_id " +
            "where nu.is_read = 1 and nu.notice_id in (:noticeIds) and " + CURRENT_READER + " group by nu.notice_id", nativeQuery = true)
    List<Object[]> countReadByNoticeIds(@Param("noticeIds") Collection<Long> noticeIds);

    /**
     * 幂等插入指定用户的未读接收记录
     */
    @Modifying
    @Query(value = "insert ignore into sys_notice_user (notice_id, publish_version, user_id, is_read) " +
            "values (:noticeId, :version, :userId, b'0')", nativeQuery = true)
    void insertIgnoreRecord(@Param("noticeId") Long noticeId, @Param("version") int version, @Param("userId") Long userId);

    /**
     * 标记单条通知为已读（无记录时自动插入全员公告的已读记录）
     */
    @Modifying
    @Query(value = "insert into sys_notice_user (notice_id, publish_version, user_id, is_read, read_time) " +
            "select notice_id, publish_version, :userId, b'1', NOW() from sys_notice " +
            "where notice_id = :noticeId and publish_version = :version and status = 'PUBLISHED' " +
            "on duplicate key update read_time = if(sys_notice_user.is_read = 0, NOW(), sys_notice_user.read_time), is_read = b'1'", nativeQuery = true)
    void upsertRead(@Param("noticeId") Long noticeId, @Param("userId") Long userId, @Param("version") int version);

    /**
     * 将当前用户已有未读接收记录批量置为已读
     */
    @Modifying
    @Query(value = "update sys_notice_user nu inner join sys_notice n on n.notice_id = nu.notice_id " +
            "set nu.is_read = b'1', nu.read_time = NOW() " +
            "where nu.user_id = :userId and nu.is_read = 0 and n.status = 'PUBLISHED' and " + CURRENT_READER, nativeQuery = true)
    void markExistingReadByUser(@Param("userId") Long userId);

    /**
     * 为当前用户尚未生成阅读记录的已发布全员公告补写已读记录
     */
    @Modifying
    @Query(value = "insert ignore into sys_notice_user (notice_id, publish_version, user_id, is_read, read_time) " +
            "select n.notice_id, n.publish_version, :userId, b'1', NOW() " +
            "from sys_notice n " +
            "where n.status = 'PUBLISHED' and n.target_type = 'ALL' " +
            "and not exists (select 1 from sys_notice_user nu where nu.notice_id = n.notice_id and nu.user_id = :userId and nu.publish_version = n.publish_version)", nativeQuery = true)
    void insertUnreadAllNoticesByUser(@Param("userId") Long userId);

    /**
     * 按通知 ID 集合清理关联阅读记录
     */
    void deleteAllByNoticeIdIn(Collection<Long> noticeIds);

    /**
     * 分页查询指定通知的已读用户明细（列序：userId,username,nickName,deptName,readTime,publishVersion）
     */
    @Query(value = "select nu.user_id, u.username, u.nick_name, d.name, nu.read_time, nu.publish_version " +
            "from sys_notice_user nu inner join sys_notice n on n.notice_id = nu.notice_id " +
            "left join sys_user u on u.user_id = nu.user_id " +
            "left join sys_dept d on d.dept_id = u.dept_id " +
            "where nu.notice_id = :noticeId and nu.is_read = 1 " +
            "and (:history = true or (" + CURRENT_READER + ")) " +
            "and (:blurry is null or :blurry = '' or u.username like concat('%', :blurry, '%') or u.nick_name like concat('%', :blurry, '%')) " +
            "order by nu.read_time desc, nu.id desc",
            countQuery = "select count(1) " +
                    "from sys_notice_user nu inner join sys_notice n on n.notice_id = nu.notice_id " +
                    "left join sys_user u on u.user_id = nu.user_id " +
                    "where nu.notice_id = :noticeId and nu.is_read = 1 " +
                    "and (:history = true or (" + CURRENT_READER + ")) " +
                    "and (:blurry is null or :blurry = '' or u.username like concat('%', :blurry, '%') or u.nick_name like concat('%', :blurry, '%'))",
            nativeQuery = true)
    Page<Object[]> queryReaders(@Param("noticeId") Long noticeId,
                                @Param("blurry") String blurry,
                                @Param("history") boolean history,
                                Pageable pageable);
}

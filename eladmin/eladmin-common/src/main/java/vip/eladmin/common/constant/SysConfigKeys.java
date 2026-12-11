package vip.eladmin.common.constant;

/**
 * 系统内置参数配置键名常量
 */
public final class SysConfigKeys {

    private SysConfigKeys() {
    }

    /** 新建或批量导入用户时的默认初始密码 */
    public static final String USER_INIT_PASSWORD = "sys.user.initPassword";

    /** 登录图形验证码校验开关 */
    public static final String ACCOUNT_CAPTCHA_ENABLED = "sys.account.captchaEnabled";

    /** 账号单点登录限制开关 */
    public static final String ACCOUNT_SINGLE_LOGIN = "sys.account.singleLogin";

    /** 登录图形验证码样式类型 */
    public static final String ACCOUNT_CAPTCHA_TYPE = "sys.account.captchaType";

    /** 登录图形验证码有效期（单位：分钟） */
    public static final String ACCOUNT_CAPTCHA_EXPIRATION = "sys.account.captchaExpiration";

    /** 系统名称（展示在浏览器标题、侧边栏和登录页） */
    public static final String SITE_TITLE = "sys.site.title";

    /** 页面底部版权文案（支持 HTML） */
    public static final String SITE_FOOTER_TXT = "sys.site.footerTxt";

    /** 站点底部备案号 */
    public static final String SITE_CASE_NUMBER = "sys.site.caseNumber";

    /** 本地文件上传大小上限（单位：MB） */
    public static final String FILE_MAX_SIZE = "sys.file.maxSize";

    /** 用户头像上传大小上限（单位：MB） */
    public static final String FILE_AVATAR_MAX_SIZE = "sys.file.avatarMaxSize";

    /** 登录连续失败锁定阈值（次，0 表示不限制） */
    public static final String ACCOUNT_LOGIN_MAX_FAIL_COUNT = "sys.account.loginMaxFailCount";

    /** 登录失败锁定自动解锁时长（单位：分钟） */
    public static final String ACCOUNT_LOGIN_LOCK_MINUTES = "sys.account.loginLockMinutes";
}

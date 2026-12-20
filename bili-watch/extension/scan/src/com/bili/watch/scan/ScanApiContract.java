package com.bili.watch.scan;

/** 外部程序接入 B 站扫码助手的公开契约。 */
public final class ScanApiContract {
    /** 调用方用 startActivityForResult 打开这个 action。 */
    public static final String ACTION_SCAN = "com.bili.watch.scan.action.SCAN";

    /** 可选：auto / bili。bili 只接受 BiliWatch 登录码，识别后直接导入本机账号。 */
    public static final String EXTRA_MODE = "mode";

    /** 返回：bili_account。 */
    public static final String EXTRA_RESULT_TYPE = "result_type";
    /** 返回：导入成功的账号名。 */
    public static final String EXTRA_APP_NAME = "app_name";
    /** 返回：结果说明。 */
    public static final String EXTRA_MESSAGE = "message";
    /** 取消/失败：caller_required、denied、main_not_logged_in、cancelled、invalid_qr 等。 */
    public static final String EXTRA_ERROR = "error";

    private ScanApiContract() {}
}

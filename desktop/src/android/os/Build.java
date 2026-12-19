package android.os;

/** 桌面端最小替身：Net 只用 Build 造 UA 与设备指纹。 */
public final class Build {
    public static final String MODEL = "BiliWatch-Desktop";
    public static final String MANUFACTURER = "BiliWatch";
    public static final String BRAND = "biliwatch";
    public static final String DEVICE = "desktop";
    public static final String ID = "BWDESK";
    public static final String FINGERPRINT = "biliwatch/desktop/1";

    public static final class VERSION {
        public static final int SDK_INT = 33;
        public static final String RELEASE = "13";
    }

    private Build() {
    }
}

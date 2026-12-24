package com.bili.watch.scan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 扫一扫：识别 BiliWatch 登录码并导入到本机，复用米游社手表版的同款扫码组件。 */
public class ScanActivity extends Activity implements SurfaceHolder.Callback {
    private static final int REQ_CAMERA = 901;
    private static final int REQ_IMAGE = 902;

    private SurfaceView preview;
    private TextView status;
    private Camera camera;
    private Camera.Size size;
    private int cameraId = -1;
    private volatile boolean decoding;
    private volatile boolean found;
    private volatile boolean paused;
    private ExecutorService worker;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SessionClient.Session session;
    private boolean external;
    private String sourcePackage;
    private boolean torch;
    private TextView torchBtn;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        external = getIntent().getBooleanExtra("external", false);
        sourcePackage = getIntent().getStringExtra("source_package");
        if (external) setResult(RESULT_CANCELED, errorData("cancelled", "扫码已取消"));
        worker = Executors.newSingleThreadExecutor();
        try {
            session = SessionClient.load(this);
        } catch (Throwable e) {
            session = null;
        }

        LinearLayout root = Theme.col(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(Theme.topBar(this, external ? "扫码助手" : "扫一扫", "相册", v -> pickImage()));

        FrameLayout stage = new FrameLayout(this);
        preview = new SurfaceView(this);
        preview.getHolder().addCallback(this);
        stage.addView(preview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        stage.addView(new FinderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        status = Theme.text(this, external
                ? "「" + (sourcePackage == null ? "外部应用" : sourcePackage) + "」请求扫码"
                : "对准另一台 BiliWatch 的登录二维码", 9, Color.WHITE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(Theme.dp(this, 6), Theme.dp(this, 5),
                Theme.dp(this, 6), Theme.dp(this, 5));
        status.setBackgroundColor(0x99000000);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        slp.setMargins(Theme.dp(this, 8), Theme.dp(this, 8), Theme.dp(this, 8), 0);
        stage.addView(status, slp);
        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView tip = Theme.text(this, "识别后不会上传账号，仅本机保存", 8, Theme.SUB);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Theme.dp(this, 6), Theme.dp(this, 2), Theme.dp(this, 6), Theme.dp(this, 2));
        root.addView(tip);

        LinearLayout bar = Theme.row(this);
        bar.setPadding(Theme.dp(this, 6), Theme.dp(this, 2), Theme.dp(this, 6), Theme.dp(this, 6));
        bar.addView(action("手动输入", v -> inputLink()),
                new LinearLayout.LayoutParams(0, Theme.dp(this, 34), 1));
        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(Theme.dp(this, 5), 1));
        torchBtn = action("补光", v -> toggleTorch());
        bar.addView(torchBtn, new LinearLayout.LayoutParams(0, Theme.dp(this, 34), 1));
        View gap2 = new View(this);
        bar.addView(gap2, new LinearLayout.LayoutParams(Theme.dp(this, 5), 1));
        bar.addView(action("关闭", v -> finish()),
                new LinearLayout.LayoutParams(0, Theme.dp(this, 34), 1));
        root.addView(bar);
        setContentView(root);

        if (session == null) {
            status.setText("无法连接主应用，请确认已安装 BiliWatch");
        }
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        }
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = Theme.text(this, label, 10, Theme.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Theme.stroke(Theme.CARD2, Theme.LINE, 9, this));
        t.setOnClickListener(l);
        return t;
    }

    private void pickImage() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(Intent.createChooser(i, "选择二维码截图"), REQ_IMAGE);
        } catch (Throwable e) {
            toast("无法打开相册");
        }
    }

    private void inputLink() {
        EditText et = new EditText(this);
        et.setHint("粘贴二维码里的链接或 ticket");
        et.setTextSize(12);
        et.setSingleLine(false);
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("输入二维码内容")
                .setView(et)
                .setPositiveButton("识别", null)
                .setNegativeButton("取消", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = et.getText() == null ? "" : et.getText().toString().trim();
            if (s.isEmpty()) {
                toast("内容为空");
                return;
            }
            d.dismiss();
            handleQr(s);
        }));
        d.show();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] p, int[] g) {
        super.onRequestPermissionsResult(req, p, g);
        if (req == REQ_CAMERA) {
            if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) {
                openCamera(preview.getHolder());
            } else {
                status.setText("未授予相机权限，请从相册导入或手动输入");
            }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMAGE || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        status.setText("正在识别截图…");
        worker.execute(() -> {
            String text = decodeImage(uri);
            ui.post(() -> {
                if (text == null) {
                    status.setText("截图里没有识别到二维码");
                    toast("未识别到二维码，请换一张清晰截图");
                } else {
                    handleQr(text);
                }
            });
        });
    }

    private String decodeImage(Uri uri) {
        InputStream in = null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            in = getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            close(in);
            int scale = 1;
            int max = Math.max(o.outWidth, o.outHeight);
            while (max / scale > 1600) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            in = getContentResolver().openInputStream(uri);
            Bitmap bmp = BitmapFactory.decodeStream(in, null, o2);
            close(in);
            if (bmp == null) return null;
            String text = Decode.bitmap(bmp);
            bmp.recycle();
            return text;
        } catch (Throwable e) {
            return null;
        } finally {
            close(in);
        }
    }

    private static void close(InputStream in) {
        try { if (in != null) in.close(); } catch (Throwable ignored) {}
    }

    private static Map<DecodeHintType, Object> hints() {
        Map<DecodeHintType, Object> h = new EnumMap<>(DecodeHintType.class);
        List<BarcodeFormat> fm = new ArrayList<>();
        fm.add(BarcodeFormat.QR_CODE);
        h.put(DecodeHintType.POSSIBLE_FORMATS, fm);
        h.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        h.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        return h;
    }

    // ---------------- 摄像头 ----------------

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        openCamera(holder);
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (camera != null) {
            try { camera.stopPreview(); } catch (Throwable ignored) {}
            startPreview(holder);
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        releaseCamera();
    }

    private void openCamera(SurfaceHolder holder) {
        if (camera != null || found || paused) return;
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        cameraId = -1;
        for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { cameraId = i; break; }
        }
        if (cameraId < 0 && Camera.getNumberOfCameras() > 0) cameraId = 0;
        if (cameraId < 0) {
            status.setText("本机没有可用摄像头，请从相册导入");
            return;
        }
        try {
            camera = Camera.open(cameraId);
            Camera.Parameters p = camera.getParameters();
            p.setPreviewFormat(android.graphics.ImageFormat.NV21);
            size = chooseSize(p.getSupportedPreviewSizes());
            if (size == null) size = p.getPreviewSize();
            if (size != null) p.setPreviewSize(size.width, size.height);
            List<String> focus = p.getSupportedFocusModes();
            if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(p);
            camera.setDisplayOrientation(displayOrientation(cameraId));
            camera.setPreviewDisplay(holder);
            startPreview(holder);
        } catch (Throwable e) {
            releaseCamera();
            status.setText("相机打开失败，请从相册导入");
        }
    }

    private void startPreview(SurfaceHolder holder) {
        if (camera == null || size == null) return;
        try {
            camera.setPreviewCallbackWithBuffer((data, cam) -> {
                if (data == null) return;
                if (decoding || found || paused) {
                    giveBack(cam, data);
                    return;
                }
                decoding = true;
                final byte[] buf = data;
                final int w = size.width, h = size.height;
                worker.execute(() -> {
                    String text = null;
                    try {
                        text = Decode.yuv(buf, w, h);
                    } catch (Throwable ignored) {
                    } finally {
                        decoding = false;
                    }
                    if (text != null && !found) {
                        found = true;
                        final String t = text;
                        ui.post(() -> {
                            releaseCamera();
                            handleQr(t);
                        });
                        return;
                    }
                    giveBack(cam, buf);
                });
            });
            camera.addCallbackBuffer(new byte[size.width * size.height * 3 / 2]);
            camera.addCallbackBuffer(new byte[size.width * size.height * 3 / 2]);
            camera.startPreview();
            status.setText("对准另一台 BiliWatch 的登录二维码");
        } catch (Throwable e) {
            status.setText("预览启动失败，请从相册导入");
        }
    }

    /** 预览缓冲区必须还给相机，否则回调只来一帧就断流；相机可能已释放，所以要吞异常。 */
    private void giveBack(final Camera cam, final byte[] buf) {
        ui.post(() -> {
            try {
                if (cam != null) cam.addCallbackBuffer(buf);
            } catch (Throwable ignored) {
            }
        });
    }

    /** 补光：暗处/屏幕上二维码反光时最有用。 */
    private void toggleTorch() {
        if (camera == null) {
            toast("相机还没准备好");
            return;
        }
        try {
            Camera.Parameters p = camera.getParameters();
            List<String> modes = p.getSupportedFlashModes();
            if (modes == null || !modes.contains(Camera.Parameters.FLASH_MODE_TORCH)) {
                toast("本机不支持补光");
                return;
            }
            torch = !torch;
            p.setFlashMode(torch ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(p);
            if (torchBtn != null) torchBtn.setText(torch ? "关灯" : "补光");
        } catch (Throwable t) {
            toast("补光切换失败");
        }
    }

    private Camera.Size chooseSize(List<Camera.Size> sizes) {
        if (sizes == null || sizes.isEmpty()) return null;
        Camera.Size best = sizes.get(0);
        long target = 960L * 720L;
        for (Camera.Size s : sizes) {
            float ratio = (float) Math.max(s.width, s.height) / Math.max(1, Math.min(s.width, s.height));
            if (ratio > 1.8f) continue;
            long area = (long) s.width * s.height;
            if (Math.abs(area - target) < Math.abs((long) best.width * best.height - target)) best = s;
        }
        return best;
    }

    private int displayOrientation(int id) {
        Camera.CameraInfo info = new Camera.CameraInfo();
        Camera.getCameraInfo(id, info);
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int degrees = 0;
        if (rotation == android.view.Surface.ROTATION_90) degrees = 90;
        else if (rotation == android.view.Surface.ROTATION_180) degrees = 180;
        else if (rotation == android.view.Surface.ROTATION_270) degrees = 270;
        int result;
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
            result = (info.orientation + degrees) % 360;
            result = (360 - result) % 360;
        } else {
            result = (info.orientation - degrees + 360) % 360;
        }
        return result;
    }

    private void releaseCamera() {
        if (camera == null) return;
        try { camera.setPreviewCallbackWithBuffer(null); } catch (Throwable ignored) {}
        try { camera.stopPreview(); } catch (Throwable ignored) {}
        try { camera.release(); } catch (Throwable ignored) {}
        camera = null;
        torch = false;
        if (torchBtn != null) torchBtn.setText("补光");
    }

    // ---------------- 二维码处理 ----------------

    private void handleQr(String raw) {
        if (raw == null) return;
        String text = raw.trim();
        if (text.isEmpty()) return;
        String account = QrPayload.decode(text);
        if (account == null) {
            if (text.contains("qrcode_key") || text.contains("passport.bilibili.com")) {
                askWebLogin(text);
            } else if (text.startsWith(QrPayload.PREFIX)) {
                unknown("登录码已过期或校验失败，请在另一台设备上刷新二维码后重试。");
            } else {
                unknown("没有识别到 BiliWatch 登录码。");
            }
            return;
        }
        String name = QrPayload.nameOf(account);
        if (name.isEmpty()) name = "该账号";
        status.setText("已识别登录码，请确认");
        askImport(name, account);
    }

    /** B 站网页登录码：交给主应用，用本机某个账号替网页确认。 */
    private void askWebLogin(final String text) {
        found = false;
        final String key = loginKey(text);
        status.setText("这是 B 站网页登录码");
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("确认网页登录")
                .setMessage("接下来在 BiliWatch 里选一个账号，替浏览器确认这次登录。")
                .setPositiveButton("去确认", (x, w) -> openConfirm(text, key))
                .setNegativeButton("继续扫", (x, w) -> {
                    found = false;
                    decoding = false;
                })
                .create();
        d.setCanceledOnTouchOutside(false);
        d.show();
    }

    private static String loginKey(String text) {
        if (text == null) return null;
        int at = text.indexOf("qrcode_key=");
        if (at < 0) return null;
        String rest = text.substring(at + "qrcode_key=".length());
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '&' || c == '#' || c == ' ' || c == '\n') {
                end = i;
                break;
            }
        }
        String k = rest.substring(0, end);
        return k.isEmpty() ? null : k;
    }

    private void openConfirm(String text, String key) {
        String url = text;
        if (key != null && !text.startsWith("http")) {
            url = "https://passport.bilibili.com/h5-app-passport/qrcode/confirm?qrcode_key=" + key;
        }
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        i.setPackage("com.bili.watch");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            if (external) {
                setResult(RESULT_CANCELED, errorData("handoff", "已交给 BiliWatch 确认网页登录"));
            }
            finish();
        } catch (Throwable t) {
            toast("打不开 BiliWatch，请先更新主应用");
            found = false;
            decoding = false;
        }
    }

    private void askImport(String name, String account) {
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("导入「" + name + "」")
                .setMessage("本机将改为登录这个账号，原账号会保留在账号列表。")
                .setPositiveButton("导入并登录", (x, w) -> doImport(name, account))
                .setNegativeButton("取消", (x, w) -> finish())
                .create();
        d.setCanceledOnTouchOutside(false);
        d.show();
    }

    private void doImport(final String name, final String account) {
        status.setText("正在写入主应用…");
        worker.execute(() -> {
            try {
                String msg = SessionClient.importAccount(this, account);
                ui.post(() -> {
                    status.setText("已登录");
                    if (external) {
                        finishOk(name, msg == null ? "已导入并登录" : msg);
                        return;
                    }
                    new AlertDialog.Builder(this)
                            .setTitle("登录成功")
                            .setMessage(msg + "\n回主应用即可看到这个账号。")
                            .setPositiveButton("完成", (x, w) -> finish())
                            .setCancelable(false)
                            .show();
                });
            } catch (Throwable e) {
                String m = e.getMessage();
                ui.post(() -> unknown(m == null || m.isEmpty() ? "写入失败" : m));
            }
        });
    }

    private void unknown(String msg) {
        found = false;
        status.setText("未完成");
        if (external) {
            setResult(RESULT_CANCELED, errorData("invalid_qr",
                    msg == null || msg.isEmpty() ? "二维码无效或已过期" : msg));
            finish();
            return;
        }
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("扫描结果")
                .setMessage(msg == null || msg.isEmpty() ? "二维码无效或已过期。" : msg)
                .setPositiveButton("继续扫描", (x, w) -> {
                    found = false;
                    decoding = false;
                })
                .setNegativeButton("关闭", (x, w) -> finish())
                .create();
        d.setCanceledOnTouchOutside(false);
        d.show();
    }

    private void finishOk(String name, String message) {
        Intent d = new Intent();
        d.putExtra(ScanApiContract.EXTRA_RESULT_TYPE, "bili_account");
        d.putExtra(ScanApiContract.EXTRA_APP_NAME, name == null ? "" : name);
        d.putExtra(ScanApiContract.EXTRA_MESSAGE, message == null ? "" : message);
        setResult(RESULT_OK, d);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (external) {
            setResult(RESULT_CANCELED, errorData("cancelled", "扫码已取消"));
            finish();
            return;
        }
        super.onBackPressed();
    }

    private static Intent errorData(String code, String message) {
        Intent d = new Intent();
        d.putExtra(ScanApiContract.EXTRA_ERROR, code);
        d.putExtra(ScanApiContract.EXTRA_MESSAGE, message);
        return d;
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        paused = true;
        releaseCamera();
    }

    @Override
    protected void onResume() {
        super.onResume();
        paused = false;
        if (preview != null && preview.getHolder().getSurface() != null
                && preview.getHolder().getSurface().isValid()) {
            openCamera(preview.getHolder());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseCamera();
        if (worker != null) worker.shutdownNow();
    }

    /** 半透明遮罩 + 中央取景框，适配 240×320。 */
    private static final class FinderView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint corner = new Paint(Paint.ANTI_ALIAS_FLAG);

        FinderView(Activity a) {
            super(a);
            paint.setColor(0x70000000);
            corner.setColor(Theme.ACCENT);
            corner.setStrokeWidth(Theme.dp(a, 2));
            corner.setStyle(Paint.Style.STROKE);
            corner.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float side = Math.min(w * 0.62f, h * 0.52f);
            float left = (w - side) / 2f;
            float top = (h - side) / 2f;
            float right = left + side;
            float bottom = top + side;
            canvas.drawRect(0, 0, w, top, paint);
            canvas.drawRect(0, bottom, w, h, paint);
            canvas.drawRect(0, top, left, bottom, paint);
            canvas.drawRect(right, top, w, bottom, paint);
            float len = side * 0.22f;
            float r = Theme.dp(getContext(), 3);
            RectF r0 = new RectF(left, top, left + len, top + len);
            RectF r1 = new RectF(right - len, top, right, top + len);
            RectF r2 = new RectF(left, bottom - len, left + len, bottom);
            RectF r3 = new RectF(right - len, bottom - len, right, bottom);
            canvas.drawArc(r0, 90, 90, false, corner);
            canvas.drawArc(r1, 0, 90, false, corner);
            canvas.drawArc(r2, 180, 90, false, corner);
            canvas.drawArc(r3, 270, 90, false, corner);
        }
    }
}

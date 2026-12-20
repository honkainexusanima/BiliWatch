package bw;

import com.bili.watch.Prefs;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * mpv 播放引擎：BiliWatch 自己起一个 mpv 进程当内核，通过「命令文件 + 状态文件」双向通信。
 *
 * 为什么不用 socket / 命名管道：mpv 的 IPC 在 Linux/macOS 是 unix socket、Windows 是命名管道，
 * Java 侧要跨三平台统一就得写三套。改用随包带的 Lua 脚本（bwctl.lua）轮询一个文本文件，
 * 三个系统都能用，装包体积也不增加。
 */
final class Mpv {
    /** mpv 的即时状态（由 status.json 刷新）。 */
    static final class State {
        long posMs;
        long durMs;
        boolean pause;
        boolean hasVideo;
        boolean idle = true;
        boolean eof;
        boolean subVisible = true;
        double volume = 100;
        double speed = 1;
        String title = "";
        String path = "";
        long tick;
    }

    private static final Object LOCK = new Object();
    private static Process proc;
    private static File dir;
    private static File cmdFile;   // 兼容旧版：单文件通道（不再写入）
    private static File cmdQueue;  // 每条指令一个独立文件，避免读写竞争
    private static java.util.concurrent.atomic.AtomicLong seq = new java.util.concurrent.atomic.AtomicLong();
    private static File statusFile;
    private static File luaFile;
    private static Thread poller;
    private static Thread logDrain;
    private static volatile boolean alive;
    private static volatile State state = new State();
    private static final List<Consumer<State>> listeners = new ArrayList<>();

    private Mpv() {
    }

    // ---------------------------------------------------------------- 引擎发现

    /** 依次找：设置里的路径 → 程序目录 → PATH → 常见安装位置。 */
    static String findExe() {
        String custom = Prefs.get("mpv_path", "").trim();
        if (!custom.isEmpty() && new File(custom).canExecute()) return custom;
        String appDir = System.getProperty("bw.home", ".");
        String os = System.getProperty("os.name", "").toLowerCase();
        List<String> cands = new ArrayList<>();
        if (os.contains("win")) {
            cands.add(appDir + "\\mpv\\mpv.exe");
            cands.add(appDir + "\\mpv.exe");
            cands.add("C:\\Program Files\\mpv\\mpv.exe");
            cands.add("C:\\mpv\\mpv.exe");
        } else if (os.contains("mac")) {
            cands.add(appDir + "/mpv");
            cands.add("/opt/homebrew/bin/mpv");
            cands.add("/usr/local/bin/mpv");
            cands.add("/Applications/mpv.app/Contents/MacOS/mpv");
        } else {
            cands.add(appDir + "/mpv");
            cands.add("/usr/bin/mpv");
            cands.add("/usr/local/bin/mpv");
            cands.add("/snap/bin/mpv");
            cands.add(System.getProperty("user.home") + "/.local/bin/mpv");
        }
        for (String c : cands) {
            File f = new File(c);
            if (f.isFile() && (os.contains("win") || f.canExecute())) return f.getAbsolutePath();
        }
        return which("mpv");
    }

    private static String which(String name) {
        String path = System.getenv("PATH");
        if (path == null) return null;
        String os = System.getProperty("os.name", "").toLowerCase();
        for (String d : path.split(File.pathSeparator)) {
            File f = new File(d, name);
            if (f.isFile() && (os.contains("win") || f.canExecute())) return f.getAbsolutePath();
            if (os.contains("win")) {
                File exe = new File(d, name + ".exe");
                if (exe.isFile()) return exe.getAbsolutePath();
            }
        }
        return null;
    }

    static boolean available() {
        return findExe() != null;
    }

    // ---------------------------------------------------------------- 生命周期

    static void init() {
        dir = new File(Main.dataDir(), "mpvctl");
        if (!dir.isDirectory()) dir.mkdirs();
        cmdFile = new File(dir, "cmd.txt");
        cmdQueue = new File(dir, "q");
        cmdQueue.mkdirs();
        File[] old = cmdQueue.listFiles();
        if (old != null) for (File f : old) f.delete();
        statusFile = new File(dir, "status.json");
        luaFile = new File(dir, "bwctl.lua");
        try {
            Files.write(luaFile.toPath(), LUA.getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }

    static boolean running() {
        return alive && proc != null && proc.isAlive();
    }

    /** mpv 进程还活着但没在放东西（idle）。 */
    static boolean idle() {
        return !running() || state.idle;
    }

    static State state() {
        return state;
    }

    static void addListener(Consumer<State> c) {
        synchronized (listeners) {
            listeners.add(c);
        }
    }

    /** 启动常驻 mpv（--idle），之后所有播放都走 load。 */
    static boolean ensureStarted() {
        synchronized (LOCK) {
            if (running()) return true;
            String exe = findExe();
            if (exe == null) return false;
            init();
            List<String> cmd = new ArrayList<>();
            cmd.add(exe);
            cmd.add("--no-terminal");
            cmd.add("--idle=yes");
            cmd.add("--keep-open=yes");
            cmd.add("--force-window=immediate");
            cmd.add("--autofit=1180x700");
            cmd.add("--geometry=50%:50%");
            cmd.add("--osc=yes");
            cmd.add("--input-default-bindings=yes");
            cmd.add("--input-media-keys=yes");
            cmd.add("--save-position-on-quit=yes");
            cmd.add("--ytdl=no");
            cmd.add("--title=BiliWatch 播放器");
            cmd.add("--volume=" + Prefs.getInt("media_volume", 100));
            String hw = Prefs.get("mpv_hwdec", "auto-safe");
            if (!hw.isEmpty() && !"off".equals(hw)) cmd.add("--hwdec=" + hw);
            cmd.add("--sub-font-size=" + Prefs.getInt("sub_size", 46));
            cmd.add("--screenshot-directory=" + new File(Main.dataDir(), "shots").getAbsolutePath());
            cmd.add("--http-header-fields=Referer: https://www.bilibili.com/,Origin: https://www.bilibili.com,User-Agent: "
                    + com.bili.watch.Net.ua());
            cmd.add("--script=" + luaFile.getAbsolutePath());
            cmd.add("--script-opts=bwctl-dir=" + dir.getAbsolutePath());
            cmd.add("--log-file=" + new File(Main.dataDir(), "mpv.log").getAbsolutePath());
            cmd.add("--msg-level=all=warn");
            String extra = Prefs.get("mpv_args", "").trim();
            if (!extra.isEmpty()) {
                for (String a : extra.split("[ \t]+")) if (!a.isEmpty()) cmd.add(a);
            }
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
                pb.redirectError(ProcessBuilder.Redirect.DISCARD);
                proc = pb.start();
                alive = true;
                state = new State();
                startPoller();
                return true;
            } catch (IOException e) {
                alive = false;
                return false;
            }
        }
    }

    private static void startPoller() {
        if (poller != null && poller.isAlive()) return;
        poller = new Thread(() -> {
            long lastJson = 0;
            while (alive) {
                try {
                    Thread.sleep(180);
                } catch (InterruptedException e) {
                    return;
                }
                if (proc == null || !proc.isAlive()) {
                    alive = false;
                    State dead = new State();
                    dead.title = "mpv 已退出";
                    dead.idle = true;
                    push(dead);
                    return;
                }
                long m = statusFile.lastModified();
                if (m == 0 || m == lastJson) continue;
                lastJson = m;
                State s = readStatus();
                if (s != null) push(s);
            }
        }, "mpv-poll");
        poller.setDaemon(true);
        poller.start();
    }

    private static void push(State s) {
        state = s;
        List<Consumer<State>> copy;
        synchronized (listeners) {
            copy = new ArrayList<>(listeners);
        }
        for (Consumer<State> c : copy) {
            try {
                U.now(() -> c.accept(s));
            } catch (Throwable ignored) {
            }
        }
    }

    private static final Pattern NUM = Pattern.compile("\"(%s)\"\\s*:\\s*(-?[0-9.]+)");
    private static final Pattern STR = Pattern.compile("\"(%s)\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"");

    private static State readStatus() {
        String txt;
        try {
            byte[] b = Files.readAllBytes(statusFile.toPath());
            if (b.length == 0) return null;
            txt = new String(b, StandardCharsets.UTF_8);
        } catch (Throwable t) {
            return null;
        }
        if (!txt.startsWith("{")) return null;
        State s = new State();
        s.posMs = (long) (num(txt, "pos") * 1000);
        s.durMs = (long) (num(txt, "dur") * 1000);
        s.pause = num(txt, "pause") != 0;
        s.hasVideo = num(txt, "hasv") != 0;
        s.idle = num(txt, "idle") != 0;
        s.eof = num(txt, "eof") != 0;
        s.subVisible = num(txt, "subvis") != 0;
        s.volume = num(txt, "vol");
        s.speed = num(txt, "speed");
        s.title = unescape(str(txt, "title"));
        s.path = unescape(str(txt, "path"));
        s.tick = System.currentTimeMillis();
        return s;
    }

    private static double num(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(-?[0-9.]+)").matcher(json);
        if (!m.find()) return 0;
        try {
            return Double.parseDouble(m.group(1));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String str(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(json);
        if (!m.find()) return "";
        return m.group(1);
    }

    private static String unescape(String s) {
        return s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    // ---------------------------------------------------------------- 指令

    private static final java.util.ArrayDeque<String> QUEUE = new java.util.ArrayDeque<>();
    private static Thread writer;

    /** 入队而不是直接覆盖文件：mpv 每读一次会删掉命令文件，连发多条时不能互相顶掉。 */
    static void send(String line) {
        if (cmdFile == null) init();
        synchronized (QUEUE) {
            QUEUE.addLast(line);
        }
        if (writer == null || !writer.isAlive()) {
            writer = new Thread(Mpv::drain, "mpv-cmd");
            writer.setDaemon(true);
            writer.start();
        }
    }

    private static void drain() {
        while (alive) {
            String next;
            synchronized (QUEUE) {
                next = QUEUE.peekFirst();
            }
            if (next == null) {
                try {
                    Thread.sleep(15);
                } catch (InterruptedException e) {
                    return;
                }
                continue;
            }
            boolean ok = false;
            try {
                File target = new File(cmdQueue, String.format("%012d.cmd", seq.getAndIncrement()));
                File tmp = new File(cmdQueue, target.getName() + ".t");
                Files.write(tmp.toPath(), (next + "\n").getBytes(StandardCharsets.UTF_8));
                ok = tmp.renameTo(target);
                if (!ok) {
                    Files.write(target.toPath(), (next + "\n").getBytes(StandardCharsets.UTF_8));
                    ok = true;
                }
                if (System.getenv("BW_DEBUG") != null) System.out.println("[mpv] cmd " + next);
            } catch (Throwable ignored) {
            }
            if (ok) {
                synchronized (QUEUE) {
                    QUEUE.pollFirst();
                }
            } else {
                try {
                    Thread.sleep(40);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    static void toggle() {
        send("toggle");
    }

    static void play() {
        send("pause 0");
    }

    static void pause() {
        send("pause 1");
    }

    static void seekAbs(double sec) {
        send("seek " + Math.max(0, sec));
    }

    static void seekRel(double sec) {
        send("seekrel " + sec);
    }

    static void setVolume(int v) {
        send("vol " + Math.max(0, Math.min(130, v)));
    }

    static void setSpeed(double s) {
        send("speed " + s);
    }

    static void mute(boolean on) {
        send("mute " + (on ? 1 : 0));
    }

    static void title(String text) {
        send("title " + text);
    }

    static void load(String url) {
        send("load " + url);
    }

    static void append(String url) {
        send("append " + url);
    }

    static void next() {
        send("next");
    }

    static void prev() {
        send("prev");
    }

    static void addSub(String path) {
        send("sub " + path);
    }

    static void subVisible(boolean on) {
        send("subvis " + (on ? 1 : 0));
    }

    static void subDelay(double sec) {
        send("subdelay " + sec);
    }

    static void screenshot(String path) {
        send("screenshot " + path);
    }

    static void fullscreen(boolean on) {
        send("fullscreen " + (on ? 1 : 0));
    }

    static void onTop(boolean on) {
        send("ontop " + (on ? 1 : 0));
    }

    static void loopFile(String mode) {
        send("loop " + mode);
    }

    static void hwdec(String mode) {
        send("hwdec " + mode);
    }

    static void stopAll() {
        alive = false;
        send("quit");
        try {
            Thread.sleep(120);
        } catch (InterruptedException ignored) {
        }
        if (proc != null) proc.destroy();
        proc = null;
    }

    /** 让 mpv 窗口浮到前面（点“显示画面”时用）。 */
    static void focusWindow() {
        String title = "BiliWatch";
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                new ProcessBuilder("cmd", "/c", "start", "", "mpv").start();
            }
        } catch (Throwable ignored) {
        }
    }

    // ---------------------------------------------------------------- Lua 脚本

    private static final String LUA =
            "local utils = require(\"mp.utils\")\n"
            + "local dir = mp.get_opt(\"bwctl-dir\") or \".\"\n"
            + "local cmd_dir = dir .. \"/q\"\n"
            + "local st_path = dir .. \"/status.json\"\n"
            + "local function write(f, s)\n"
            + "  local h = io.open(f, \"w\")\n"
            + "  if h then h:write(s) h:close() end\n"
            + "end\n"
            + "local function esc(s)\n"
            + "  s = tostring(s or \"\")\n"
            + "  s = s:gsub(\"\\\\\", \"\\\\\\\\\"):gsub(\"\\\"\", \"\\\\\\\"\"):gsub(\"\\n\", \"\\\\n\")\n"
            + "  return s\n"
            + "end\n"
            + "local function status()\n"
            + "  local pos = mp.get_property_number(\"time-pos\", 0) or 0\n"
            + "  local dur = mp.get_property_number(\"duration\", 0) or 0\n"
            + "  local paused = mp.get_property_native(\"pause\") and \"1\" or \"0\"\n"
            + "  local vol = mp.get_property_number(\"volume\", 0) or 0\n"
            + "  local speed = mp.get_property_number(\"speed\", 1) or 1\n"
            + "  local title = mp.get_property(\"media-title\") or \"\"\n"
            + "  local path = mp.get_property(\"path\") or \"\"\n"
            + "  local subvis = mp.get_property_native(\"sub-visibility\") and \"1\" or \"0\"\n"
            + "  local idle = mp.get_property_native(\"idle-active\") and \"1\" or \"0\"\n"
            + "  local eof = mp.get_property_native(\"eof-reached\") and \"1\" or \"0\"\n"
            + "  local hasv = (mp.get_property(\"video-format\") or \"\") ~= \"\" and \"1\" or \"0\"\n"
            + "  write(st_path, string.format(\n"
            + "    '{\"pos\":%.3f,\"dur\":%.3f,\"pause\":%s,\"vol\":%.1f,\"speed\":%.3f,'\n"
            + "    .. '\"subvis\":%s,\"idle\":%s,\"eof\":%s,\"hasv\":%s,\"title\":\"%s\",\"path\":\"%s\"}',\n"
            + "    pos, dur, paused, vol, speed, subvis, idle, eof, hasv, esc(title), esc(path)))\n"
            + "end\n"
            + "local function run(line)\n"
            + "  local cmd, arg = line:match(\"^(%S+)%s*(.*)$\")\n"
            + "  if not cmd then return end\n"
            + "  if cmd == \"pause\" then mp.set_property_native(\"pause\", arg == \"1\")\n"
            + "  elseif cmd == \"toggle\" then mp.set_property_native(\"pause\", not (mp.get_property_native(\"pause\") or false))\n"
            + "  elseif cmd == \"seek\" then mp.commandv(\"seek\", arg, \"absolute\")\n"
            + "  elseif cmd == \"seekrel\" then mp.commandv(\"seek\", arg, \"relative\")\n"
            + "  elseif cmd == \"vol\" then mp.set_property_number(\"volume\", tonumber(arg) or 100)\n"
            + "  elseif cmd == \"speed\" then mp.set_property_number(\"speed\", tonumber(arg) or 1)\n"
            + "  elseif cmd == \"load\" then mp.commandv(\"loadfile\", arg, \"replace\")\n"
            + "  elseif cmd == \"append\" then mp.commandv(\"loadfile\", arg, \"append\")\n"
            + "  elseif cmd == \"next\" then mp.commandv(\"playlist-next\", \"force\")\n"
            + "  elseif cmd == \"prev\" then mp.commandv(\"playlist-prev\", \"force\")\n"
            + "  elseif cmd == \"quit\" then mp.commandv(\"quit\")\n"
            + "  elseif cmd == \"sub\" then mp.commandv(\"sub-add\", arg, \"select\")\n"
            + "  elseif cmd == \"subvis\" then mp.set_property_native(\"sub-visibility\", arg ~= \"0\")\n"
            + "  elseif cmd == \"subdelay\" then mp.set_property_number(\"sub-delay\", tonumber(arg) or 0)\n"
            + "  elseif cmd == \"screenshot\" then mp.commandv(\"screenshot-to-file\", arg, \"video\")\n"
            + "  elseif cmd == \"fullscreen\" then mp.set_property_native(\"fullscreen\", arg ~= \"0\")\n"
            + "  elseif cmd == \"ontop\" then mp.set_property_native(\"ontop\", arg ~= \"0\")\n"
            + "  elseif cmd == \"mute\" then mp.set_property_native(\"mute\", arg ~= \"0\")\n"
            + "  elseif cmd == \"loop\" then mp.set_property(\"loop-file\", arg)\n"
            + "  elseif cmd == \"hwdec\" then mp.set_property(\"hwdec\", arg)\n"
+ "  elseif cmd == \"title\" then mp.set_property(\"title\", arg)\n"
            + "  end\n"
            + "end\n"
            + "mp.add_periodic_timer(0.03, function()\n"
            + "  local names = utils.readdir(cmd_dir, \"files\") or {}\n"
            + "  table.sort(names)\n"
            + "  for _, n in ipairs(names) do\n"
            + "    if n:match(\"^%d+%.cmd$\") then\n"
            + "      local path = cmd_dir .. \"/\" .. n\n"
            + "      local h = io.open(path, \"r\")\n"
            + "      local txt = h and h:read(\"*a\") or \"\"\n"
            + "      if h then h:close() end\n"
            + "      os.remove(path)\n"
            + "      if #txt > 0 then for line in txt:gmatch(\"[^\\r\\n]+\") do run(line) end end\n"
            + "    end\n"
            + "  end\n"
            + "end)\n"
            + "mp.add_periodic_timer(0.2, status)\n"
            + "status()\n";
}

/*
 * bwmpris —— BiliWatch 桌面版的系统媒体控件桥（Linux / freedesktop MPRIS2）
 *
 * 由 BiliWatch 启动，通过 stdin/stdout 与 Java 交换纯文本指令：
 *   stdin :  M<TAB>title<TAB>artist<TAB>album<TAB>artUrl<TAB>url
 *            S<TAB>Playing|Paused|Stopped
 *            P<TAB>pos_us
 *            D<TAB>dur_us
 *            V<TAB>volume 0..1
 *            C<TAB>canNext canPrev
 *            Q
 *   stdout:  PLAY / PAUSE / PLAYPAUSE / STOP / NEXT / PREV / RAISE / QUIT
 *            SEEK<TAB>rel_us        SETPOS<TAB>abs_us      VOLUME<TAB>0..100
 *
 * 注册 org.mpris.MediaPlayer2.biliwatch，桌面环境（GNOME/KDE/XFCE 面板、
 * 键盘媒体键、蓝牙耳机按键）即可直接控制播放。
 */
#include <dbus/dbus.h>
#include <poll.h>
#include <errno.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <sys/select.h>

#define BUS_NAME "org.mpris.MediaPlayer2.biliwatch"
#define OBJ_PATH "/org/mpris/MediaPlayer2"
#define IFACE_ROOT "org.mpris.MediaPlayer2"
#define IFACE_PLAYER "org.mpris.MediaPlayer2.Player"
#define IFACE_PROPS "org.freedesktop.DBus.Properties"

static DBusConnection *conn;

static char m_title[512] = "BiliWatch";
static char m_artist[256] = "BiliWatch";
static char m_album[256] = "";
static char m_art[1024] = "";
static char m_url[2048] = "";
static char m_status[16] = "Stopped";
static dbus_int64_t m_pos = 0;
static dbus_int64_t m_dur = 0;
static double m_vol = 1.0;
static dbus_bool_t m_can_next = FALSE, m_can_prev = FALSE;
static dbus_bool_t m_loop_playlist = FALSE;
static double m_rate = 1.0;

static const char *INTROSPECT_ROOT =
    "<node><interface name=\"org.mpris.MediaPlayer2\">"
    "<method name=\"Raise\"/><method name=\"Quit\"/>"
    "<property name=\"CanQuit\" type=\"b\" access=\"read\"/>"
    "<property name=\"CanRaise\" type=\"b\" access=\"read\"/>"
    "<property name=\"HasTrackList\" type=\"b\" access=\"read\"/>"
    "<property name=\"Identity\" type=\"s\" access=\"read\"/>"
    "<property name=\"DesktopEntry\" type=\"s\" access=\"read\"/>"
    "<property name=\"SupportedUriSchemes\" type=\"as\" access=\"read\"/>"
    "<property name=\"SupportedMimeTypes\" type=\"as\" access=\"read\"/>"
    "</interface>"
    "<interface name=\"org.mpris.MediaPlayer2.Player\">"
    "<method name=\"Next\"/><method name=\"Previous\"/><method name=\"Pause\"/>"
    "<method name=\"PlayPause\"/><method name=\"Stop\"/><method name=\"Play\"/>"
    "<method name=\"Seek\"><arg name=\"Offset\" type=\"x\" direction=\"in\"/></method>"
    "<method name=\"SetPosition\"><arg name=\"TrackId\" type=\"o\" direction=\"in\"/>"
    "<arg name=\"Position\" type=\"x\" direction=\"in\"/></method>"
    "<method name=\"OpenUri\"><arg name=\"Uri\" type=\"s\" direction=\"in\"/></method>"
    "<property name=\"PlaybackStatus\" type=\"s\" access=\"read\"/>"
    "<property name=\"LoopStatus\" type=\"s\" access=\"readwrite\"/>"
    "<property name=\"Rate\" type=\"d\" access=\"readwrite\"/>"
    "<property name=\"Shuffle\" type=\"b\" access=\"readwrite\"/>"
    "<property name=\"Metadata\" type=\"a{sv}\" access=\"read\"/>"
    "<property name=\"Volume\" type=\"d\" access=\"readwrite\"/>"
    "<property name=\"Position\" type=\"x\" access=\"read\"/>"
    "<property name=\"MinimumRate\" type=\"d\" access=\"read\"/>"
    "<property name=\"MaximumRate\" type=\"d\" access=\"read\"/>"
    "<property name=\"CanGoNext\" type=\"b\" access=\"read\"/>"
    "<property name=\"CanGoPrevious\" type=\"b\" access=\"read\"/>"
    "<property name=\"CanPlay\" type=\"b\" access=\"read\"/>"
    "<property name=\"CanPause\" type=\"b\" access=\"read\"/>"
    "<property name=\"CanSeek\" type=\"b\" access=\"read\"/>"
    "<property name=\"CanControl\" type=\"b\" access=\"read\"/>"
    "</interface></node>";

static void emit(const char *line) {
    printf("%s\n", line);
    fflush(stdout);
}

static void emitf(const char *fmt, long long v) {
    printf(fmt, v);
    printf("\n");
    fflush(stdout);
}

static void append_variant_string(DBusMessageIter *dict, const char *key, const char *val) {
    DBusMessageIter entry, var;
    dbus_message_iter_open_container(dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
    const char *k = key;
    dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
    dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "s", &var);
    dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &val);
    dbus_message_iter_close_container(&entry, &var);
    dbus_message_iter_close_container(dict, &entry);
}

static void append_variant_int64(DBusMessageIter *dict, const char *key, dbus_int64_t val) {
    DBusMessageIter entry, var;
    dbus_message_iter_open_container(dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
    const char *k = key;
    dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
    dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "x", &var);
    dbus_message_iter_append_basic(&var, DBUS_TYPE_INT64, &val);
    dbus_message_iter_close_container(&entry, &var);
    dbus_message_iter_close_container(dict, &entry);
}

static void append_variant_objpath(DBusMessageIter *dict, const char *key, const char *val) {
    DBusMessageIter entry, var;
    dbus_message_iter_open_container(dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
    const char *k = key;
    dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
    dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "o", &var);
    dbus_message_iter_append_basic(&var, DBUS_TYPE_OBJECT_PATH, &val);
    dbus_message_iter_close_container(&entry, &var);
    dbus_message_iter_close_container(dict, &entry);
}

static void append_variant_strlist(DBusMessageIter *dict, const char *key, const char *val) {
    DBusMessageIter entry, var, arr;
    dbus_message_iter_open_container(dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
    const char *k = key;
    dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
    dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "as", &var);
    dbus_message_iter_open_container(&var, DBUS_TYPE_ARRAY, "s", &arr);
    const char *v = val;
    dbus_message_iter_append_basic(&arr, DBUS_TYPE_STRING, &v);
    dbus_message_iter_close_container(&var, &arr);
    dbus_message_iter_close_container(&entry, &var);
    dbus_message_iter_close_container(dict, &entry);
}

static void fill_metadata(DBusMessageIter *var) {
    DBusMessageIter dict;
    dbus_message_iter_open_container(var, DBUS_TYPE_ARRAY, "{sv}", &dict);
    append_variant_objpath(&dict, "mpris:trackid", "/org/mpris/MediaPlayer2/TrackList/NoTrack");
    append_variant_int64(&dict, "mpris:length", m_dur);
    append_variant_string(&dict, "xesam:title", m_title);
    append_variant_string(&dict, "xesam:album", m_album);
    append_variant_strlist(&dict, "xesam:artist", m_artist);
    if (m_url[0]) append_variant_string(&dict, "xesam:url", m_url);
    if (m_art[0]) append_variant_string(&dict, "mpris:artUrl", m_art);
    dbus_message_iter_close_container(var, &dict);
}

static void properties_changed(const char *iface, const char *prop) {
    DBusMessage *msg = dbus_message_new_signal(OBJ_PATH, IFACE_PROPS, "PropertiesChanged");
    DBusMessageIter it, dict, entry, var, inv;
    dbus_message_iter_init_append(msg, &it);
    dbus_message_iter_append_basic(&it, DBUS_TYPE_STRING, &iface);
    dbus_message_iter_open_container(&it, DBUS_TYPE_ARRAY, "{sv}", &dict);
    if (strcmp(prop, "Metadata") == 0) {
        dbus_message_iter_open_container(&dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
        const char *k = "Metadata";
        dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
        dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "a{sv}", &var);
        fill_metadata(&var);
        dbus_message_iter_close_container(&entry, &var);
        dbus_message_iter_close_container(&dict, &entry);
    } else {
        const char *k = prop;
        dbus_message_iter_open_container(&dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
        dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
        if (strcmp(prop, "PlaybackStatus") == 0 || strcmp(prop, "LoopStatus") == 0) {
            dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "s", &var);
            const char *v = strcmp(prop, "LoopStatus") == 0
                                ? (m_loop_playlist ? "Playlist" : "None")
                                : m_status;
            dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &v);
        } else if (strcmp(prop, "Volume") == 0 || strcmp(prop, "Rate") == 0) {
            double v = strcmp(prop, "Volume") == 0 ? m_vol : m_rate;
            dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "d", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &v);
        } else if (strcmp(prop, "CanGoNext") == 0 || strcmp(prop, "CanGoPrevious") == 0) {
            dbus_bool_t v = strcmp(prop, "CanGoNext") == 0 ? m_can_next : m_can_prev;
            dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "b", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_BOOLEAN, &v);
        } else {
            dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "s", &var);
            const char *v = "";
            dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &v);
        }
        dbus_message_iter_close_container(&entry, &var);
        dbus_message_iter_close_container(&dict, &entry);
    }
    dbus_message_iter_close_container(&it, &dict);
    dbus_message_iter_open_container(&it, DBUS_TYPE_ARRAY, "s", &inv);
    dbus_message_iter_close_container(&it, &inv);
    dbus_connection_send(conn, msg, NULL);
    dbus_connection_flush(conn);
    dbus_message_unref(msg);
}

static void append_bool(DBusMessageIter *it, dbus_bool_t v) {
    dbus_message_iter_append_basic(it, DBUS_TYPE_BOOLEAN, &v);
}

static DBusHandlerResult get_property(DBusMessage *msg, const char *iface, const char *prop) {
    DBusMessage *reply = dbus_message_new_method_return(msg);
    DBusMessageIter it, var;
    dbus_message_iter_init_append(reply, &it);
    if (strcmp(iface, IFACE_ROOT) == 0) {
        if (strcmp(prop, "CanQuit") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, TRUE);
        } else if (strcmp(prop, "CanRaise") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, TRUE);
        } else if (strcmp(prop, "HasTrackList") == 0 || strcmp(prop, "CanSetFullscreen") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, FALSE);
        } else if (strcmp(prop, "Identity") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "s", &var);
            const char *v = "BiliWatch";
            dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &v);
        } else if (strcmp(prop, "DesktopEntry") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "s", &var);
            const char *v = "biliwatch";
            dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &v);
        } else if (strcmp(prop, "SupportedUriSchemes") == 0) {
            const char *list[] = {"http", "https", "file", "rtsp", "rtmp", "mms", "ftp", NULL};
            DBusMessageIter arr;
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "as", &var);
            dbus_message_iter_open_container(&var, DBUS_TYPE_ARRAY, "s", &arr);
            for (int i = 0; list[i]; i++) dbus_message_iter_append_basic(&arr, DBUS_TYPE_STRING, &list[i]);
            dbus_message_iter_close_container(&var, &arr);
        } else if (strcmp(prop, "SupportedMimeTypes") == 0) {
            const char *list[] = {"video/mp4", "video/x-matroska", "video/webm", "audio/mpeg",
                                  "audio/flac", "audio/ogg", "audio/wav", "audio/aac", NULL};
            DBusMessageIter arr;
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "as", &var);
            dbus_message_iter_open_container(&var, DBUS_TYPE_ARRAY, "s", &arr);
            for (int i = 0; list[i]; i++) dbus_message_iter_append_basic(&arr, DBUS_TYPE_STRING, &list[i]);
            dbus_message_iter_close_container(&var, &arr);
        } else {
            dbus_message_unref(reply);
            return DBUS_HANDLER_RESULT_NOT_YET_HANDLED;
        }
    } else {
        if (strcmp(prop, "PlaybackStatus") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "s", &var);
            const char *sv = m_status;
            dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &sv);
        } else if (strcmp(prop, "LoopStatus") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "s", &var);
            const char *v = m_loop_playlist ? "Playlist" : "None";
            dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &v);
        } else if (strcmp(prop, "Rate") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "d", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &m_rate);
        } else if (strcmp(prop, "Shuffle") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, FALSE);
        } else if (strcmp(prop, "Metadata") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "a{sv}", &var);
            fill_metadata(&var);
        } else if (strcmp(prop, "Volume") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "d", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &m_vol);
        } else if (strcmp(prop, "Position") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "x", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_INT64, &m_pos);
        } else if (strcmp(prop, "MinimumRate") == 0) {
            double v = 0.25;
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "d", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &v);
        } else if (strcmp(prop, "MaximumRate") == 0) {
            double v = 4.0;
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "d", &var);
            dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &v);
        } else if (strcmp(prop, "CanGoNext") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, m_can_next);
        } else if (strcmp(prop, "CanGoPrevious") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, m_can_prev);
        } else if (strcmp(prop, "CanPlay") == 0 || strcmp(prop, "CanPause") == 0
                   || strcmp(prop, "CanSeek") == 0 || strcmp(prop, "CanControl") == 0) {
            dbus_message_iter_open_container(&it, DBUS_TYPE_VARIANT, "b", &var);
            append_bool(&var, TRUE);
        } else {
            dbus_message_unref(reply);
            return DBUS_HANDLER_RESULT_NOT_YET_HANDLED;
        }
    }
    dbus_message_iter_close_container(&it, &var);
    dbus_connection_send(conn, reply, NULL);
    dbus_message_unref(reply);
    return DBUS_HANDLER_RESULT_HANDLED;
}

static DBusHandlerResult set_property(DBusMessage *msg, DBusMessageIter *it) {
    const char *iface, *prop;
    if (dbus_message_iter_get_arg_type(it) != DBUS_TYPE_STRING) return DBUS_HANDLER_RESULT_NOT_YET_HANDLED;
    dbus_message_iter_get_basic(it, &iface);
    dbus_message_iter_next(it);
    dbus_message_iter_get_basic(it, &prop);
    dbus_message_iter_next(it);
    DBusMessageIter var;
    dbus_message_iter_recurse(it, &var);
    if (strcmp(prop, "Volume") == 0) {
        double v = 1.0;
        dbus_message_iter_get_basic(&var, &v);
        m_vol = v;
        char buf[64];
        snprintf(buf, sizeof buf, "VOLUME\t%d", (int)(v * 100 + 0.5));
        emit(buf);
        properties_changed(IFACE_PLAYER, "Volume");
    } else if (strcmp(prop, "Rate") == 0) {
        double v = 1.0;
        dbus_message_iter_get_basic(&var, &v);
        m_rate = v;
        properties_changed(IFACE_PLAYER, "Rate");
    } else if (strcmp(prop, "LoopStatus") == 0) {
        const char *v = "None";
        dbus_message_iter_get_basic(&var, &v);
        m_loop_playlist = strcmp(v, "Playlist") == 0;
        properties_changed(IFACE_PLAYER, "LoopStatus");
    }
    DBusMessage *reply = dbus_message_new_method_return(msg);
    dbus_connection_send(conn, reply, NULL);
    dbus_message_unref(reply);
    return DBUS_HANDLER_RESULT_HANDLED;
}

static DBusHandlerResult handler(DBusConnection *c, DBusMessage *msg, void *data) {
    (void)c;
    (void)data;
    if (dbus_message_is_method_call(msg, IFACE_PROPS, "Get")) {
        DBusMessageIter it;
        const char *iface, *prop;
        dbus_message_iter_init(msg, &it);
        dbus_message_iter_get_basic(&it, &iface);
        dbus_message_iter_next(&it);
        dbus_message_iter_get_basic(&it, &prop);
        return get_property(msg, iface, prop);
    }
    if (dbus_message_is_method_call(msg, IFACE_PROPS, "Set")) {
        DBusMessageIter it;
        dbus_message_iter_init(msg, &it);
        return set_property(msg, &it);
    }
    if (dbus_message_is_method_call(msg, IFACE_PROPS, "GetAll")) {
        DBusMessage *reply = dbus_message_new_method_return(msg);
        DBusMessageIter it, dict;
        dbus_message_iter_init_append(reply, &it);
        dbus_message_iter_open_container(&it, DBUS_TYPE_ARRAY, "{sv}", &dict);
        const char *keys[] = {"PlaybackStatus", "LoopStatus", "Rate", "Shuffle", "Metadata",
                              "Volume", "Position", "MinimumRate", "MaximumRate", "CanGoNext",
                              "CanGoPrevious", "CanPlay", "CanPause", "CanSeek", "CanControl", NULL};
        for (int i = 0; keys[i]; i++) {
            DBusMessageIter entry, var;
            dbus_message_iter_open_container(&dict, DBUS_TYPE_DICT_ENTRY, NULL, &entry);
            const char *k = keys[i];
            dbus_message_iter_append_basic(&entry, DBUS_TYPE_STRING, &k);
            if (strcmp(k, "PlaybackStatus") == 0) {
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "s", &var);
                const char *sv2 = m_status;
                dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &sv2);
            } else if (strcmp(k, "LoopStatus") == 0) {
                const char *v = m_loop_playlist ? "Playlist" : "None";
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "s", &var);
                dbus_message_iter_append_basic(&var, DBUS_TYPE_STRING, &v);
            } else if (strcmp(k, "Rate") == 0) {
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "d", &var);
                dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &m_rate);
            } else if (strcmp(k, "Volume") == 0) {
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "d", &var);
                dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &m_vol);
            } else if (strcmp(k, "Position") == 0) {
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "x", &var);
                dbus_message_iter_append_basic(&var, DBUS_TYPE_INT64, &m_pos);
            } else if (strcmp(k, "MinimumRate") == 0 || strcmp(k, "MaximumRate") == 0) {
                double v = strcmp(k, "MinimumRate") == 0 ? 0.25 : 4.0;
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "d", &var);
                dbus_message_iter_append_basic(&var, DBUS_TYPE_DOUBLE, &v);
            } else if (strcmp(k, "Metadata") == 0) {
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "a{sv}", &var);
                fill_metadata(&var);
            } else if (strcmp(k, "Shuffle") == 0) {
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "b", &var);
                append_bool(&var, FALSE);
            } else {
                dbus_bool_t v = strcmp(k, "CanGoNext") == 0 ? m_can_next
                                : strcmp(k, "CanGoPrevious") == 0 ? m_can_prev : TRUE;
                dbus_message_iter_open_container(&entry, DBUS_TYPE_VARIANT, "b", &var);
                append_bool(&var, v);
            }
            dbus_message_iter_close_container(&entry, &var);
            dbus_message_iter_close_container(&dict, &entry);
        }
        dbus_message_iter_close_container(&it, &dict);
        dbus_connection_send(conn, reply, NULL);
        dbus_message_unref(reply);
        return DBUS_HANDLER_RESULT_HANDLED;
    }
    if (dbus_message_is_method_call(msg, IFACE_ROOT, "Raise")) {
        emit("RAISE");
        DBusMessage *r = dbus_message_new_method_return(msg);
        dbus_connection_send(conn, r, NULL);
        dbus_message_unref(r);
        return DBUS_HANDLER_RESULT_HANDLED;
    }
    if (dbus_message_is_method_call(msg, IFACE_ROOT, "Quit")) {
        emit("QUIT");
        DBusMessage *r = dbus_message_new_method_return(msg);
        dbus_connection_send(conn, r, NULL);
        dbus_message_unref(r);
        return DBUS_HANDLER_RESULT_HANDLED;
    }
    if (dbus_message_is_method_call(msg, IFACE_PLAYER, "Play")) {
        emit("PLAY");
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "Pause")) {
        emit("PAUSE");
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "PlayPause")) {
        emit("PLAYPAUSE");
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "Stop")) {
        emit("STOP");
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "Next")) {
        emit("NEXT");
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "Previous")) {
        emit("PREV");
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "Seek")) {
        dbus_int64_t off = 0;
        DBusMessageIter it;
        dbus_message_iter_init(msg, &it);
        dbus_message_iter_get_basic(&it, &off);
        emitf("SEEK\t%lld", (long long)off);
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "SetPosition")) {
        const char *track = "";
        dbus_int64_t pos = 0;
        DBusMessageIter it;
        dbus_message_iter_init(msg, &it);
        dbus_message_iter_get_basic(&it, &track);
        dbus_message_iter_next(&it);
        dbus_message_iter_get_basic(&it, &pos);
        emitf("SETPOS\t%lld", (long long)pos);
    } else if (dbus_message_is_method_call(msg, IFACE_PLAYER, "OpenUri")) {
        const char *uri = "";
        DBusMessageIter it;
        dbus_message_iter_init(msg, &it);
        dbus_message_iter_get_basic(&it, &uri);
        printf("OPEN\t%s\n", uri);
        fflush(stdout);
    } else if (dbus_message_is_method_call(msg, "org.freedesktop.DBus.Introspectable", "Introspect")) {
        DBusMessage *r = dbus_message_new_method_return(msg);
        DBusMessageIter it;
        dbus_message_iter_init_append(r, &it);
        const char *x = INTROSPECT_ROOT;
        dbus_message_iter_append_basic(&it, DBUS_TYPE_STRING, &x);
        dbus_connection_send(conn, r, NULL);
        dbus_message_unref(r);
        return DBUS_HANDLER_RESULT_HANDLED;
    } else if (dbus_message_is_method_call(msg, IFACE_PROPS, "Set")) {
        return DBUS_HANDLER_RESULT_HANDLED;
    }
    DBusMessage *r = dbus_message_new_method_return(msg);
    if (r) {
        dbus_connection_send(conn, r, NULL);
        dbus_message_unref(r);
    }
    return DBUS_HANDLER_RESULT_HANDLED;
}

static void handle_line(char *line) {
    while (*line == ' ' || *line == '\t') line++;
    size_t n = strlen(line);
    while (n > 0 && (line[n - 1] == '\n' || line[n - 1] == '\r')) line[--n] = 0;
    if (n == 0) return;
    if (line[0] == 'M' && (line[1] == '\t' || line[1] == 0)) {
        char *p = line + 2;
        char *fields[5];
        for (int i = 0; i < 5; i++) {
            fields[i] = p;
            char *tab = strchr(p, '\t');
            if (tab) {
                *tab = 0;
                p = tab + 1;
            } else {
                p = p + strlen(p);
            }
        }
        snprintf(m_title, sizeof m_title, "%s", fields[0]);
        snprintf(m_artist, sizeof m_artist, "%s", fields[1]);
        snprintf(m_album, sizeof m_album, "%s", fields[2]);
        snprintf(m_art, sizeof m_art, "%s", fields[3]);
        snprintf(m_url, sizeof m_url, "%s", fields[4]);
        properties_changed(IFACE_PLAYER, "Metadata");
    } else if (line[0] == 'S' && line[1] == '\t') {
        snprintf(m_status, sizeof m_status, "%s", line + 2);
        properties_changed(IFACE_PLAYER, "PlaybackStatus");
    } else if (line[0] == 'P' && line[1] == '\t') {
        m_pos = atoll(line + 2);
    } else if (line[0] == 'D' && line[1] == '\t') {
        m_dur = atoll(line + 2);
        properties_changed(IFACE_PLAYER, "Metadata");
    } else if (line[0] == 'V' && line[1] == '\t') {
        m_vol = atof(line + 2);
        if (m_vol > 1) m_vol = 1;
    } else if (line[0] == 'C' && line[1] == '\t') {
        m_can_next = line[2] == '1';
        m_can_prev = line[3] == '1';
    } else if (line[0] == 'Q') {
        dbus_connection_flush(conn);
        exit(0);
    }
}

int main(void) {
    DBusError err;
    dbus_error_init(&err);
    conn = dbus_bus_get(DBUS_BUS_SESSION, &err);
    if (!conn) return 1;
    dbus_bus_request_name(conn, BUS_NAME, DBUS_NAME_FLAG_DO_NOT_QUEUE, &err);
    if (dbus_error_is_set(&err)) {
        dbus_error_free(&err);
        return 2;
    }
    DBusObjectPathVTable vtable = {0};
    vtable.message_function = handler;
    dbus_connection_register_object_path(conn, OBJ_PATH, &vtable, NULL);
    emit("READY");

    char buf[8192];
    size_t used = 0;
    for (;;) {
        int fd = -1;
        dbus_connection_get_unix_fd(conn, &fd);
        struct pollfd pfds[2];
        pfds[0].fd = 0;
        pfds[0].events = POLLIN;
        pfds[0].revents = 0;
        pfds[1].fd = fd;
        pfds[1].events = POLLIN;
        pfds[1].revents = 0;
        int nfds = fd >= 0 ? 2 : 1;
        int r = poll(pfds, nfds, 100);
        if (r < 0) {
            if (errno == EINTR) continue;
            break;
        }
        if (r > 0 && (pfds[0].revents & (POLLIN | POLLHUP | POLLERR))) {
            ssize_t got = read(0, buf + used, sizeof(buf) - used - 1);
            if (got <= 0) break;
            used += (size_t)got;
            buf[used] = 0;
            char *start = buf;
            char *nl;
            while ((nl = strchr(start, '\n')) != NULL) {
                *nl = 0;
                handle_line(start);
                start = nl + 1;
            }
            size_t left = strlen(start);
            memmove(buf, start, left);
            used = left;
            if (used > sizeof(buf) - 2) used = 0;
        }
        /* 只调一次：该函数在超时 0 时始终返回 TRUE，用 while 会死循环卡住 stdin 读取 */
        dbus_connection_read_write_dispatch(conn, 0);
    }
    return 0;
}

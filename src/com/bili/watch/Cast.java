package com.bili.watch;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 极简 DLNA 投屏：SSDP 找 MediaRenderer，再用 SOAP 把本地中转流交给电视播放。 */
public final class Cast {

    public static final class Device {
        public String name = "";
        public String control = "";
    }

    private static Device playing;

    /** 搜索局域网内的电视盒子 / 电视（约 2 秒）。 */
    public static List<Device> discover() {
        List<Device> out = new ArrayList<>();
        List<String> locations = new ArrayList<>();
        DatagramSocket ds = null;
        android.net.wifi.WifiManager.MulticastLock lock = null;
        try {
            android.net.wifi.WifiManager wifi = (android.net.wifi.WifiManager)
                    App.get().getSystemService(android.content.Context.WIFI_SERVICE);
            if (wifi != null) {
                lock = wifi.createMulticastLock("bw-cast");
                lock.setReferenceCounted(false);
                lock.acquire();
            }
        } catch (Throwable ignored) {
        }
        try {
            ds = new DatagramSocket();
            ds.setSoTimeout(900);
            // 三类都问一遍：有的电视只回 ssdp:all，有的只认 AVTransport
            String[] sts = {
                    "urn:schemas-upnp-org:device:MediaRenderer:1",
                    "urn:schemas-upnp-org:service:AVTransport:1",
                    "ssdp:all"
            };
            InetAddress group = InetAddress.getByName("239.255.255.250");
            for (int i = 0; i < 3; i++) {
                for (String st : sts) {
                    String msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n"
                            + "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: " + st + "\r\n\r\n";
                    byte[] data = msg.getBytes("UTF-8");
                    try {
                        ds.send(new DatagramPacket(data, data.length, group, 1900));
                    } catch (Throwable ignored) {
                    }
                }
                try {
                    Thread.sleep(300);
                } catch (Throwable ignored) {
                }
            }
            long end = System.currentTimeMillis() + 3000;
            while (System.currentTimeMillis() < end) {
                byte[] buf = new byte[1024];
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                try {
                    ds.receive(p);
                } catch (Throwable t) {
                    continue;
                }
                String s = new String(buf, 0, p.getLength(), "UTF-8");
                String loc = header(s, "LOCATION");
                if (loc != null && !locations.contains(loc)) locations.add(loc);
            }
        } catch (Throwable ignored) {
        } finally {
            try {
                if (ds != null) ds.close();
            } catch (Throwable ignored) {
            }
            try {
                if (lock != null) lock.release();
            } catch (Throwable ignored) {
            }
        }
        for (String loc : locations) {
            Device d = describe(loc);
            if (d != null) out.add(d);
        }
        return out;
    }

    private static String header(String s, String key) {
        for (String line : s.split("\r\n")) {
            int c = line.indexOf(':');
            if (c > 0 && line.substring(0, c).trim().equalsIgnoreCase(key)) {
                return line.substring(c + 1).trim();
            }
        }
        return null;
    }

    private static Device describe(String location) {
        try {
            String xml = fetch(location);
            Matcher name = Pattern.compile("<friendlyName>(.*?)</friendlyName>", Pattern.DOTALL).matcher(xml);
            String path = null;
            // 设备描述里通常有好几个 service（RenderingControl / ConnectionManager / AVTransport），
            // 必须挑 AVTransport 的 controlURL，挑错了 SOAP 一定 401/500，表现就是「投屏没反应」
            Matcher svc = Pattern.compile("<service>(.*?)</service>", Pattern.DOTALL).matcher(xml);
            while (svc.find()) {
                String block = svc.group(1);
                if (block.contains("AVTransport")) {
                    Matcher c = Pattern.compile("<controlURL>(.*?)</controlURL>", Pattern.DOTALL).matcher(block);
                    if (c.find()) {
                        path = c.group(1).trim();
                        break;
                    }
                }
            }
            if (path == null) {
                Matcher c = Pattern.compile("<controlURL>(.*?)</controlURL>", Pattern.DOTALL).matcher(xml);
                if (!c.find()) return null;
                path = c.group(1).trim();
            }
            Device d = new Device();
            d.name = name.find() ? name.group(1).trim() : "电视";
            if (path.startsWith("http")) {
                d.control = path;
            } else {
                // 相对路径要相对「设备描述文件所在目录」解析，不是站点根
                d.control = new URL(new URL(location), path).toString();
            }
            return d;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(2500);
        c.setReadTimeout(2500);
        c.setRequestProperty("User-Agent", "BiliWatch/1.0 UPnP/1.0");
        InputStream in = c.getInputStream();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line).append('\n');
        r.close();
        return sb.toString();
    }

    private static String soap(Device d, String action, String body) throws Exception {
        String env = "<?xml version=\"1.0\"?><s:Envelope xmlns:s=\"http://schemas.xmlsoap.org/soap/envelope/\" "
                + "s:encodingStyle=\"http://schemas.xmlsoap.org/soap/encoding/\"><s:Body>"
                + body + "</s:Body></s:Envelope>";
        HttpURLConnection c = (HttpURLConnection) new URL(d.control).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(4000);
        c.setReadTimeout(4000);
        c.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"");
        c.setRequestProperty("SOAPAction", "\"urn:schemas-upnp-org:service:AVTransport:1#" + action + "\"");
        byte[] b = env.getBytes("UTF-8");
        OutputStream o = c.getOutputStream();
        o.write(b);
        o.close();
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[512];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
        }
        return new String(bos.toByteArray(), "UTF-8");
    }

    /** 让电视播放这个 U 盘可访问的地址。 */
    public static void play(Device d, String url, String title) throws Exception {
        String safeTitle = escape(title == null ? "BiliWatch" : title);
        String safeUrl = escape(url);
        // protocolInfo 给通配，HLS/TS/MP4 都能过；写死 video/mp4 会让不少电视直接拒收
        String meta = "<DIDL-Lite xmlns=\"urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/\" "
                + "xmlns:dc=\"http://purl.org/dc/elements/1.1/\" "
                + "xmlns:upnp=\"urn:schemas-upnp-org:metadata-1-0/upnp/\">"
                + "<item id=\"1\" parentID=\"0\" restricted=\"1\"><dc:title>"
                + safeTitle + "</dc:title><upnp:class>object.item.videoItem</upnp:class>"
                + "<res protocolInfo=\"http-get:*:*:*\">" + safeUrl + "</res></item></DIDL-Lite>";
        String setUri = "<u:SetAVTransportURI xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                + "<InstanceID>0</InstanceID><CurrentURI>" + safeUrl + "</CurrentURI>"
                + "<CurrentURIMetaData>" + escape(meta) + "</CurrentURIMetaData></u:SetAVTransportURI>";
        try {
            soap(d, "SetAVTransportURI", setUri);
        } catch (Exception e) {
            // 有的电视不认元数据，退回裸地址再试一次
            soap(d, "SetAVTransportURI",
                    "<u:SetAVTransportURI xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                            + "<InstanceID>0</InstanceID><CurrentURI>" + safeUrl + "</CurrentURI>"
                            + "<CurrentURIMetaData></CurrentURIMetaData></u:SetAVTransportURI>");
        }
        try {
            soap(d, "SetPlayMode",
                    "<u:SetPlayMode xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                            + "<InstanceID>0</InstanceID><NewPlayMode>NORMAL</NewPlayMode></u:SetPlayMode>");
        } catch (Throwable ignored) {
        }
        soap(d, "Play", "<u:Play xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                + "<InstanceID>0</InstanceID><Speed>1</Speed></u:Play>");
        playing = d;
    }

    public static void pause(Device d) {
        try {
            soap(d, "Pause", "<u:Pause xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                    + "<InstanceID>0</InstanceID></u:Pause>");
        } catch (Throwable ignored) {
        }
    }

    public static void stop(Device d) {
        try {
            soap(d, "Stop", "<u:Stop xmlns:u=\"urn:schemas-upnp-org:service:AVTransport:1\">"
                    + "<InstanceID>0</InstanceID></u:Stop>");
        } catch (Throwable ignored) {
        }
        playing = null;
    }

    public static Device playing() {
        return playing;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private Cast() {
    }
}

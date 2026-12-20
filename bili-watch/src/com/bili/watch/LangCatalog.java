package com.bili.watch;

/**
 * 语言清单：安装包里只带简体中文，其余语言包按需下载。
 * 链接与「米游社手表版」同一套做法（豆包 CDN 直链 + 本地缓存），
 * 包体是精简词表，几百个界面句子的译文。
 */
final class LangCatalog {

    static final class Item {
        final String code;
        final String name;
        final long size;
        final String sha256;
        final String url;

        Item(String code, String name, long size, String sha256, String url) {
            this.code = code;
            this.name = name;
            this.size = size;
            this.sha256 = sha256;
            this.url = url;
        }
    }

    static final Item[] ITEMS = new Item[]{
            new Item("zh", "简体中文", 0, "", ""),
            new Item("zh-TW", "繁體中文", 7331,
                    "02e9c25356e4debf12266d4adec6b9180ea8b0be8cabfca6292571b2dcff6a08",
                    "https://aka.doubaocdn.com/s/SpSinVFzLr"),
            new Item("en", "English", 14697,
                    "72fa578cc2d5b1b4a6b6ede10fe6483103df52013a361757c54a8f16d3b8b7d4",
                    "https://aka.doubaocdn.com/s/b4cUpXAVuE"),
            new Item("ja", "日本語", 16952,
                    "042acefffdb9c6ec2bfeff5ebd0cdbfaf7175082910f5c5132df78b93dcdb574",
                    "https://aka.doubaocdn.com/s/yvRlREvvZe"),
            new Item("ko", "한국어", 6345,
                    "ffc95535dad874dea1f880f8f4387d804c594fb2a5b2020ea238b28566c9cafc",
                    "https://aka.doubaocdn.com/s/8ODk2amWD5")
    };

    private LangCatalog() {}

    static Item byCode(String code) {
        if (code == null) return null;
        for (Item it : ITEMS) if (it.code.equals(code)) return it;
        return null;
    }

    static String sizeLabel(long bytes) {
        if (bytes <= 0) return "内置";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
    }
}

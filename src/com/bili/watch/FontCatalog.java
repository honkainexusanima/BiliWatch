package com.bili.watch;

/**
 * 在线字体清单：安装包里不塞字体文件，用到哪个下哪个。
 * 完整版取自「米游社手表版」GitHub 仓库 fonts/ 根目录的原始大字体，字形最全；精简版是按常用字重新子集化的小包。
 */
final class FontCatalog {

    static final class Item {
        final String name;
        final long size;
        final String sha256;
        final String url;
        /** 精简版：只留 GB2312 常用字与界面用字，约为完整版一半。 */
        final long liteSize;
        final String liteSha;
        final String liteUrl;

        Item(String name, long size, String sha256, String url,
             long liteSize, String liteSha, String liteUrl) {
            this.name = name;
            this.size = size;
            this.sha256 = sha256;
            this.url = url;
            this.liteSize = liteSize;
            this.liteSha = liteSha;
            this.liteUrl = liteUrl;
        }
    }

    static final Item[] ITEMS = new Item[]{
            new Item("原神", 11575332L, "0159a159c5c787ace60d9f4be0c4560821e5773ed2dad701bb2f1a648b4c7c11",
                    "https://aka.doubaocdn.com/s/2OJf5kl8xZ",
                    1181468L, "a6c0e7fa6624e1d15ebdff189cf74b0598ecc6178d4e9587dd34bdefb42e9a6f", "https://aka.doubaocdn.com/s/idYGmdLCix"),
            new Item("崩坏因缘精灵", 15022416L, "e17163b9967b0d08adda63824a5521c018d865bde91cf57a66048bba1ac8b114",
                    "https://aka.doubaocdn.com/s/WGlRhFVvUy",
                    1717864L, "72054971c39c7d7edabb8457b38489291d5f7df694ef918a0ccdd2d09ef82a26", "https://aka.doubaocdn.com/s/7WfKzrEGVw"),
            new Item("崩铁官方字幕", 8181016L, "bc0da1de2ac0440cf249573fb407eee1dc9d8338c65af6a8c23d219017fca6e9",
                    "https://aka.doubaocdn.com/s/g1hokAzBLk",
                    1978680L, "9627f566597a536e730ff92d37955fb96f7597f4dadbad7ff86bf632597dd105", "https://aka.doubaocdn.com/s/oOQYUIgN3m"),
            new Item("崩铁港澳台", 5253272L, "3cc8239c3d5564780164701b9041b4f45b715175421d378ea206bb53a6b73934",
                    "https://aka.doubaocdn.com/s/3Ug4E0cFjj",
                    681812L, "eab00c8cf6378a4cae74e76a72dd71bc9e772c846dd37339fbe87736052c2d5a", "https://aka.doubaocdn.com/s/QalAhol9G5"),
            new Item("崩铁游戏内建", 12089784L, "b299da998c03ef1e5b8ca306b50dcb37720215aace943c1eb762e7e85fc9e14d",
                    "https://aka.doubaocdn.com/s/PVucVTDQXb",
                    1078212L, "2392f20cfd216413eaced77d6d53455fe23bbccd5bbb0300588ebaee75d67bcc", "https://aka.doubaocdn.com/s/xk1JAfUP12"),
            new Item("星布谷地", 2084492L, "33b7c2b588ebeaa059e76ddcf883a66d64a32c6dce6e499d9aa1869444ae82b6",
                    "https://aka.doubaocdn.com/s/a4UoRA3te8",
                    1058160L, "38e6391764c1c72c27822264326aa2c38fbcc95458e5226d1aece6003c35a5aa", "https://aka.doubaocdn.com/s/p5Zoq5UA6D"),
            new Item("绝区零粗", 1925852L, "d2ac904501673027d6ca891abdcd346d2ae6527a713fcb477a151b47162185b2",
                    "https://aka.doubaocdn.com/s/XjymH4N44n",
                    985396L, "324d2fe28440a05dfe9c97b4d06af4786be2dc38d134e5bb0b980dbdea73caa5", "https://aka.doubaocdn.com/s/TLYpUM5TGR"),
            new Item("绝区零细", 1666768L, "7e02378ac53e9e79950ac9002d04a9a3238ebb502151634164ee04bcd841f4a4",
                    "https://aka.doubaocdn.com/s/bL8v5W87Tv",
                    859836L, "fd2996a73ff054f37eaaa1d2789a23abe08d2820c1a04583e9be9ba53c885628", "https://aka.doubaocdn.com/s/iZZ3NuyaXT"),
            new Item("学习强国", 9328664L, "41efcd1a542a8e3c3ecb19ea8cc1ef87ef8443f911f7920fa601d207e0c207e6",
                    "https://aka.doubaocdn.com/s/wgfWZNIQi1",
                    1416492L, "3fd5e7fb1281b4483ec06b22d6bf4d0b729407a696f8e7b0850231d8db019a9d", "https://aka.doubaocdn.com/s/ohnjQNyZwk")
    };

    private FontCatalog() {}
}

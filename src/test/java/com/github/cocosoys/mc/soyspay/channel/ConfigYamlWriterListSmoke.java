package com.github.cocosoys.mc.soyspay.channel;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link ConfigYamlWriter} 的 List 边界烟测（纯 JDK，不依赖 JUnit / Bukkit 运行时）。
 *
 * <p>复现场景（修复前必失败）：{@code desired} 里存在 List 值时，旧 {@code collect()}
 * 既不把它登记为 leaf 也不登记为 prefix，{@code merge()} 第 3 步会把
 * {@code whitelist:} 父节点行删掉，只留下孤立的 {@code - alpha} 条目行，
 * 生成的 config.yml 不再是合法 YAML。内联 {@code key: []} 与含冒号的列表项同理。</p>
 *
 * <p>运行（JDK 8）：
 * <pre>
 *   javac -encoding UTF-8 -cp target/classes -d target/test-classes \
 *         src/test/java/com/github/cocosoys/mc/soyspay/channel/ConfigYamlWriterListSmoke.java
 *   java -cp target/classes;target/test-classes \
 *         com.github.cocosoys.mc.soyspay.channel.ConfigYamlWriterListSmoke
 * </pre>
 * 注意 {@code ConfigYamlWriter#ofPlugin(JavaPlugin)} 的签名引用了 Bukkit 类，
 * 老 JVM 上如需严格校验类，请在 classpath 追加 spigot-api jar；运行本 main 不需要调用它。
 * </p>
 */
public final class ConfigYamlWriterListSmoke {

    private static boolean allOk = true;

    public static void main(String[] args) throws Exception {
        File tmp = File.createTempFile("soyspay-config-", ".yml");
        try {
            // 夹具：同时含多行 List、含冒号的列表项、内联空 List、密钥、注释、嵌套 Map
            String original = String.join("\n", Arrays.asList(
                    "# SOYSPay 配置文件（List 边界烟测夹具）",
                    "",
                    "notify:",
                    "  # 回调地址说明（注释必须保留）",
                    "  public-base-url: \"\"",
                    "",
                    "order:",
                    "  expire-seconds: 600",
                    "",
                    "# 白名单列表：验证 List 段不被破坏",
                    "whitelist:",
                    "  - alpha",
                    "  - \"bravo: with colon\"",
                    "",
                    "inline-empty: []",
                    "",
                    "channels:",
                    "  mock:",
                    "    enabled: true",
                    "    type: mock",
                    "    name: \"模拟支付\"",
                    "  example:",
                    "    enabled: false",
                    "    app-key: \"REAL_SECRET_123\""
            )) + "\n";
            Files.write(tmp.toPath(), original.getBytes(StandardCharsets.UTF_8));

            // desired：模拟前端 load → 编辑 → 整份 save 回传的 model
            Map<String, Object> desired = new LinkedHashMap<String, Object>();

            Map<String, Object> notify = new LinkedHashMap<String, Object>();
            notify.put("public-base-url", "https://pay.example.com/api/plugins/SOYSPay");
            desired.put("notify", notify);

            Map<String, Object> order = new LinkedHashMap<String, Object>();
            order.put("expire-seconds", Integer.valueOf(900));
            desired.put("order", order);

            desired.put("whitelist", Arrays.asList("alpha", "bravo: with colon"));
            desired.put("inline-empty", new ArrayList<String>());

            Map<String, Object> channels = new LinkedHashMap<String, Object>();
            Map<String, Object> mock = new LinkedHashMap<String, Object>();
            mock.put("enabled", Boolean.FALSE);
            mock.put("type", "mock");
            mock.put("name", "模拟支付（已改）");
            channels.put("mock", mock);
            Map<String, Object> example = new LinkedHashMap<String, Object>();
            example.put("enabled", Boolean.FALSE);
            example.put("app-key", ""); // 留空 = 不修改，密钥不可擦除
            channels.put("example", example);
            desired.put("channels", channels);

            ConfigYamlWriter.ofFile(tmp).merge(desired);

            String out = new String(Files.readAllBytes(tmp.toPath()), StandardCharsets.UTF_8);
            System.out.println("---------- MERGED config.yml ----------");
            System.out.println(out);
            System.out.println("---------- CHECKS ----------");

            check("注释保留(文件头)", out.contains("# SOYSPay 配置文件（List 边界烟测夹具）"));
            check("注释保留(段内)", out.contains("# 回调地址说明（注释必须保留）"));
            check("注释保留(List 段)", out.contains("# 白名单列表：验证 List 段不被破坏"));

            // —— List 边界核心断言（修复前这些会失败）——
            check("List 父节点 whitelist: 未被删除", count(out, "whitelist:") == 1);
            check("List 条目 - alpha 保留", out.contains("  - alpha"));
            check("含冒号的 List 条目保留", out.contains("  - \"bravo: with colon\""));
            check("内联空 List 保留", out.contains("inline-empty: []"));
            check("List 父节点位于条目之前",
                    out.indexOf("whitelist:") >= 0
                            && out.indexOf("whitelist:") < out.indexOf("  - alpha")
                            && out.indexOf("  - alpha") < out.indexOf("  - \"bravo: with colon\""));
            check("List 未被 toString 化", !out.contains("[alpha") && !out.contains("whitelist: ["));
            check("无孤立列表条目", noOrphanListItems(out));

            // —— 原有能力不能回归 ——
            check("密钥不擦除", out.contains("REAL_SECRET_123"));
            check("回调地址已更新", out.contains("https://pay.example.com/api/plugins/SOYSPay"));
            check("order.expire-seconds 已改", out.contains("expire-seconds: 900"));
            check("mock.enabled 已改", out.contains("    enabled: false"));
            check("mock.name 已改", out.contains("模拟支付（已改）"));
            check("路径无逆序(channels 节点唯一)", count(out, "\nchannels:") == 1);
            check("路径无逆序(mock 节点唯一)", count(out, "  mock:") == 1);

            System.out.println(allOk ? "SMOKE=PASS" : "SMOKE=FAIL");
            if (!allOk) {
                throw new AssertionError("ConfigYamlWriter List 边界烟测失败，详见上方 [FAIL] 项");
            }
        } finally {
            tmp.deleteOnExit();
        }
    }

    /** 每个 "- " 条目行之前必须存在一个缩进更小的 key: 节点行，否则即为孤立条目。 */
    private static boolean noOrphanListItems(String text) {
        int parentIndent = -1;
        for (String line : text.split("\n", -1)) {
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            int indent = 0;
            while (indent < line.length() && line.charAt(indent) == ' ') {
                indent++;
            }
            if (t.startsWith("- ")) {
                if (parentIndent < 0 || indent <= parentIndent) {
                    return false;
                }
            } else if (line.indexOf(':') >= 0) {
                parentIndent = indent;
            }
        }
        return true;
    }

    private static int count(String s, String sub) {
        int n = 0;
        int i = 0;
        while ((i = s.indexOf(sub, i)) >= 0) {
            n++;
            i += sub.length();
        }
        return n;
    }

    private static void check(String label, boolean ok) {
        System.out.println((ok ? "[PASS] " : "[FAIL] ") + label);
        if (!ok) {
            allOk = false;
        }
    }
}

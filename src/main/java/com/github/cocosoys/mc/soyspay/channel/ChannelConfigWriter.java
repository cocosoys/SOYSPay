package com.github.cocosoys.mc.soyspay.channel;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * config.yml 渠道段行级改写：保留全部注释与空行，只动指定 key 的值。
 *
 * <p>策略：按原始文本逐行读取 → 定位 {@code channels.<id>:} 块（缩进边界界定范围，
 * 不依赖固定行号）→ 在块内按 key 名匹配行，只替换冒号后的值部分
 * （保留原有引号风格：{@code "xxx"} 或无引号）→ 临时文件 + rename 原子落盘。</p>
 *
 * <p>使用场景：ERP 管理面 {@code PUT /erp/channel/{id}} 修改渠道配置。</p>
 */
public final class ChannelConfigWriter {

    private static final String CHANNEL_PREFIX = "  "; // 2 空格：渠道顶级键缩进
    private static final String FIELD_PREFIX = "    "; // 4 空格：字段缩进
    /** 支持改写的字段列表（按 config.yml 实际键名）。 */
    private static final String[] FIELD_ORDER = {"enabled", "name", "merchant-no", "app-key", "prepay-url"};

    private final File configFile;

    public ChannelConfigWriter(File configFile) {
        if (configFile == null) {
            throw new IllegalArgumentException("configFile null");
        }
        this.configFile = configFile;
    }

    public static ChannelConfigWriter ofPlugin(JavaPlugin plugin) {
        return new ChannelConfigWriter(new File(plugin.getDataFolder(), "config.yml"));
    }

    /**
     * 改写渠道配置：只覆盖非 null 字段；null 值跳过（表示「不修改」）。
     *
     * @param id          渠道标识
     * @param enabled     启用状态（null 不修改）
     * @param name        显示名（null 不修改）
     * @param merchantNo  商户号（null 不修改，空字符串设为 ""）
     * @param appKey      密钥（null/空字符串不修改——密钥不可擦除）
     * @param prepayUrl   预下单地址（null 不修改）
     * @return 实际改写的字段数（0 表示无变更或渠道块不存在）
     */
    public int update(String id, Boolean enabled, String name, String merchantNo,
                      String appKey, String prepayUrl) throws IOException {
        if (id == null || id.trim().isEmpty()) {
            return 0;
        }
        List<String> lines = readAll();
        int anchor = findChannelAnchor(lines, id);
        if (anchor < 0) {
            return 0; // 渠道块不存在，静默跳过（不创建新渠道块）
        }

        int blockEnd = findBlockEnd(lines, anchor);
        int changed = 0;

        // 按字段顺序在块内找行并替换
        Map<String, String[]> updates = new LinkedHashMap<String, String[]>();
        if (enabled != null) updates.put("enabled", new String[]{String.valueOf(enabled)});
        if (name != null) updates.put("name", new String[]{name});
        if (merchantNo != null) updates.put("merchant-no", new String[]{merchantNo});
        if (appKey != null && !appKey.isEmpty()) updates.put("app-key", new String[]{appKey});
        if (prepayUrl != null) updates.put("prepay-url", new String[]{prepayUrl});

        for (Map.Entry<String, String[]> e : updates.entrySet()) {
            String key = e.getKey();
            String newValue = e.getValue()[0];
            int fieldLine = findFieldLine(lines, anchor + 1, blockEnd, key);
            if (fieldLine >= 0) {
                String old = lines.get(fieldLine);
                String updated = replaceValue(old, key, newValue);
                if (!old.equals(updated)) {
                    lines.set(fieldLine, updated);
                    changed++;
                }
            } else {
                // 块内缺此字段：追加到块末尾（保留缩进）
                lines.add(blockEnd, FIELD_PREFIX + key + ": " + formatValue(newValue));
                blockEnd++;
                changed++;
            }
        }

        if (changed > 0) {
            writeAtomic(lines);
        }
        return changed;
    }

    // ===== 私有工具 =====

    /** 找渠道锚点行：{@code  <id>:} 2 空格缩进且 key 精确匹配。 */
    private static int findChannelAnchor(List<String> lines, String id) {
        String target = CHANNEL_PREFIX + id.trim().toLowerCase() + ":";
        // 同时兼容冒号后空格（YAML 允许）
        String alt = target + " ";
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            // 跳过空行和注释
            if (line.isEmpty() || line.startsWith("#")) continue;
            // 用原始缩进匹配，确保是 channels 块的顶级键
            String raw = lines.get(i);
            if (raw.equals(target) || raw.startsWith(alt)) {
                return i;
            }
        }
        return -1;
    }

    /** 找块结束行：下一个 2 空格缩进的行（不含当前锚点），或文件末尾。 */
    private static int findBlockEnd(List<String> lines, int anchor) {
        int end = anchor + 1;
        while (end < lines.size()) {
            String raw = lines.get(end);
            String trimmed = raw.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                end++;
                continue;
            }
            // 下一个顶级键：2 空格缩进且非注释空行
            if (raw.startsWith(CHANNEL_PREFIX)
                    && !raw.startsWith(FIELD_PREFIX)
                    && !trimmed.startsWith("#")) {
                break;
            }
            end++;
        }
        return end;
    }

    /** 在 [from, to) 区间内找指定字段行。 */
    private static int findFieldLine(List<String> lines, int from, int to, String key) {
        String prefix = FIELD_PREFIX + key + ":";
        String prefixAlt = prefix + " ";
        for (int i = from; i < to && i < lines.size(); i++) {
            String raw = lines.get(i);
            if (raw.startsWith(prefix) || raw.startsWith(prefixAlt)) {
                return i;
            }
        }
        return -1;
    }

    /** 替换一行的 value 部分，保留原有引号风格。 */
    private static String replaceValue(String line, String key, String newValue) {
        // 定位冒号
        int colonIdx = line.indexOf(':');
        if (colonIdx < 0) {
            return line; // 畸形行，不动
        }
        // value 部分（冒号后，跳过可能的一个空格）
        int valueStart = colonIdx + 1;
        if (valueStart < line.length() && line.charAt(valueStart) == ' ') {
            valueStart++;
        }
        String oldValue = line.substring(valueStart);

        // 判断原引号风格
        boolean quotedDouble = oldValue.startsWith("\"");
        boolean quotedSingle = oldValue.startsWith("'");

        String formatted = formatValue(newValue);
        if (quotedDouble) {
            // 保留双引号：转义值内的双引号
            String escaped = newValue == null ? "" : newValue.replace("\\", "\\\\").replace("\"", "\\\"");
            return line.substring(0, valueStart) + "\"" + escaped + "\"";
        } else if (quotedSingle) {
            // 保留单引号
            String escaped = newValue == null ? "" : newValue.replace("'", "''");
            return line.substring(0, valueStart) + "'" + escaped + "'";
        } else {
            // 无引号：按值类型决定是否加引号
            return line.substring(0, valueStart) + formatted;
        }
    }

    /** 格式化值：布尔/数字直接输出，字符串带引号（空字符串也加引号）。 */
    private static String formatValue(String v) {
        if (v == null) return "\"\"";
        if (v.equals("true") || v.equals("false")) return v;
        // 纯数字不加引号
        if (v.matches("-?\\d+(\\.\\d+)?")) return v;
        // 包含 YAML 特殊字符或为空 → 加双引号
        if (v.isEmpty() || v.contains(":") || v.contains("#") || v.contains("\n")
                || v.contains(" ") || v.startsWith("-") || v.startsWith("?")) {
            return "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
        return v;
    }

    private List<String> readAll() throws IOException {
        List<String> lines = new ArrayList<String>();
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8));
            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
            }
        } finally {
            if (br != null) {
                try { br.close(); } catch (IOException ignored) {}
            }
        }
        return lines;
    }

    private void writeAtomic(List<String> lines) throws IOException {
        File tmp = new File(configFile.getParentFile(), configFile.getName() + ".tmp");
        Writer w = null;
        try {
            w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                w.write(lines.get(i));
                if (i < lines.size() - 1) {
                    w.write('\n');
                }
            }
            w.flush();
        } finally {
            if (w != null) {
                try { w.close(); } catch (IOException ignored) {}
            }
        }
        // 原子替换
        if (!tmp.renameTo(configFile)) {
            // Windows 可能文件被占用，先删再重命名
            if (configFile.exists() && !configFile.delete()) {
                throw new IOException("无法替换 config.yml（文件可能被占用）");
            }
            if (!tmp.renameTo(configFile)) {
                throw new IOException("无法替换 config.yml");
            }
        }
    }
}

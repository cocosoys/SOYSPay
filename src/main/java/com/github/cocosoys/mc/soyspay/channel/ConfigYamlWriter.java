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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 配置文件的「行级、保留注释」合并写入器。
 *
 * <p>把前端编辑后的嵌套 {@link Map} 合并回 {@code config.yml}：仅改写/新增涉及的 key 行，
 * 删除前端移除的叶子 key，并<b>保留其余所有行</b>（注释、空行、缩进风格、未触及的段）。
 * 与 {@link ChannelConfigWriter} 同源思路（逐行处理 + 临时文件 rename 原子落盘），但更通用：
 * 支持任意 dotted path（{@code notify.public-base-url} / {@code channels.mock.enabled}）的
 * 更新、新增与删除。</p>
 *
 * <p>List 支持边界：能<b>原样保留</b>磁盘上已有的 List 段（含 {@code key:} 父节点行、
 * {@code - item} 条目行、以及 {@code key: []} 内联形态），但<b>不新增、不改写</b> List 值
 * ——{@code desired} 里的 List 路径只登记为「保留路径」，不参与替换或插入。
 * 这样即使将来 config.yml 增加白名单之类的列表配置，保存也不会把父节点行删掉而产生
 * 孤立的 {@code - item} 行（那会直接破坏 YAML 结构）。</p>
 */
public final class ConfigYamlWriter {

    /** config.yml 每级缩进空格数。 */
    private static final int INDENT = 2;

    private final File configFile;

    public ConfigYamlWriter(File configFile) {
        if (configFile == null) {
            throw new IllegalArgumentException("configFile null");
        }
        this.configFile = configFile;
    }

    public static ConfigYamlWriter ofPlugin(JavaPlugin plugin) {
        return new ConfigYamlWriter(new File(plugin.getDataFolder(), "config.yml"));
    }

    public static ConfigYamlWriter ofFile(File file) {
        return new ConfigYamlWriter(file);
    }

    /**
     * 把 desired 合并进文件：更新已存在的标量、新增缺失的 key、删除前端移除的叶子 key。
     * 全程保留注释与无关行。desired 为 null 时直接返回（视为无操作）。
     */
    @SuppressWarnings("unchecked")
    public void merge(Map<String, Object> desired) throws IOException {
        if (desired == null) {
            return;
        }
        List<String> lines = readAll();

        // 1) 解析原文件：每行记录 dotted path + 是否为标量 leaf
        List<Rec> recs = parse(lines);
        Set<String> originalPaths = new HashSet<String>();
        for (Rec r : recs) {
            if (r.key != null) {
                originalPaths.add(r.path);
            }
        }

        // 2) 收集 desired 的叶子 path、所有前缀（祖先）path、以及 List 值所在 path
        Set<String> desiredLeaves = new HashSet<String>();
        Set<String> desiredPrefixes = new HashSet<String>();
        Set<String> desiredLists = new HashSet<String>();
        collect(desired, "", desiredLeaves, desiredPrefixes, desiredLists);

        // 2.1) 原样保留集合：
        //  a) List 路径——父节点行与其条目行都不能动，否则 YAML 结构会被写坏；
        //  b) 密钥字段——前端回传空串 = 「不修改」，保留磁盘上的密钥。
        //     与 ChannelConfigWriter 的「appKey 空=不改、密钥不擦除」约定一致；
        //     读取端 SoysPayConfigServiceImpl 会把这些字段脱敏为空串。
        Set<String> keepOriginal = new HashSet<String>(desiredLists);
        for (String leaf : desiredLeaves) {
            if (isSecretPath(leaf) && isBlank(scalarAt(desired, leaf))) {
                keepOriginal.add(leaf);
            }
        }

        // 3) 删除 + 更新：从原行出发，丢弃不需要的、改写需要的值
        List<String> out = new ArrayList<String>();
        for (Rec r : recs) {
            if (r.key == null) { // 注释 / 空行 / 非 kv 行：原样保留
                out.add(r.raw);
                continue;
            }
            if (r.hasValue) {
                if (keepOriginal.contains(r.path)) {
                    out.add(r.raw); // 密钥留空：既不擦除也不改写
                    continue;
                }
                if (!desiredLeaves.contains(r.path)) {
                    continue; // 删除：前端已移除的叶子
                }
                Object v = scalarAt(desired, r.path);
                out.add(replaceValue(r.raw, r.key, stringify(v)));
            } else {
                if (!desiredPrefixes.contains(r.path)) {
                    continue; // 删除：整段被移除（其后裔已不在 desiredPrefixes）
                }
                out.add(r.raw); // 保留 map 节点行
            }
        }

        // 4) 新增：desired 中不存在于原文件的新 key（含其缺失的祖先节点）
        for (String leaf : desiredLeaves) {
            if (keepOriginal.contains(leaf) || originalPaths.contains(leaf)) {
                continue;
            }
            insertPath(out, leaf, scalarAt(desired, leaf));
        }

        writeAtomic(out);
    }

    // ============================================================
    //  解析与路径工具
    // ============================================================

    /** 单行解析记录。 */
    private static final class Rec {
        final int indent;
        final String key;   // 非 kv 行为 null
        final String path;  // dotted path；非 kv 行为 null
        final boolean hasValue;
        final String raw;

        Rec(int indent, String key, String path, boolean hasValue, String raw) {
            this.indent = indent;
            this.key = key;
            this.path = path;
            this.hasValue = hasValue;
            this.raw = raw;
        }
    }

    /** 把原始行列表解析为带路径的记录（注释/空行 key=null）。 */
    private static List<Rec> parse(List<String> lines) {
        List<Rec> recs = new ArrayList<Rec>(lines.size());
        Deque<String[]> stack = new ArrayDeque<String[]>(); // [indentStr, key]
        for (String raw : lines) {
            int indent = leadingSpaces(raw);
            String trimmed = raw.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                recs.add(new Rec(indent, null, null, false, raw));
                continue;
            }
            // 列表条目行（含 "- url: xxx" 这种带冒号的）一律按非 kv 行原样保留，
            // 否则会被当成 leaf 参与 desiredLeaves 比对而误删，破坏 List 段结构。
            if (trimmed.startsWith("- ")) {
                recs.add(new Rec(indent, null, null, false, raw));
                continue;
            }
            int colon = raw.indexOf(':');
            if (colon < 0) {
                recs.add(new Rec(indent, null, null, false, raw));
                continue;
            }
            String key = raw.substring(0, colon).trim();
            String valuePart = raw.substring(colon + 1).trim();
            while (!stack.isEmpty() && Integer.parseInt(stack.peek()[0]) >= indent) {
                stack.pop();
            }
            StringBuilder pathB = new StringBuilder();
            // ArrayDeque.push() 压在头部：正向迭代是「深层→浅层」，必须用 descendingIterator
            // 反向迭代才是「浅层→深层」，否则会拼出 mock.channels.enabled 这类错误路径。
            Iterator<String[]> it = stack.descendingIterator();
            while (it.hasNext()) {
                String[] e = it.next();
                if (pathB.length() > 0) {
                    pathB.append('.');
                }
                pathB.append(e[1]);
            }
            if (pathB.length() > 0) {
                pathB.append('.');
            }
            pathB.append(key);
            boolean hasValue = !valuePart.isEmpty();
            recs.add(new Rec(indent, key, pathB.toString(), hasValue, raw));
            // 仅当是 map 节点（无值）时才作为后续子键的父级入栈
            if (!hasValue) {
                stack.push(new String[]{String.valueOf(indent), key});
            }
        }
        return recs;
    }

    /** 收集 desired 的叶子 path、所有祖先 path，以及 List 值所在 path（只保留、不改写）。 */
    @SuppressWarnings("unchecked")
    private static void collect(Object node, String prefix, Set<String> leaves,
                                Set<String> prefixes, Set<String> lists) {
        if (!(node instanceof Map)) {
            if (!prefix.isEmpty()) {
                leaves.add(prefix);
                prefixes.add(prefix);
            }
            return;
        }
        if (!prefix.isEmpty()) {
            prefixes.add(prefix); // 该 map 节点自身是某叶子/子节点的前缀
        }
        for (Map.Entry<String, Object> e : ((Map<String, Object>) node).entrySet()) {
            String childPath = prefix.isEmpty() ? e.getKey() : prefix + "." + e.getKey();
            if (e.getValue() instanceof Map) {
                collect(e.getValue(), childPath, leaves, prefixes, lists);
            } else if (e.getValue() instanceof List) {
                // prefixes 保住 `key:` 节点行；lists 保住 `key: []` 内联行（hasValue=true）。
                // 刻意不进 leaves：否则会被 replaceValue 写成 "[a, b]" 或被 insertPath 重复插入。
                prefixes.add(childPath);
                lists.add(childPath);
            } else {
                leaves.add(childPath);
                prefixes.add(childPath);
            }
        }
    }

    /** 沿 path 取标量值（不存在返回 null）。 */
    @SuppressWarnings("unchecked")
    private static Object scalarAt(Map<String, Object> node, String path) {
        String[] segs = path.split("\\.");
        Object cur = node;
        for (String s : segs) {
            if (!(cur instanceof Map)) {
                return null;
            }
            cur = ((Map<String, Object>) cur).get(s);
        }
        return cur;
    }

    // ============================================================
    //  插入（新增 key 及其缺失的祖先节点）
    // ============================================================

    /** 在 out 中确保 path 存在：先补齐缺失的祖先节点，再插入叶子行。 */
    private static void insertPath(List<String> out, String path, Object value) {
        String[] segs = path.split("\\.");
        StringBuilder acc = new StringBuilder();
        for (int i = 0; i < segs.length - 1; i++) {
            if (acc.length() > 0) {
                acc.append('.');
            }
            acc.append(segs[i]);
            String ancestor = acc.toString();
            if (!containsNode(out, ancestor)) {
                insertNode(out, ancestor);
            }
        }
        insertLeaf(out, path, value);
    }

    /** out 中是否已存在指定路径的 map 节点行。 */
    private static boolean containsNode(List<String> out, String path) {
        for (Rec r : parse(out)) {
            if (r.key != null && !r.hasValue && r.path.equals(path)) {
                return true;
            }
        }
        return false;
    }

    /** 插入一个 map 节点行（无值）。 */
    private static void insertNode(List<String> out, String nodePath) {
        String parent = parentOf(nodePath);
        String key = lastSeg(nodePath);
        if (parent.isEmpty()) {
            out.add(key + ":"); // 顶层节点，追加到文件末尾
            return;
        }
        int pIdx = nodeIndex(out, parent);
        if (pIdx < 0) {
            out.add(key + ":"); // 兜底：找不到父节点则追加
            return;
        }
        int pIndent = leadingSpaces(out.get(pIdx));
        int end = blockEndIndex(out, pIdx, pIndent);
        out.add(end, spaces(pIndent + INDENT) + key + ":");
    }

    /** 插入一个标量叶子行（带值）。 */
    private static void insertLeaf(List<String> out, String path, Object value) {
        String parent = parentOf(path);
        String key = lastSeg(path);
        String line = spaces(0) + key + ": " + formatValue(stringify(value));
        if (parent.isEmpty()) {
            out.add(line); // 顶层 key，追加到文件末尾
            return;
        }
        int pIdx = nodeIndex(out, parent);
        if (pIdx < 0) {
            out.add(line); // 兜底
            return;
        }
        int pIndent = leadingSpaces(out.get(pIdx));
        int end = blockEndIndex(out, pIdx, pIndent);
        out.add(end, spaces(pIndent + INDENT) + key + ": " + formatValue(stringify(value)));
    }

    /** 节点行在 out 中的索引（找不到返回 -1）。 */
    private static int nodeIndex(List<String> out, String path) {
        List<Rec> recs = parse(out);
        for (int i = 0; i < recs.size(); i++) {
            Rec r = recs.get(i);
            if (r.key != null && !r.hasValue && r.path.equals(path)) {
                return i;
            }
        }
        return -1;
    }

    /** 从 fromIdx 向下扫描，返回父块结束位置（下一个缩进 <= parentIndent 的行，或末尾）。 */
    private static int blockEndIndex(List<String> out, int fromIdx, int parentIndent) {
        int i = fromIdx + 1;
        while (i < out.size()) {
            if (leadingSpaces(out.get(i)) <= parentIndent) {
                return i;
            }
            i++;
        }
        return out.size();
    }

    private static String parentOf(String path) {
        int idx = path.lastIndexOf('.');
        return idx < 0 ? "" : path.substring(0, idx);
    }

    private static String lastSeg(String path) {
        int idx = path.lastIndexOf('.');
        return idx < 0 ? path : path.substring(idx + 1);
    }

    // ============================================================
    //  值格式化（复用 ChannelConfigWriter 思路，保留引号风格）
    // ============================================================

    /** 替换一行的 value 部分，保留原有引号风格。 */
    private static String replaceValue(String line, String key, String newValue) {
        int colonIdx = line.indexOf(':');
        if (colonIdx < 0) {
            return line;
        }
        int valueStart = colonIdx + 1;
        if (valueStart < line.length() && line.charAt(valueStart) == ' ') {
            valueStart++;
        }
        String oldValue = line.substring(valueStart);
        boolean quotedDouble = oldValue.startsWith("\"");
        boolean quotedSingle = oldValue.startsWith("'");
        if (quotedDouble) {
            String escaped = newValue == null ? "" : newValue.replace("\\", "\\\\").replace("\"", "\\\"");
            return line.substring(0, valueStart) + "\"" + escaped + "\"";
        } else if (quotedSingle) {
            String escaped = newValue == null ? "" : newValue.replace("'", "''");
            return line.substring(0, valueStart) + "'" + escaped + "'";
        } else {
            return line.substring(0, valueStart) + formatValue(newValue);
        }
    }

    /** 把任意标量对象转成字符串。 */
    private static String stringify(Object v) {
        if (v == null) {
            return "";
        }
        return String.valueOf(v);
    }

    /**
     * 敏感字段名判定：这些字段读取时脱敏为空串，写回时空串表示「不修改」。
     * 公开给 {@code SoysPayConfigServiceImpl} 复用，避免两处各写一份名单。
     */
    public static boolean isSecretKey(String key) {
        if (key == null) {
            return false;
        }
        String k = key.toLowerCase(Locale.ROOT).trim();
        return k.equals("app-key") || k.equals("appkey") || k.equals("app-secret")
                || k.equals("app_secret") || k.equals("secret") || k.equals("password")
                || k.equals("token") || k.equals("private-key") || k.endsWith("-app-key");
    }

    private static boolean isSecretPath(String path) {
        return isSecretKey(lastSeg(path));
    }

    private static boolean isBlank(Object v) {
        return v == null || String.valueOf(v).trim().isEmpty();
    }

    /** 格式化值：布尔/数字直接输出，字符串带引号（空字符串也加引号）。 */
    private static String formatValue(String v) {
        if (v == null) {
            return "\"\"";
        }
        if (v.equals("true") || v.equals("false")) {
            return v;
        }
        if (v.matches("-?\\d+(\\.\\d+)?")) {
            return v;
        }
        if (v.isEmpty() || v.contains(":") || v.contains("#") || v.contains("\n")
                || v.contains(" ") || v.startsWith("-") || v.startsWith("?")) {
            return "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
        }
        return v;
    }

    // ============================================================
    //  文件读写（UTF-8 + 原子 rename）
    // ============================================================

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
                try {
                    br.close();
                } catch (IOException ignored) {
                }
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
                try {
                    w.close();
                } catch (IOException ignored) {
                }
            }
        }
        if (!tmp.renameTo(configFile)) {
            if (configFile.exists() && !configFile.delete()) {
                throw new IOException("无法替换配置文件（文件可能被占用）");
            }
            if (!tmp.renameTo(configFile)) {
                throw new IOException("无法替换配置文件");
            }
        }
    }

    private static int leadingSpaces(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private static String spaces(int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(' ');
        }
        return sb.toString();
    }
}

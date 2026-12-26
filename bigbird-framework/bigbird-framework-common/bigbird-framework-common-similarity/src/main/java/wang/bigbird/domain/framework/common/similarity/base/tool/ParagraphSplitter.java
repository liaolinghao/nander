/*
 * Copyright (c) 2026 廖凌浩 / 鸟域
 *
 * Licensed under the Mulan PSL v2.
 * You can use this software according to the terms and conditions of the Mulan PSL v2.
 * You may obtain a copy of Mulan PSL v2 at:
 *          http://license.coscl.org.cn/MulanPSL2
 * THIS SOFTWARE IS PROVIDED ON AN "AS IS" BASIS, WITHOUT WARRANTIES OF ANY KIND,
 * EITHER EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO NON-INFRINGEMENT,
 * MERCHANTABILITY OR FIT FOR A PARTICULAR PURPOSE.
 * See the Mulan PSL v2 for more details.
 */
package wang.bigbird.domain.framework.common.similarity.base.tool;

import lombok.extern.slf4j.Slf4j;
import wang.bigbird.domain.framework.core.base.constant.CommonConstants;
import wang.bigbird.domain.framework.core.base.util.StringUtils;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 段落切句器（保留标点，中英文混合）
 * <p>
 * 分层：按行 → 去列表标记 → 句末标点切分（含引号/括号闭合判断）→ 超长兜底。
 * <p>
 * 超长兜底原因：前面的句末标点切分是“理想情况”的切分策略，但真实文本经常没有可靠句末标点或闭合判断导致切分点迟迟不出现。
 * 若不兜底，某个“句子”可能退化成整段甚至超长文本，句子级相似度比较就失去意义，并带来性能与稳定性问题。
 *
 * @author Bigbird
 */
@Slf4j
public final class ParagraphSplitter {

    /**
     * 行分隔符
     */
    private static final Pattern LINE_BREAK = Pattern.compile("[\\r\\n]+");

    /**
     * 句末标点：中文句号/叹号/问号、英文叹号/问号、省略号
     */
    public static final String SENTENCE_END_PUNCTUATION = "。！？!?…";

    /**
     * 英文缩写白名单（含内部点的写法）
     */
    private static final Set<String> ABBREVIATIONS = new HashSet<>(Arrays.asList(
            // 称谓
            "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st",
            "capt", "sgt", "col", "lt", "gov", "pres", "supt",
            // 学位（无点形式；带点形式由 ACRONYM_PATTERN 覆盖）
            "phd", "md", "ba", "ma", "bsc", "msc", "mba", "esq",
            // 拉丁/学术
            "etc", "vs", "viz", "cf", "al", "ibid", "eg", "ie",
            // 出版/引用
            "fig", "figs", "vol", "vols", "no", "nos", "pp",
            "ed", "eds", "chap", "para", "approx",
            // 机构/商业
            "inc", "ltd", "corp", "llc", "plc", "bros",
            "dept", "univ", "intl", "natl",
            // 地址
            "ave", "blvd", "rd", "apt", "mt", "ft"));

    /**
     * dotted 缩写模式：字母段(1~3).字母段(1~3)...
     * 覆盖 e.g / i.e / u.s / a.m / p.m / ph.d / u.s.a / n.b 等任意带点缩写；
     * 段长限 1~3，避免误保护 example.com 之类域名前缀。
     */
    private static final Pattern ACRONYM_PATTERN =
            Pattern.compile("[a-z]{1,3}(\\.[a-z]{1,3})+");

    /**
     * URL / 邮箱 / 裸域名识别（在提取出的 token 内匹配）：
     * 1. 带协议或 www 前缀的 URL；
     * 2. 邮箱；
     * 3. 裸域名（常见 TLD 白名单，尾部加边界防止 example.common 误匹配 com）。
     * TLD 列表按语料实际分布增删。
     */
    private static final Pattern URL_PATTERN = Pattern.compile(
            "(?:https?://|www\\.)[a-z0-9\\-._~:/?#@!$&*+,;=%]+"
                    + "|[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}"
                    + "|(?:[a-z0-9-]+\\.)+(?:com|cn|net|org|edu|gov|io|co|cc|top|xyz|info|biz|me|tv|vip|site|online|tech|club|shop|app|dev|ai|uk|jp|de|fr|ru|us|hk|tw|sg|au|ca|kr|in|it|es|nl|se|ch|br|mx|nz|za)(?![a-z0-9-])",
            Pattern.CASE_INSENSITIVE);

    /**
     * 二级兜底切分长度上限
     */
    private static final int MAX_SEGMENT_LEN = 200;

    /**
     * 二级切分涉及的标点符号
     */
    private static final Pattern SECONDARY = Pattern.compile("[，,、：:；;]+");

    private ParagraphSplitter() {
    }

    public static List<String> split(String paragraph) {
        if (StringUtils.isBlank(paragraph)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (String rawLine : LINE_BREAK.split(paragraph.trim())) {
            String line = StringUtils.stripListMarker(rawLine.trim());
            if (StringUtils.isBlank(line)) {
                continue;
            }
            for (String sentence : splitSentences(line)) {
                addWithFallback(result, sentence);
            }
        }
        return result;
    }

    /**
     * 段落切分流程中的一级句末切分（保留标点符号）
     *
     * @param line 行文本
     * @return 按句末标点符号切分出的语句集合
     */
    private static List<String> splitSentences(String line) {
        int n = line.length();
        int[] depthAfter = computeDepths(line);
        List<String> out = new ArrayList<>();
        int start = 0;
        int i = 0;
        while (i < n) {
            char c = line.charAt(i);
            if (!isEndCandidate(c, line, i)) {
                i++;
                continue;
            }
            int before = (i == 0) ? 0 : depthAfter[i - 1];
            boolean boundary;
            if (before == 0) {
                // 不在成对符号内，直接可切
                boundary = true;
            } else {
                // 在引号/括号内：仅当紧跟闭合符号、且闭合后深度归零，才算句末
                int j = i + 1;
                boundary = j < n && isClosing(line.charAt(j)) && depthAfter[j] == 0;
            }
            if (!boundary) {
                i++;
                continue;
            }
            // 吞并紧随其后的连续句末标点与闭合符号
            int end = i + 1;
            while (end < n) {
                char nc = line.charAt(end);
                if (SENTENCE_END_PUNCTUATION.indexOf(nc) >= 0 || CommonConstants.DOT.indexOf(nc) >= 0 || isClosing(nc)) {
                    end++;
                } else {
                    break;
                }
            }
            String sentence = line.substring(start, end).trim();
            if (StringUtils.isNotBlank(sentence)) {
                out.add(sentence);
            }
            start = end;
            i = end;
        }
        if (start < n) {
            String tail = line.substring(start).trim();
            if (StringUtils.isNotBlank(tail)) {
                out.add(tail);
            }
        }
        return out;
    }

    /**
     * 预先算出字符串里每个位置“正处于几层括号 / 引号包裹之中”，为后续分句提供“这里能不能切“的依据。
     * 它是分句器的防误切基础设施
     * 分句时如果只看句号、问号、叹号，会把成对符号内部的句子切碎：
     * 他说（今天下雨。明天放晴。）所以改期了。
     * 正确切分应该只有一处 ——"所以改期了。"之后。
     * 括号里的 "今天下雨。" 是引语或者补充说明的一部分，不能独立成句。
     * 该方法就是用来识别 "这个句号是否在括号或者引号里面的。
     *
     * @param s 待计算字符串
     * @return 处理完的第 k 个字符之后，当前未闭合的开符号还有几层，后续分句逻辑只需一条规则：`depthAfter[k] == 0` 处的句末标点才是候选切点。
     */
    private static int[] computeDepths(String s) {
        int n = s.length();
        int[] depthAfter = new int[n];
        int d = 0;
        boolean isOpenQuote = false;
        for (int k = 0; k < n; k++) {
            char c = s.charAt(k);
            if (CommonConstants.OPEN_BRACKETS.indexOf(c) >= 0 || CommonConstants.OPEN_QUOTES.indexOf(c) >= 0) {
                d++;
            } else if (CommonConstants.CLOSE_BRACKETS.indexOf(c) >= 0 || CommonConstants.CLOSE_QUOTES.indexOf(c) >= 0) {
                if (d > 0) {
                    d--;
                }
            } else if (CommonConstants.DOUBLE_QUOTES.indexOf(c) >= 0) {
                // 英文直引号同字符，用奇偶切换
                if (isOpenQuote) {
                    if (d > 0) {
                        d--;
                    }
                    isOpenQuote = false;
                } else {
                    d++;
                    isOpenQuote = true;
                }
            }
            depthAfter[k] = d;
        }
        return depthAfter;
    }

    /**
     * 判断某字符是否可能构成一级句末边界
     *
     * @param c    字符
     * @param text 包含字符的文本
     * @param i    字符在文本中的索引位置
     * @return 字符是否可能构成一级句末边界
     */
    private static boolean isEndCandidate(char c, String text, int i) {
        if (SENTENCE_END_PUNCTUATION.indexOf(c) >= 0) {
            return true;
        }
        if (CommonConstants.DOT.indexOf(c) >= 0) {
            if (isProtectedDot(text, i)) {
                return false;
            }
            // 句末英文点：位于文末，或点后是空白/闭合符号
            if (i + 1 >= text.length()) {
                return true;
            }
            char nx = text.charAt(i + 1);
            return Character.isWhitespace(nx) || isClosing(nx);
        }
        return false;
    }

    /**
     * 判断英文句点是否受保护（不切）。
     * 处理范围（按优先级）：
     * 1. 英文省略号：属于连续点串（.. 或 ...）的点；
     * 2. 小数点 / 版本号：点两侧均为数字（3.14 / 1.2.3 / v1.2）；
     * 3. URL / 邮箱 / 裸域名内部的点（example.com / john.doe@qq.com / https://a.b/c）；
     * 仅保护链接内部的点，链接后兼作句号的尾点仍放行切分；
     * 4. 白名单缩写、dotted 模式缩写（e.g. / U.S.A.）、单字母人名缩写（J. K.，排除 I/A）、
     * 缩写链兜底（前前字符是点且紧邻大写字母）。
     * 已知取舍：
     * - no./st. 等同形普通词句末点会被保护（漏切），由超长兜底强切救回；
     * - URL 后无空格直接接英文句子时（example.com/path.Next），尾点可能被 URL 吞掉（漏切）。
     *
     * @param text     原始文本
     * @param dotIndex 英文句点索引位置
     * @return 是否是受保护的英文句点
     */
    private static boolean isProtectedDot(String text, int dotIndex) {
        // 0 是 "惰性" 哨兵值
        char prev = dotIndex > 0 ? text.charAt(dotIndex - 1) : 0;
        char next = dotIndex + 1 < text.length() ? text.charAt(dotIndex + 1) : 0;
        // 1. 省略号：与前后任一点相连即为点串成员（etc.. 的后续点也在此受保护）
        if (CommonConstants.DOT.indexOf(prev) >= 0 || CommonConstants.DOT.indexOf(next) >= 0) {
            return true;
        }
        // 2. 小数点 / 版本号：两侧均为数字（3.14 / 1.2.3 / v1.2 的内部点）
        if (StringUtils.isDigit(prev) && StringUtils.isDigit(next)) {
            return true;
        }
        // 3. URL / 邮箱 / 域名内部的点：两侧须为字母或数字（排除尾点兼句号的情形）
        if (StringUtils.isLetterOrDigit(prev)
                && StringUtils.isLetterOrDigit(next)
                && isInsideUrlOrEmail(text, dotIndex)) {
            return true;
        }
        // 4. 点前非英文字母：数字（小数）、点（省略号）、中文等，不属缩写保护范围，提前短路
        if (!StringUtils.isLetter(prev)) {
            return false;
        }
        // 向前取词：只认 ASCII 字母和点，遇中文/空格/数字即停
        int start = dotIndex - 1;
        while (start >= 0
                && (StringUtils.isLetter(text.charAt(start)) || CommonConstants.DOT.indexOf(text.charAt(start)) >= 0)) {
            start--;
        }
        String word = text.substring(start + 1, dotIndex).toLowerCase(Locale.ROOT);
        // 剥离尾部残留点（etc.. 连续点场景取词会带尾点）
        while (!word.isEmpty() && CommonConstants.DOT.indexOf(word.charAt(word.length() - 1)) >= 0) {
            word = word.substring(0, word.length() - 1);
        }
        if (word.isEmpty()) {
            return false;
        }
        // 5. 单字母人名缩写：J. / K.（排除 So am I. 的 I 和冠词 A）
        if (word.length() == 1 && Character.isUpperCase(prev)
                && !"i".equals(word) && !"a".equals(word)
                && (start < 0 || !StringUtils.isLetter(text.charAt(start)))) {
            return true;
        }
        // 6. 白名单 + dotted 模式
        if (ABBREVIATIONS.contains(word) || ACRONYM_PATTERN.matcher(word).matches()) {
            return true;
        }
        // 7. 缩写链兜底：前前字符是点且紧邻大写字母（如 ABCD.X. 模式外长段链）
        return Character.isUpperCase(prev) && dotIndex >= 2
                && CommonConstants.DOT.indexOf(text.charAt(dotIndex - 2)) >= 0;
    }

    /**
     * 判断 dotIndex 是否位于 URL / 邮箱 / 域名匹配区的内部（不含匹配区末尾字符）。
     * 先向两侧提取 URL token（遇空白/中文即停），再在 token 内做正则定位，
     * 通过绝对偏移换算确保只保护链接内部的点。
     *
     * @param text     原始文本
     * @param dotIndex 英文句点索引位置
     * @return 是否位于 URL / 邮箱 / 域名匹配区的内部
     */
    private static boolean isInsideUrlOrEmail(String text, int dotIndex) {
        int left = dotIndex;
        while (left > 0 && StringUtils.isUrlTokenChar(text.charAt(left - 1))) {
            left--;
        }
        int right = dotIndex;
        int n = text.length();
        while (right < n && StringUtils.isUrlTokenChar(text.charAt(right))) {
            right++;
        }
        String token = text.substring(left, right);
        Matcher m = URL_PATTERN.matcher(token);
        while (m.find()) {
            int absStart = left + m.start();
            int absEnd = left + m.end();
            // 点在匹配区内部（不是最后一个字符）才保护：example.com. 的尾点不落入任何匹配区内部
            if (dotIndex > absStart && dotIndex < absEnd - 1) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断是否为闭合结尾符
     *
     * @param c 字符
     * @return 是否为闭合结尾符
     */
    private static boolean isClosing(char c) {
        return CommonConstants.CLOSE_BRACKETS.indexOf(c) >= 0 || CommonConstants.CLOSE_QUOTES.indexOf(c) >= 0 || CommonConstants.DOUBLE_QUOTES.indexOf(c) >= 0;
    }


    /**
     * 段落切分流程中的二级兜底：当一级（句末标点切分）产出的句子仍然超过 MAX_SEGMENT_LEN 时，
     * 用它在句内继续切，保证每个输出片段不超过 MAX_SEGMENT_LEN 个 UTF-16 单元。
     *
     * @param out      存放切分语句结果的集合
     * @param sentence 需要进一步切分的语句
     */
    private static void addWithFallback(List<String> out, String sentence) {
        String rest = sentence;
        while (StringUtils.isNotEmpty(rest)) {
            if (rest.length() <= MAX_SEGMENT_LEN) {
                String tail = rest.trim();
                if (StringUtils.isNotEmpty(tail)) {
                    // 防空串混入
                    out.add(tail);
                }
                return;
            }
            int cut = findSecondaryCut(rest);
            if (cut <= 0) {
                cut = StringUtils.cutPointSafeIndex(rest, MAX_SEGMENT_LEN);
                cut = avoidSplittingWord(rest, cut);
            }
            String head = rest.substring(0, cut).trim();
            if (StringUtils.isNotEmpty(head)) {
                out.add(head);
            }
            rest = rest.substring(cut).trim();
        }
    }

    /**
     * 若切点落在 [A-Za-z0-9] 之间（即切断英文单词或数字），
     * 回退到切点前最近的空白字符处（切在空白之前，保证 head/rest 都不含前后空格）。
     * 若找不到空白，保持原切点，继续硬切。
     */
    private static int avoidSplittingWord(String s, int cut) {
        if (cut <= 1 || cut >= s.length()) {
            return cut;
        }
        // 切点是否危险，取决于切点“两侧”是不是都属于 [A-Za-z0-9]。
        // 只有两侧都是字母数字，才说明切点把一个连续的单词/数字串从中间劈开了
        if (!StringUtils.isLetterOrDigit(s.charAt(cut - 1)) || !StringUtils.isLetterOrDigit(s.charAt(cut))) {
            return cut;
        }
        // 从 cut-1 向前找最近空白（ASCII 空白或 Unicode 空白，由 Character.isWhitespace 覆盖）
        for (int i = cut - 1; i > 0; i--) {
            if (Character.isWhitespace(s.charAt(i))) {
                // 切在空白之前：head 不含尾部空白，rest 以空白开头（随后 trim）
                return i;
            }
        }
        return cut;
    }

    /**
     * @param segment
     * @return
     */
    private static int findSecondaryCut(String segment) {
        Matcher m = SECONDARY.matcher(segment);
        int lastCut = -1;
        while (m.find()) {
            if (m.end() <= MAX_SEGMENT_LEN) {
                lastCut = m.end();
            } else {
                break;
            }
        }
        return lastCut;
    }

}


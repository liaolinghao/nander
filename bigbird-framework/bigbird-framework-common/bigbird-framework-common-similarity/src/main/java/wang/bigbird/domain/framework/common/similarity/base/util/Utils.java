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
package wang.bigbird.domain.framework.common.similarity.base.util;

import com.hankcs.hanlp.HanLP;
import com.hankcs.hanlp.seg.common.Term;
import lombok.extern.slf4j.Slf4j;
import wang.bigbird.domain.framework.common.similarity.config.property.SimilarityProperties;
import wang.bigbird.domain.framework.common.similarity.domain.pojo.Cell;
import wang.bigbird.domain.framework.common.similarity.domain.pojo.GreedyResult;
import wang.bigbird.domain.framework.common.similarity.support.calculator.ISimilarity;
import wang.bigbird.domain.framework.core.base.constant.CommonConstants;
import wang.bigbird.domain.framework.core.base.tool.Coder;
import wang.bigbird.domain.framework.core.base.util.FileUtils;
import wang.bigbird.domain.framework.core.base.util.StringUtils;
import wang.bigbird.domain.framework.core.base.util.event.TraverseEvent;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.function.ToDoubleFunction;

/**
 * 相似度计算辅助通用工具
 *
 * @author Bigbird
 */
@Slf4j
public class Utils {

    /**
     * 停用词
     */
    private static final Set<String> STOP_WORDS;
    /**
     * 业务白名单
     */
    private static final Set<String> WHITE_WORDS;

    static {
        // 加载停用词：resources/stop-word.txt
        STOP_WORDS = loadWordFile(SimilarityProperties.StopWordPath);
        // 加载业务白名单：resources/white-word.txt，不会被过滤
        WHITE_WORDS = loadWordFile(SimilarityProperties.WhiteWordPath);
    }

    private static Set<String> loadWordFile(String wordPath) {
        Set<String> set = new HashSet<>();
        try (InputStream inputStream = Utils.class.getClassLoader().getResourceAsStream(wordPath)) {
            // 解析词库
            TraverseEvent<String> event = line -> {
                if (StringUtils.isNotBlank(line)) {
                    set.add(line.trim());
                }
                return true;
            };
            FileUtils.traverseLines(inputStream, Coder.DEFAULT_ENCODING, event);
        } catch (IOException e) {
            log.error("LoadWordFile:", e);
        }
        return set;
    }

    /**
     * HanLP分词+清洗过滤
     *
     * @param text 输入文本
     * @return 有效关键词列表
     */
    public static List<String> segClean(String text) {
        if (StringUtils.isBlank(text)) {
            return Collections.emptyList();
        }
        List<String> res = new ArrayList<>();
        List<Term> termList = HanLP.segment(text);
        for (Term term : termList) {
            String word = term.word.trim();
            String nature = term.nature != null ? term.nature.toString() : "";
            // 过滤规则：标点w、数字m、停用词、无效单字（白名单放行）
            if (word.isBlank()) {
                continue;
            }
            if (nature.startsWith("w") || nature.startsWith("m")) {
                continue;
            }
            if (WHITE_WORDS.contains(word)) {
                res.add(word.toLowerCase());
                continue;
            }
            if (word.length() <= 1) {
                continue;
            }
            if (STOP_WORDS.contains(word)) {
                continue;
            }
            res.add(word.toLowerCase());
        }
        return res;
    }

    /**
     * 文本清洗：过滤非中英数字字符、统一小写
     *
     * @param text 原始文本
     * @return 清洗后纯小写中英数字字符串
     */
    public static String normalizeText(String text) {
        if (text == null) {
            return CommonConstants.EMPTY;
        }
        return text.replaceAll("[^a-zA-Z0-9\u4e00-\u9fa5]", "")
                .toLowerCase();
    }

    /**
     * 生成三元组集合（去重，用于Jaccard）
     *
     * @param text 原始文本
     * @return 不重复三元片段集合
     */
    public static Set<String> generateTrigramSet(String text) {
        if (StringUtils.isBlank(text)) {
            return Collections.EMPTY_SET;
        }
        Set<String> trigramSet = new HashSet<>();
        // 标准填充：前后各补一个空格
        String padded = " " + text.trim() + " ";
        int len = padded.length();
        // 滑动窗口截取3字符
        for (int i = 0; i <= len - 3; i++) {
            String tri = padded.substring(i, i + 3);
            trigramSet.add(tri);
        }
        return trigramSet;
    }

    /**
     * 通用向量余弦计算：适用于TF-IDF向量、Embedding句向量
     *
     * @param vecA 向量A
     * @param vecB 向量B
     * @return 余弦相似度
     */
    public static double cosineSimilarity(double[] vecA, double[] vecB) {
        if (vecA == null || vecB == null || vecA.length != vecB.length) {
            return 0.0;
        }
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < vecA.length; i++) {
            dot += vecA[i] * vecB[i];
            normA += vecA[i] * vecA[i];
            normB += vecB[i] * vecB[i];
        }
        if (normA == 0 || normB == 0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * 计算语序相似度。
     * <p>
     * 按 candidate 中文本顺序，观察其匹配到的 target 位置序列。
     * 统计相邻位置发生逆序的次数，并归一化。
     * <p>
     * target    : [我] [爱] [自然] [语言]
     * candidate : [自然] [语言] [我] [爱]
     * candidateToTarget = [3, 4, 1, 2]
     * 含义是：候选文本集的第 0 个文本”自然”对应目标文本集第 3 个文本，第 1 个文本”语言”对应第 4 个文本，
     * 第 2 个文本“我”对应第 1 个文本，第 3 个文本”爱”对应第 2 个文本。
     *
     * @param candidateToTarget 按候选文本语序排列，但存的是目标文本中的位置。
     *                          它描述的是——当沿候选文本从左到右走时，对应在目标文本中的位置序列长什么样。如果两个文本语序一致，这个序列应当单调递增；如果语序被打乱，序列就会出现“下降”。
     * @return
     */
    public static double calculateOrderSimilarity(int[] candidateToTarget) {
        int previous = 0;
        int reverseOrderCount = 0;
        int matchedSize = 0;
        for (int firstIndex : candidateToTarget) {
            if (firstIndex > 0) {
                matchedSize++;
                if (previous > 0 && previous > firstIndex) {
                    reverseOrderCount++;
                }
                previous = firstIndex;
            }
        }
        if (matchedSize == 0) {
            return 0D;
        }
        if (matchedSize == 1) {
            return 1D;
        }
        // matchedSize 个元素之间共有 matchedSize - 1 个相邻对；
        // 相邻逆序次数最多就是 matchedSize - 1（完全逆序时每一对相邻都逆序）；
        // 因此 reverseOrderCount / (matchedSize - 1) 是“相邻逆序比例”，取值范围 [0, 1]；
        // 用 1 减去它，得到“顺序一致比例”，即：
        return 1D - (double) reverseOrderCount / (matchedSize - 1);
    }

    /**
     * 构建所有正分文本对
     *
     * @param targets    目标文本集合
     * @param candidates 候选文本集合
     * @param similarity 相似度计算器
     * @return 正分文本对集合
     */
    public static List<Cell> buildPositiveScoreCells(List<String> targets, List<String> candidates, ISimilarity similarity) {
        List<Cell> cells = new ArrayList<>();
        for (int i = 0; i < targets.size(); i++) {
            for (int j = 0; j < candidates.size(); j++) {
                double score = similarity.calculate(targets.get(i), candidates.get(j));
                if (score > 0D) {
                    cells.add(new Cell(i, j, score));
                }
            }
        }
        return cells;
    }

    /**
     * 通用贪心匹配选择
     *
     * @param cells            候选匹配单元，按 score 降序、row 升序、col 升序处理
     * @param targetSize       target 侧数量
     * @param candidateSize    candidate 侧数量
     * @param mappingThreshold 只有 score >= 该阈值才写入 candidateToTarget
     * @param scoreContributor 选中某个 Cell 时，对累计分数的贡献计算方式
     */
    public static GreedyResult greedySelect(
            List<Cell> cells,
            int targetSize,
            int candidateSize,
            double mappingThreshold,
            ToDoubleFunction<Cell> scoreContributor) {
        // 分数降序；同分按行列升序，保证结果确定
        cells.sort(Comparator
                .comparingDouble(Cell::getScore).reversed()
                .thenComparingInt(Cell::getRow)
                .thenComparingInt(Cell::getCol));
        boolean[] usedTarget = new boolean[targetSize];
        boolean[] usedCandidate = new boolean[candidateSize];
        // candidateToTarget[j] = i + 1 表示 candidate 第 j 个元素匹配到 target 第 i 个元素；
        // 0 表示未匹配，或匹配分数低于 mappingThreshold，不参与后续结构分。
        int[] candidateToTarget = new int[candidateSize];
        double accumulatedScore = 0D;
        for (Cell cell : cells) {
            int row = cell.getRow();
            int col = cell.getCol();
            if (usedTarget[row] || usedCandidate[col]) {
                continue;
            }
            usedTarget[row] = true;
            usedCandidate[col] = true;
            // 累计分数由调用方决定：原始分、加权分等
            accumulatedScore += scoreContributor.applyAsDouble(cell);
            // 映射写入阈值由调用方决定
            if (cell.getScore() >= mappingThreshold) {
                // 数组下标 j：候选文本 candidate 第 j 个文本；
                // 数组值 i + 1：该词匹配到目标句 target 第 i 个词（从 1 开始编号）；
                candidateToTarget[col] = row + 1;
            }
        }
        return new GreedyResult(accumulatedScore, candidateToTarget);
    }

}

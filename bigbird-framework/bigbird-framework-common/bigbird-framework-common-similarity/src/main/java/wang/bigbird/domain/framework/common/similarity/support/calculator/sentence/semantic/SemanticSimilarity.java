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
package wang.bigbird.domain.framework.common.similarity.support.calculator.sentence.semantic;

import lombok.extern.slf4j.Slf4j;
import wang.bigbird.domain.framework.common.similarity.base.util.Utils;
import wang.bigbird.domain.framework.common.similarity.domain.pojo.Cell;
import wang.bigbird.domain.framework.common.similarity.domain.pojo.GreedyResult;
import wang.bigbird.domain.framework.common.similarity.domain.pojo.MatchResult;
import wang.bigbird.domain.framework.common.similarity.support.calculator.ISimilarity;
import wang.bigbird.domain.framework.common.similarity.support.calculator.sentence.AbstractSentenceSimilarity;
import wang.bigbird.domain.framework.common.similarity.support.calculator.word.hownet.concept.ConceptSimilarity;

import java.util.List;

/**
 * 基于语义的相似度计算
 * 词形部分不再用“字符串相等”判定共同词，而是用知网（HowNet）概念相似度给每个词对打分；
 * 词序部分不再需要”完全相同的词“，而是把相似度 ≥ 阈值的词对当作"相同词"来考察顺序。
 * Sim(A,B)=0.8×wordSim(A,B)+0.2×ordSim(A,B)
 *
 * @author Bigbird
 */
@Slf4j
public class SemanticSimilarity extends AbstractSentenceSimilarity {

    /**
     * 词形相似度权重
     */
    private static final double WORD_WEIGHT = 0.8D;

    /**
     * 词序相似度权重
     */
    private static final double ORDER_WEIGHT = 0.2D;

    /**
     * 词对相似度达到该阈值时，才参与词序相似度计算
     */
    private static final double ORDER_MATCH_THRESHOLD = 0.6D;
    /**
     * 词语相似度的计算
     */
    private ISimilarity wordSimilarity;

    private SemanticSimilarity() {
        wordSimilarity = ConceptSimilarity.getInstance();
    }

    private static class Holder {
        private static final SemanticSimilarity INSTANCE = new SemanticSimilarity();
    }

    public static SemanticSimilarity getInstance() {
        return Holder.INSTANCE;
    }

    @Override
    protected double doCalculateSentence(List<String> targetWords, List<String> candidateWords) {
        List<Cell> cells = Utils.buildPositiveScoreCells(targetWords, candidateWords, wordSimilarity);
        MatchResult matchResult = greedyMatch(cells, targetWords.size(), candidateWords.size());
        double wordSim = 2D * matchResult.getTotalScore()
                / (targetWords.size() + candidateWords.size());
        double ordSim = Utils.calculateOrderSimilarity(matchResult.getCandidateToTarget());
        log.debug("wordSim ==> {}, ordSim ==> {}", wordSim, ordSim);
        return WORD_WEIGHT * wordSim + ORDER_WEIGHT * ordSim;
    }

    /**
     * 贪心最大匹配。
     * <p>
     * 按词对相似度从高到低选择，若对应的行和列都未被占用，则匹配该词对。
     * 同时按行、列升序，保持与原实现“每轮扫描取第一个最大值”的语义一致。
     */
    private MatchResult greedyMatch(List<Cell> cells, int targetSize, int candidateSize) {
        GreedyResult result = Utils.greedySelect(
                cells,
                targetSize,
                candidateSize,
                ORDER_MATCH_THRESHOLD,
                Cell::getScore
        );
        return new MatchResult(result.getAccumulatedScore(), result.getCandidateToTarget());
    }

}

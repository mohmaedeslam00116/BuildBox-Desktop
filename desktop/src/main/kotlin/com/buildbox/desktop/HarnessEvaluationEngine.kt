package com.buildbox.desktop

import kotlin.math.pow

/**
 * Layer 9 — Measurable Agent Evaluations:
 * Computes pass@1, pass@k, pass^k (repeated-run consistency), tool accuracy,
 * latency percentiles (p50, p95), and average token usage across providers.
 */
data class EvalTaskCase(
    val taskId: String,
    val description: String,
    val expectedTool: String
)

data class EvalTrialResult(
    val taskId: String,
    val provider: CliProvider,
    val modelId: String,
    val trialIndex: Int,
    val succeeded: Boolean,
    val toolCallCorrect: Boolean,
    val unnecessaryToolCalls: Int,
    val latencyMs: Long,
    val tokensUsed: Int,
    val firstFailureStep: String? = null
)

data class EvalMetricsSummary(
    val provider: CliProvider,
    val modelId: String,
    val sampleSize: Int,
    val k: Int,
    val passAt1: Double,
    val passAtK: Double,
    val passPowK: Double,
    val toolAccuracyRate: Double,
    val p50LatencyMs: Long,
    val p95LatencyMs: Long,
    val avgTokens: Double
)

object HarnessEvaluationEngine {
    fun summarize(provider: CliProvider, modelId: String, trials: List<EvalTrialResult>, k: Int = 3): EvalMetricsSummary {
        val filtered = trials.filter { it.provider == provider && it.modelId == modelId }
        if (filtered.isEmpty()) {
            return EvalMetricsSummary(provider, modelId, 0, k, 0.0, 0.0, 0.0, 0.0, 0L, 0L, 0.0)
        }
        val n = filtered.size
        val pass1 = filtered.count { it.succeeded }.toDouble() / n.toDouble()
        val passAtK = 1.0 - (1.0 - pass1).pow(k.toDouble())
        val passPowK = pass1.pow(k.toDouble())
        val toolAcc = filtered.count { it.toolCallCorrect }.toDouble() / n.toDouble()
        val sortedLatencies = filtered.map { it.latencyMs }.sorted()
        val p50 = sortedLatencies[((n - 1) * 0.50).toInt().coerceIn(0, n - 1)]
        val p95 = sortedLatencies[((n - 1) * 0.95).toInt().coerceIn(0, n - 1)]
        val avgTokens = filtered.sumOf { it.tokensUsed }.toDouble() / n.toDouble()

        return EvalMetricsSummary(
            provider = provider,
            modelId = modelId,
            sampleSize = n,
            k = k,
            passAt1 = pass1,
            passAtK = passAtK,
            passPowK = passPowK,
            toolAccuracyRate = toolAcc,
            p50LatencyMs = p50,
            p95LatencyMs = p95,
            avgTokens = avgTokens
        )
    }

    fun runSuite(
        tasks: List<EvalTaskCase>,
        trialsPerTask: Int,
        provider: CliProvider,
        modelId: String,
        executor: (EvalTaskCase, Int) -> EvalTrialResult
    ): EvalMetricsSummary {
        val results = ArrayList<EvalTrialResult>(tasks.size * trialsPerTask)
        for (task in tasks) {
            for (trialIdx in 0 until trialsPerTask) {
                results.add(executor(task, trialIdx))
            }
        }
        return summarize(provider, modelId, results, k = trialsPerTask.coerceAtLeast(1))
    }
}

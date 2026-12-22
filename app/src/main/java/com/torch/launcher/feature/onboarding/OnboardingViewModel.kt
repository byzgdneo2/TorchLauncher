package com.torch.launcher.feature.onboarding

import android.app.Application
import android.os.Build
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.torch.launcher.core.AppGraph
import com.torch.launcher.core.legal.LegalDocs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 引导步骤，声明顺序即展示顺序。 */
enum class OnboardingStep { WELCOME, LEGAL, ENVIRONMENT, DONE }

/** 一条环境检查结果。 */
data class EnvCheck(
    val title: String,
    val detail: String,
    val passed: Boolean,
)

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val agreed: Boolean = false,
    /** 正在全屏阅读的协议 asset 路径；null 表示不在阅读态。 */
    val doc: String? = null,
    val docTitle: String = "",
    val checks: List<EnvCheck> = emptyList(),
    val running: Boolean = false,
    val progress: Float = 0f,
    val phase: String = "",
    val error: String? = null,
)

/**
 * 首次启动引导。
 *
 * 只做三件事：确认同意协议、检查设备能否运行、把最常用的运行时解压到位。
 * 解压走的是启动器原本就要用的 [com.torch.launcher.core.runtime.JreManager]，
 * 不是另起一套，避免引导结束后再重复解压一次。
 */
class OnboardingViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state

    /** 引导阶段预热的 Java 版本：1.20.5 起的主流版本都用它，命中率最高。 */
    private val prewarmMajor = 21

    fun next() {
        if (_state.value.running) return
        _state.update { s ->
            when (s.step) {
                OnboardingStep.WELCOME -> s.copy(step = OnboardingStep.LEGAL)
                OnboardingStep.LEGAL ->
                    if (s.agreed) s.copy(step = OnboardingStep.ENVIRONMENT) else s
                else -> s
            }
        }
    }

    fun back() {
        if (_state.value.running) return
        _state.update { s ->
            when (s.step) {
                OnboardingStep.LEGAL -> s.copy(step = OnboardingStep.WELCOME)
                OnboardingStep.ENVIRONMENT -> s.copy(step = OnboardingStep.LEGAL)
                else -> s
            }
        }
    }

    fun setAgreed(value: Boolean) = _state.update { it.copy(agreed = value) }

    fun openDoc(asset: String, title: String) =
        _state.update { it.copy(doc = asset, docTitle = title) }

    fun closeDoc() = _state.update { it.copy(doc = null, docTitle = "") }

    /**
     * 检查设备并预热运行时。
     *
     * 检查放在解压之前：空间不够时先告诉用户缺多少，而不是解压到一半失败。
     */
    fun prepare() {
        if (_state.value.running) return
        _state.update { it.copy(running = true, error = null, progress = 0f, phase = "检查设备…") }
        viewModelScope.launch {
            val checks = runCatching { buildChecks() }.getOrElse { emptyList() }
            _state.update { it.copy(checks = checks) }

            if (checks.any { !it.passed }) {
                _state.update {
                    it.copy(running = false, phase = "", error = "设备不满足运行条件，请按上面提示处理后重试。")
                }
                return@launch
            }

            val outcome = runCatching {
                AppGraph.jre.ensure(prewarmMajor) { p ->
                    _state.update {
                        it.copy(progress = p.coerceIn(0f, 1f), phase = "解压运行环境 ${(p * 100).toInt()}%")
                    }
                }
            }

            outcome.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            running = false,
                            progress = 1f,
                            phase = "准备完成",
                            step = OnboardingStep.DONE,
                            checks = it.checks.map { c ->
                                if (c.title.startsWith("运行环境")) {
                                    c.copy(detail = "Java $prewarmMajor 已就绪", passed = true)
                                } else {
                                    c
                                }
                            },
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(
                            running = false,
                            phase = "",
                            error = "运行环境解压失败：${e.message ?: "未知原因"}。请确认存储空间充足后重试。",
                        )
                    }
                },
            )
        }
    }

    private suspend fun buildChecks(): List<EnvCheck> = withContext(Dispatchers.IO) {
        val freeBytes = runCatching {
            val stat = StatFs(AppGraph.paths.root.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)

        listOf(
            EnvCheck(
                title = "系统版本",
                detail = "Android ${Build.VERSION.RELEASE}（API ${Build.VERSION.SDK_INT}）",
                passed = Build.VERSION.SDK_INT >= MIN_SDK,
            ),
            EnvCheck(
                title = "可用存储",
                detail = if (freeBytes >= MIN_FREE_BYTES) {
                    "剩余 ${freeBytes / 1024 / 1024} MB"
                } else {
                    "仅剩 ${freeBytes / 1024 / 1024} MB，建议先清理到 ${MIN_FREE_BYTES / 1024 / 1024} MB 以上"
                },
                passed = freeBytes >= MIN_FREE_BYTES,
            ),
            EnvCheck(
                title = "运行环境",
                detail = if (AppGraph.jre.isInstalled(prewarmMajor)) {
                    "Java $prewarmMajor 已就绪"
                } else {
                    "需要解压内置 Java $prewarmMajor（约 23 MB）"
                },
                passed = true,
            ),
            EnvCheck(
                title = "网络",
                detail = "首次安装游戏版本时需要联网下载，请确保能连接到下载源",
                passed = true,
            ),
        )
    }

    private companion object {
        /** 解压运行时 + 后续安装最小版本，留 500 MB 才不会刚进主界面就失败。 */
        const val MIN_FREE_BYTES = 500L * 1024 * 1024
        const val MIN_SDK = 26
    }
}

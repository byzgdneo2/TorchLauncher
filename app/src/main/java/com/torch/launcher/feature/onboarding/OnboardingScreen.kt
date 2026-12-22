package com.torch.launcher.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.torch.launcher.core.legal.LegalDocs

/**
 * 首次启动引导。
 *
 * 顺序固定为「说明 → 同意协议 → 准备环境 → 完成」，不同意协议就进不去主界面，
 * 这一步不能跳过，其余步骤都可以返回重看。
 */
@Composable
fun OnboardingScreen(
    vm: OnboardingViewModel = viewModel(),
    onFinished: () -> Unit,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val canGoBack = state.doc != null || state.step != OnboardingStep.WELCOME

    BackHandler(enabled = canGoBack) {
        if (state.doc != null) vm.closeDoc() else vm.back()
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
        ) {
            StepDots(state.step)
            Spacer(Modifier.height(26.dp))
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state.step) {
                    OnboardingStep.WELCOME -> WelcomeContent()
                    OnboardingStep.LEGAL -> LegalContent(state, vm)
                    OnboardingStep.ENVIRONMENT -> EnvironmentContent(state)
                    OnboardingStep.DONE -> DoneContent(state)
                }
            }
            Spacer(Modifier.height(14.dp))
            PrimaryAction(state, vm, onFinished)
        }

        val doc = state.doc
        if (doc != null) {
            DocOverlay(
                title = state.docTitle,
                body = remember(doc) { LegalDocs.read(ctx, doc) },
                onClose = vm::closeDoc,
            )
        }
    }
}

@Composable
private fun StepDots(step: OnboardingStep) {
    val index = OnboardingStep.entries.indexOf(step)
    Row(verticalAlignment = Alignment.CenterVertically) {
        OnboardingStep.entries.forEachIndexed { i, _ ->
            val active = i <= index
            Box(
                Modifier
                    .size(if (i == index) 8.dp else 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
            if (i != OnboardingStep.entries.lastIndex) Spacer(Modifier.width(6.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = "${index + 1} / ${OnboardingStep.entries.size}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun WelcomeContent() {
    Column {
        Text("火把启动器", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        Text(
            "在手机上直接跑 Minecraft Java 版",
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Bullet("内置运行环境", "四个版本的 Java 已打包在安装包里，不用另外装，也不用联网下载。")
        Bullet("游戏跑在本机", "存档、模组、配置都在你的手机里，不经过我们的服务器。")
        Bullet("支持整合包与联机", "可以从资源站装整合包，也可以和朋友开房间一起玩。")
    }
}

@Composable
private fun Bullet(title: String, body: String) {
    Row(Modifier.padding(bottom = 16.dp)) {
        Box(
            Modifier
                .padding(top = 7.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(body, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun LegalContent(state: OnboardingState, vm: OnboardingViewModel) {
    Column {
        Text("使用前请阅读", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "为了能启动游戏，我们需要申请联网权限，并会读取本机存储中的游戏文件。具体范围写在下面两份文本里。",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(22.dp))
        DocRow("用户协议", "服务内容、使用规范、免责说明") { vm.openDoc(LegalDocs.TERMS_ASSET, "用户协议") }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DocRow("隐私政策", "收集什么、不收集什么、联网去向") { vm.openDoc(LegalDocs.PRIVACY_ASSET, "隐私政策") }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().clickable { vm.setAgreed(!state.agreed) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = state.agreed, onCheckedChange = { vm.setAgreed(it) })
            Spacer(Modifier.width(4.dp))
            Text("我已阅读并同意《用户协议》和《隐私政策》", fontSize = 13.sp)
        }
    }
}

@Composable
private fun DocRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("阅读", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun EnvironmentContent(state: OnboardingState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("检查运行环境", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "第一次使用需要把内置的 Java 解压到手机上，只需一次。之后启动游戏不用再等。",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(20.dp))
        state.checks.forEach { check ->
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.Top) {
                Text(
                    text = if (check.passed) "✓" else "!",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (check.passed) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(check.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(check.detail, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (state.running || state.progress > 0f) {
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                progress = { state.progress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
            )
            Spacer(Modifier.height(8.dp))
            Text(state.phase, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val error = state.error
        if (error != null) {
            Spacer(Modifier.height(14.dp))
            Text(error, fontSize = 12.sp, color = MaterialTheme.colorScheme.error, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun DoneContent(state: OnboardingState) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("准备好了", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            if (state.checks.isEmpty()) "环境已就绪。" else "环境已就绪，接下来三步就能进游戏。",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Step(1, "新建实例", "在游戏页点右上角，选一个游戏版本；装 Forge 或 Fabric 也在这里选。")
        Step(2, "分配内存", "默认 2048 MB 够玩原版；装大型整合包时调到 4096 以上。")
        Step(3, "点启动", "第一次会检查文件完整性并下载缺失文件，之后启动会快很多。")
        Spacer(Modifier.height(8.dp))
        Text(
            "建议先备份存档再装模组。出问题可以在启动日志页导出崩溃日志。",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun Step(index: Int, title: String, body: String) {
    Row(Modifier.padding(bottom = 18.dp)) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text("$index", fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(3.dp))
            Text(body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun PrimaryAction(state: OnboardingState, vm: OnboardingViewModel, onFinished: () -> Unit) {
    val (label, enabled, action) = when (state.step) {
        OnboardingStep.WELCOME -> Triple("开始", true) { vm.next() }
        OnboardingStep.LEGAL -> Triple(
            if (state.agreed) "同意并继续" else "请先阅读并同意",
            state.agreed,
        ) { vm.next() }
        OnboardingStep.ENVIRONMENT -> Triple(
            when {
                state.running -> "准备中 ${(state.progress * 100).toInt()}%"
                state.error != null -> "重试"
                else -> "开始准备"
            },
            !state.running,
        ) { vm.prepare() }
        OnboardingStep.DONE -> Triple("进入启动器", true) { onFinished() }
    }

    Button(
        onClick = action,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(label, fontSize = 15.sp)
    }
}

@Composable
private fun DocOverlay(title: String, body: String, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("关闭") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                text = body,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                fontSize = 13.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Start,
            )
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.End) {
                Button(onClick = onClose, shape = RoundedCornerShape(10.dp)) { Text("读完了") }
            }
        }
    }
}

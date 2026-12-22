package com.torch.launcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.torch.launcher.core.AppGraph
import com.torch.launcher.core.legal.LegalDocs
import com.torch.launcher.feature.onboarding.OnboardingScreen
import com.torch.launcher.ui.MainScreen
import com.torch.launcher.ui.theme.SfTheme

class MainActivity : ComponentActivity() {

    private var resumeAtMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppGraph.profile.recordLaunch()

        // 协议版本号是本机的准入凭据：没同意过（或协议升版后）先走引导，读设置放在主线程之外没必要，
        // MMKV 是内存映射读，单次开销可以忽略。
        val agreed = AppGraph.settings.legalAgreedVersion >= LegalDocs.VERSION

        setContent {
            SfTheme(dark = false) {
                var onboarded by remember { mutableStateOf(agreed) }
                if (onboarded) {
                    MainScreen()
                } else {
                    OnboardingScreen(
                        onFinished = {
                            AppGraph.settings.legalAgreedVersion = LegalDocs.VERSION
                            onboarded = true
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeAtMs = System.currentTimeMillis()
    }

    override fun onPause() {
        super.onPause()
        if (resumeAtMs > 0L) {
            val minutes = (System.currentTimeMillis() - resumeAtMs) / 60000L
            if (minutes > 0) AppGraph.profile.addPlayMinutes(minutes)
            resumeAtMs = 0L
        }
    }
}

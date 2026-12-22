package com.torch.launcher.core.legal

import android.content.Context

/**
 * 协议正文与版本号。
 *
 * 版本号只在正文有实质变更时上调：上调后，已同意旧版的用户会在下次启动时
 * 重新看到确认页。判断"用户是否同意当前条款"只看 [VERSION] 与本地记录的比较，
 * 不做时间戳比对，避免设备改时间导致流程反复。
 */
object LegalDocs {

    /** 当前协议版本。正文改动后 +1。 */
    const val VERSION = 1

    const val TERMS_ASSET = "legal/terms.txt"
    const val PRIVACY_ASSET = "legal/privacy.txt"

    /**
     * 读取 assets 里的协议正文。
     *
     * 读不到时返回一句可读的提示而不是抛异常——协议页打不开也不该把用户挡在
     * 白屏上，至少还能看到原因并反馈。
     */
    fun read(context: Context, asset: String): String =
        try {
            context.assets.open(asset).bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "协议正文读取失败，安装包可能不完整。请重新安装后再试。"
        }
}

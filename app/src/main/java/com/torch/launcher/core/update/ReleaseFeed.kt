package com.torch.launcher.core.update

/**
 * 更新源与公告源的唯一出口。
 *
 * 客户端是匿名拉 GitHub 的：地址一旦指向不存在或已私有的仓库，检查更新和公告会永远失败，
 * 而且不会报错——用户看到的就是"没有新版本"。所以这两个地址只能在这里改，不要散落在页面里。
 */
object ReleaseFeed {

    const val OWNER = "byzgdneo2"
    const val REPO = "TorchLauncher"

    const val RELEASES_URL = "https://api.github.com/repos/$OWNER/$REPO/releases"
    const val NOTICE_URL = "https://raw.githubusercontent.com/$OWNER/$REPO/main/notice.json"
}

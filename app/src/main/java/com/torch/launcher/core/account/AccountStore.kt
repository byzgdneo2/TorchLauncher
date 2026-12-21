package com.torch.launcher.core.account

import android.util.Log
import com.torch.launcher.core.AppJsonPretty
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 账号列表持久化：令牌走 TokenVault 加密，这里只存元数据。
 * 读取时按「当前选中 → 最近使用」排序，让启动器打开就是上次那个号。
 */
class AccountStore(
    private val file: File,
    private val vault: TokenVault,
    private val microsoft: MicrosoftAuth,
    private val authlib: AuthlibAuth,
) {
    private val json = AppJsonPretty

    @Serializable
    private data class Payload(
        val accounts: List<Account> = emptyList(),
        val selectedId: String? = null,
    )

    private var cache: Payload? = null

    private fun load(): Payload {
        cache?.let { return it }
        val raw = vault.read(file)
        val parsed = raw?.let {
            try {
                json.decodeFromString<Payload>(it.toString(Charsets.UTF_8))
            } catch (e: Exception) {
                quarantine(e)
                null
            }
        }
        return (parsed ?: Payload()).also { cache = it }
    }

    /**
     * 账号文件解不开时改名留档。以前这里直接返回空表，紧接着一次 save 就把原文件覆盖了，
     * 用户的账号会在没有任何日志的情况下全丢。宁可让它重新登录，也不能覆盖原始数据。
     */
    private fun quarantine(cause: Exception) {
        val stamp = System.currentTimeMillis()
        val backup = File(file.parentFile, "${file.name}.corrupt-$stamp")
        Log.w(TAG, "账号文件损坏，已隔离为 ${backup.name}：${cause.message}")
        file.renameTo(backup)
    }

    private fun save(p: Payload) {
        cache = p
        vault.write(file, json.encodeToString(Payload.serializer(), p).toByteArray())
    }

    fun accounts(): List<Account> = load().accounts

    fun selected(): Account? {
        val p = load()
        return p.accounts.firstOrNull { it.id == p.selectedId } ?: p.accounts.firstOrNull()
    }

    fun select(id: String) {
        val p = load()
        if (p.accounts.none { it.id == id }) return
        save(p.copy(selectedId = id))
    }

    fun upsert(account: Account) {
        val p = load()
        val list = p.accounts.toMutableList()
        val index = list.indexOfFirst { it.id == account.id && it.type == account.type }
        if (index >= 0) list[index] = account else list.add(account)
        save(p.copy(accounts = list, selectedId = p.selectedId ?: account.id))
    }

    fun remove(id: String) {
        val p = load()
        val list = p.accounts.filterNot { it.id == id }
        val nextSel = if (p.selectedId == id) list.firstOrNull()?.id else p.selectedId
        save(Payload(list, nextSel))
    }

    fun addOffline(name: String): Account {
        val uuid = OfflineUuid.of(name)
        val account = Account(
            id = uuid,
            name = name,
            uuid = uuid,
            type = Account.Type.Offline,
            avatarUrl = Skins.avatar(uuid),
        )
        upsert(account)
        return account
    }

    suspend fun ensureFresh(account: Account): Account? = withContext(Dispatchers.IO) {
        if (!account.isOnline || !account.needsRefresh) return@withContext account
        val refreshed = when (account.type) {
            Account.Type.Microsoft -> microsoft.refresh(account.refreshToken)
            Account.Type.Authlib -> authlib.refresh(account)
            Account.Type.Offline -> account
        }
        if (refreshed != null) upsert(refreshed)
        refreshed
    }

    fun newClientToken(): String = UUID.randomUUID().toString()

    private companion object {
        const val TAG = "AccountStore"
    }

}
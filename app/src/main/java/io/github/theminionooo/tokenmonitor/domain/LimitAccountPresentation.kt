package io.github.theminionooo.tokenmonitor.domain

internal data class LimitAccountPresentation(
    val revision: Long,
    val providers: Map<String, LimitProviderPresentation>,
) {
    internal fun applyNames(accounts: List<LimitAccount>): List<LimitAccount> = accounts.map { account ->
        val name = providers[account.provider]?.labels?.get(account.accountKey)
        if (name.isNullOrEmpty()) account else account.copy(accountName = name)
    }

    /** Keep the dashboard's provider positions and use the desktop order within each provider. */
    internal fun applyOrder(accounts: List<LimitAccount>): List<LimitAccount> {
        val ordered = accounts.groupBy { it.provider }.mapNotNull { (provider, rows) ->
            val ranks = providers[provider]?.order.orEmpty()
            if (ranks.isEmpty() || rows.size < 2) null
            else provider to rows.sortedBy { ranks[it.accountKey] ?: Int.MAX_VALUE }.iterator()
        }.toMap()
        return accounts.map { ordered[it.provider]?.next() ?: it }
    }
}

private val emailName = Regex("[^\\s@]+@[^\\s@]+")

/** A name can itself be an email address. While emails are hidden it keeps only what tells two accounts apart, as on the desktop. */
internal fun accountNameFor(name: String, showEmails: Boolean): String {
    val value = name.trim()
    if (showEmails || !emailName.matches(value)) return name
    val local = value.substringBeforeLast('@')
    return "${local.first()}***${if (local.length > 1) local.last().toString() else ""}@${value.substringAfterLast('@')}"
}

internal data class LimitProviderPresentation(
    val labels: Map<String, String>,
    val order: Map<String, Int>,
)

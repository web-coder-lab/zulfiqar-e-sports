package com.zulfiqaresports.app.sync.data

import com.zulfiqaresports.app.sync.api.SyncApiClient
import com.zulfiqaresports.app.sync.model.SyncSummary

/** Host app implements these methods against its actual Room entities and change journal. */
interface LocalSyncStore {
    suspend fun pendingChanges(limit: Int): List<com.zulfiqaresports.app.sync.model.SyncChange>
    suspend fun markAccepted(changeIds: Set<String>)
    suspend fun markConflict(conflict: com.zulfiqaresports.app.sync.model.SyncConflict)
    suspend fun applyRemoteChange(change: com.zulfiqaresports.app.sync.model.SyncChange)
    suspend fun currentCursor(): Long
    suspend fun saveCursor(cursor: Long)
}

/**
 * Pushes one journal entry per request, preserving the original device ID and queue order.
 * This matters for encrypted backups restored to a different phone: the server's idempotency
 * ledger must see the exact original (changeId, deviceId, payload) tuple on retry.
 */
class SyncRepository(
    private val api: SyncApiClient,
    private val local: LocalSyncStore
) {
    suspend fun syncNow(): SyncSummary {
        var pushed = 0
        var pulled = 0
        var conflicts = 0

        val pending = local.pendingChanges(200)
        var offset = 0
        while (offset < pending.size) {
            val originDevice = pending[offset].deviceId
            var end = offset + 1
            while (end < pending.size && pending[end].deviceId == originDevice) end += 1
            val batch = pending.subList(offset, end)
            val result = api.push(originDevice, batch)
            if (result.acceptedChangeIds.isNotEmpty()) local.markAccepted(result.acceptedChangeIds)
            result.conflicts.forEach { local.markConflict(it) }

            val accountedFor = result.acceptedChangeIds + result.conflicts.map { it.changeId }
            val missing = batch.map { it.changeId }.filterNot { it in accountedFor }
            require(missing.isEmpty()) {
                "Sync server returned no final state for ${missing.size} change(s)"
            }
            pushed += result.acceptedChangeIds.size
            conflicts += result.conflicts.size
            offset = end
        }

        var cursor = local.currentCursor()
        var pages = 0
        do {
            val page = api.pull(cursor, 200)
            page.changes.forEach { local.applyRemoteChange(it) }
            if (page.cursorNext > cursor) {
                cursor = page.cursorNext
                local.saveCursor(cursor)
            }
            pulled += page.changes.size
            pages += 1
        } while (page.hasMore && pages < 20)

        val providerFailures = api.providerStatuses().sumOf { it.failed.toInt() }
        return SyncSummary(pushed, pulled, conflicts, providerFailures)
    }
}

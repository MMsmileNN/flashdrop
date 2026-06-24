package com.column.flashdrop.data.history

import android.content.Context
import com.column.flashdrop.data.model.TransferSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TransferHistoryRepository(context: Context) {
    private val dao = FlashDropDatabase.getInstance(context).transferHistoryDao()

    fun observeHistory(): Flow<List<TransferSession>> {
        return dao.observeAll().map { entities -> entities.map { it.toTransferSession() } }
    }

    suspend fun save(session: TransferSession) {
        dao.upsert(session.toHistoryEntity())
    }
}

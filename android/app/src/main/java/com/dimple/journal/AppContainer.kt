package com.dimple.journal

import android.content.Context
import com.dimple.journal.data.BackupService
import com.dimple.journal.data.DimpleDatabase
import com.dimple.journal.data.DimpleRepository
import com.dimple.journal.data.SettingsStore
import com.dimple.journal.media.PhotoStore
import com.dimple.journal.work.DailyReminder

/**
 * 应用里唯一的一份「家当」。手动持有，不引 DI 框架。
 */
class AppContainer(context: Context) {

    private val app = context.applicationContext

    val database: DimpleDatabase = DimpleDatabase.get(app)
    val photoStore: PhotoStore = PhotoStore(app)
    val settings: SettingsStore = SettingsStore(app)
    val repository: DimpleRepository = DimpleRepository(database, photoStore)
    val backup: BackupService = BackupService(app, database, photoStore)
    val reminder: DailyReminder = DailyReminder(app)
}

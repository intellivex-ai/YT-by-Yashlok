package com.yashlok.ytbyyashlok.data.local

import com.yashlok.ytbyyashlok.data.local.dao.NotificationDao
import com.yashlok.ytbyyashlok.data.local.entity.NotificationEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepository
    @Inject
    constructor(
        private val notificationDao: NotificationDao,
    ) {
        constructor(context: android.content.Context) : this(
            AppDatabase.getDatabase(context).notificationDao(),
        )

        val allNotifications: Flow<List<NotificationEntity>> = notificationDao.getAllNotifications()
        val unreadCount: Flow<Int> = notificationDao.getUnreadCount()

        suspend fun insertNotification(notification: NotificationEntity) {
            notificationDao.insertNotification(notification)
        }

        suspend fun markAllAsRead() {
            notificationDao.markAllAsRead()
        }

        suspend fun deleteNotification(notification: NotificationEntity) {
            notificationDao.deleteNotification(notification)
        }

        suspend fun clearAll() {
            notificationDao.deleteAllNotifications()
        }
    }

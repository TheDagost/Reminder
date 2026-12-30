package ru.reminder.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query(
        """
        SELECT * FROM reminders
        WHERE isCompleted = 0
        ORDER BY
            CASE WHEN dueAtMillis IS NULL THEN 1 ELSE 0 END ASC,
            dueAtMillis ASC,
            createdAtMillis ASC
        """
    )
    fun observeActiveReminders(): Flow<List<ReminderEntity>>

    @Query(
        """
        SELECT * FROM reminders
        WHERE isCompleted = 1
        ORDER BY completedAtMillis DESC, createdAtMillis DESC
        """
    )
    fun observeCompletedReminders(): Flow<List<ReminderEntity>>

    @Query(
        """
        SELECT * FROM reminders
        WHERE isCompleted = 0
        ORDER BY
            CASE WHEN dueAtMillis IS NULL THEN 1 ELSE 0 END ASC,
            dueAtMillis ASC,
            createdAtMillis ASC
        """
    )
    fun getActiveRemindersSync(): List<ReminderEntity>

    @Query("SELECT COUNT(*) FROM reminders WHERE isCompleted = 0")
    fun getActiveCountSync(): Int

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Update
    suspend fun update(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM reminders WHERE isCompleted = 1")
    suspend fun deleteAllCompleted()
}

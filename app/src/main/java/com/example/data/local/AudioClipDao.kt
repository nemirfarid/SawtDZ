package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.AudioClipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioClipDao {
    @Query("SELECT * FROM audio_clips ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<AudioClipEntity>>

    @Query("SELECT * FROM audio_clips WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AudioClipEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(clip: AudioClipEntity): Long

    @Query("UPDATE audio_clips SET title = :title WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String)

    @Query("DELETE FROM audio_clips WHERE id = :id")
    suspend fun deleteById(id: Long)
}

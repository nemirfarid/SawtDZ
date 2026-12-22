package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.SavedHookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedHookDao {
    @Query("SELECT * FROM saved_hooks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedHookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(hook: SavedHookEntity)

    @Query("DELETE FROM saved_hooks WHERE id = :id")
    suspend fun deleteById(id: String)
}

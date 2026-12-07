package com.example.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cartoon_projects")
data class CartoonProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val characterCount: Int,
    val durationSec: Float,
    val backgroundId: String,
    val payloadJson: String,
    val updatedAt: Long
)

@Dao
interface CartoonProjectDao {
    @Query("SELECT * FROM cartoon_projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<CartoonProjectEntity>>

    @Query("SELECT * FROM cartoon_projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsOnce(): List<CartoonProjectEntity>

    @Query("SELECT * FROM cartoon_projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: String): CartoonProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: CartoonProjectEntity)

    @Query("DELETE FROM cartoon_projects WHERE id = :id")
    suspend fun deleteProjectById(id: String)
}

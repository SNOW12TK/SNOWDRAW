package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "project_index")
data class ProjectIndexEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val widthPx: Int,
    val heightPx: Int,
    val dpi: Int,
    val pageCount: Int,
    val thumbnailPath: String?,
    val updatedAt: Long,
    val createdAt: Long,
    val wasDirtyOnExit: Boolean
)

@Entity(tableName = "custom_brushes")
data class CustomBrushEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val jsonData: String,
    val isFavorite: Boolean,
    val isImported: Boolean,
    val updatedAt: Long
)

@Entity(tableName = "imported_fonts")
data class ImportedFontEntity(
    @PrimaryKey val id: String,
    val name: String,
    val filePath: String,
    val category: String,
    val createdAt: Long
)

@Entity(tableName = "custom_palettes")
data class CustomPaletteEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorsCsv: String,
    val createdAt: Long
)

@Entity(tableName = "recent_assets")
data class RecentAssetEntity(
    @PrimaryKey val id: String,
    val kind: String, // "brush" | "image" | "color"
    val value: String,
    val timestamp: Long
)

@Dao
interface ProjectIndexDao {
    @Query("SELECT * FROM project_index ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectIndexEntity>>

    @Query("SELECT * FROM project_index ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ProjectIndexEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ProjectIndexEntity)

    @Query("DELETE FROM project_index WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE project_index SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun rename(id: String, name: String, updatedAt: Long)

    @Query("UPDATE project_index SET wasDirtyOnExit = :dirty WHERE id = :id")
    suspend fun setDirty(id: String, dirty: Boolean)
}

@Dao
interface CustomBrushDao {
    @Query("SELECT * FROM custom_brushes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomBrushEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomBrushEntity)

    @Query("DELETE FROM custom_brushes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ImportedFontDao {
    @Query("SELECT * FROM imported_fonts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ImportedFontEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ImportedFontEntity)

    @Query("DELETE FROM imported_fonts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface CustomPaletteDao {
    @Query("SELECT * FROM custom_palettes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomPaletteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomPaletteEntity)

    @Query("DELETE FROM custom_palettes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface RecentAssetDao {
    @Query("SELECT * FROM recent_assets WHERE kind = :kind ORDER BY timestamp DESC LIMIT 24")
    fun observeByKind(kind: String): Flow<List<RecentAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentAssetEntity)
}

@Database(
    entities = [
        ProjectIndexEntity::class,
        CustomBrushEntity::class,
        ImportedFontEntity::class,
        CustomPaletteEntity::class,
        RecentAssetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StudioDatabase : RoomDatabase() {
    abstract fun projectIndexDao(): ProjectIndexDao
    abstract fun customBrushDao(): CustomBrushDao
    abstract fun importedFontDao(): ImportedFontDao
    abstract fun customPaletteDao(): CustomPaletteDao
    abstract fun recentAssetDao(): RecentAssetDao

    companion object {
        @Volatile
        private var INSTANCE: StudioDatabase? = null

        fun getInstance(context: Context): StudioDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioDatabase::class.java,
                    "koma_studio.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

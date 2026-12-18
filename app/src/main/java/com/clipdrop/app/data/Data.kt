package com.clipdrop.app.data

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

@Entity(tableName = "descargas")
data class DescargaItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val titulo: String,
    val plataforma: String,
    val urlOrigen: String,
    val rutaArchivo: String,
    val tipo: String,            // "video" | "audio"
    val calidad: String,
    val tamanoBytes: Long,
    val fechaMillis: Long,
    val duracionSegundos: Long,
    val miniaturaUrl: String,
)

@Dao
interface DescargaDao {
    @Query("SELECT * FROM descargas ORDER BY fechaMillis DESC")
    fun observarTodo(): Flow<List<DescargaItem>>

    @Query("SELECT * FROM descargas")
    suspend fun obtenerTodo(): List<DescargaItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertar(item: DescargaItem): Long

    @Query("DELETE FROM descargas WHERE id = :id")
    suspend fun eliminar(id: Long)

    @Query("DELETE FROM descargas")
    suspend fun eliminarTodo()
}

@Database(entities = [DescargaItem::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): DescargaDao

    companion object {
        @Volatile private var inst: AppDatabase? = null
        fun get(ctx: Context): AppDatabase = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AppDatabase::class.java, "clipdrop.db")
                .build().also { inst = it }
        }
    }
}

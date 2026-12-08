package dev.wceng.sufei.data.local.room

import androidx.room.*
import androidx.sqlite.db.SupportSQLiteQuery
import dev.wceng.sufei.data.local.room.entity.PoetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PoetDao {
    @Query("SELECT * FROM poets ORDER BY poemCount DESC")
    fun getAllPoets(): Flow<List<PoetEntity>>

    @Query("SELECT * FROM poets WHERE id = :id")
    fun getPoetByIdFlow(id: String): Flow<PoetEntity?>

    @Query("SELECT * FROM poets WHERE id = :id")
    suspend fun getPoetById(id: String): PoetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoets(poets: List<PoetEntity>)

    @Query("SELECT COUNT(*) FROM poets")
    suspend fun getPoetCount(): Int

    @Query("SELECT id FROM poets WHERE name = :name LIMIT 1")
    suspend fun getPoetIdByName(name: String): String?

    /**
     * 诗人多关键字搜索，SQL 由 [PoetSearchQueryBuilder] 动态构建。
     */
    @RawQuery(observedEntities = [PoetEntity::class])
    fun searchPoets(query: SupportSQLiteQuery): Flow<List<PoetEntity>>
}

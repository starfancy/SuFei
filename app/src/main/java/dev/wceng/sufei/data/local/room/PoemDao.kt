package dev.wceng.sufei.data.local.room

import androidx.room.*
import androidx.sqlite.db.SupportSQLiteQuery
import dev.wceng.sufei.data.local.room.entity.PoemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PoemDao {
    @Query("SELECT * FROM poems LIMIT :limit")
    fun getAllPoems(limit: Int): Flow<List<PoemEntity>>

    @Query("SELECT * FROM poems WHERE id = :id")
    fun getPoemByIdFlow(id: String): Flow<PoemEntity?>

    @Query("SELECT * FROM poems WHERE id = :id")
    suspend fun getPoemById(id: String): PoemEntity?

    @Query("SELECT * FROM poems WHERE id IN (:ids)")
    fun getPoemsByIds(ids: Collection<String>): Flow<List<PoemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoems(poems: List<PoemEntity>)

    @Query("SELECT COUNT(*) FROM poems")
    suspend fun getPoemCount(): Int

    /**
     * 多关键字搜索，SQL 由 [PoemSearchQueryBuilder] 动态构建（支持任意数量关键字）。
     */
    @RawQuery(observedEntities = [PoemEntity::class])
    fun searchPoems(query: SupportSQLiteQuery): Flow<List<PoemEntity>>

    @Query("SELECT * FROM poems WHERE author = :authorName LIMIT :limit")
    fun getPoemsByAuthor(authorName: String, limit: Int = 20): Flow<List<PoemEntity>>

    @Query("""
        SELECT * FROM poems 
        WHERE notes IS NOT NULL AND notes != '' 
        AND translation IS NOT NULL AND translation != '' 
        AND intro IS NOT NULL AND intro != '' 
        ORDER BY RANDOM() LIMIT :limit
    """)
    fun getHighQualityRandomPoems(limit: Int): Flow<List<PoemEntity>>
}

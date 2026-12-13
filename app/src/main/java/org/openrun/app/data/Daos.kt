package org.openrun.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RunDao {
    @Insert suspend fun insert(run: RunEntity): Long

    @Query("SELECT * FROM run WHERE id = :id") suspend fun get(id: Long): RunEntity?

    @Query("SELECT * FROM run ORDER BY startedAt DESC") fun observeAll(): Flow<List<RunEntity>>

    @Query("SELECT * FROM run WHERE startedAt >= :from AND startedAt < :to ORDER BY startedAt")
    fun observeBetween(from: Long, to: Long): Flow<List<RunEntity>>

    @Query("SELECT COALESCE(SUM(kcal), 0) FROM run") fun observeTotalKcal(): Flow<Double>

    @Query("SELECT COUNT(*) AS runs, COALESCE(SUM(distanceM), 0) AS distanceM, COALESCE(SUM(durationSec), 0) AS durationSec FROM run")
    fun observeTotals(): Flow<Totals>

    /** Sessions not yet written to Health Connect (or written when the permission was missing). */
    @Query("SELECT * FROM run WHERE healthConnectId IS NULL ORDER BY startedAt")
    suspend fun pendingHealth(): List<RunEntity>

    @Query("UPDATE run SET feeling = :feeling WHERE id = :id") suspend fun setFeeling(id: Long, feeling: Int?)

    @Query("UPDATE run SET healthConnectId = :hcId WHERE id = :id") suspend fun setHealthConnectId(id: Long, hcId: String?)

    @Query("DELETE FROM run WHERE id = :id") suspend fun delete(id: Long)

    /** A session already received from the watch, found by its start (to the second): never kept twice (D51). */
    @Query("SELECT * FROM run WHERE source = 'watch' AND startedAt BETWEEN :from AND :to LIMIT 1")
    suspend fun watchRunBetween(from: Long, to: Long): RunEntity?
}

@Dao
interface TrackDao {
    @Insert suspend fun insertAll(points: List<TrackPointEntity>)

    @Query("SELECT * FROM track_point WHERE runId = :runId ORDER BY idx")
    suspend fun pointsOf(runId: Long): List<TrackPointEntity>

    @Insert suspend fun insertPhases(phases: List<PhaseResultEntity>)

    @Query("SELECT * FROM phase_result WHERE runId = :runId ORDER BY idx")
    suspend fun phasesOf(runId: Long): List<PhaseResultEntity>
}

@Dao
interface DoneDao {
    /** Every program at once, for the watch (D51). */
    @Query("SELECT * FROM done_session") fun observeAll(): Flow<List<DoneSessionEntity>>

    @Query("SELECT sessionIndex FROM done_session WHERE programId = :programId")
    fun observe(programId: String): Flow<List<Int>>

    @Query("SELECT sessionIndex FROM done_session WHERE programId = :programId")
    suspend fun doneOf(programId: String): List<Int>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(done: List<DoneSessionEntity>)

    @Query("DELETE FROM done_session WHERE programId = :programId AND sessionIndex IN (:indices)")
    suspend fun delete(programId: String, indices: List<Int>)

    /** The sessions really run (not the ones skipped over): which runs completed their program session. */
    @Query("SELECT runId FROM done_session WHERE runId IS NOT NULL")
    fun observeCompletedRunIds(): Flow<List<Long>>

    @Query("SELECT runId FROM done_session WHERE runId IS NOT NULL")
    suspend fun completedRunIds(): List<Long>

    @Query("DELETE FROM done_session WHERE runId = :runId")
    suspend fun deleteByRun(runId: Long)
}

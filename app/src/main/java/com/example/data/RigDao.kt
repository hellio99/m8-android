package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RigDao {

    // FM-1 Patches
    @Query("SELECT * FROM fm_patches ORDER BY isFactory DESC, updatedAt DESC")
    fun observePatches(): Flow<List<FmPatchEntity>>

    @Query("SELECT COUNT(*) FROM fm_patches")
    suspend fun countPatches(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPatch(patch: FmPatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPatches(patches: List<FmPatchEntity>)

    @Query("DELETE FROM fm_patches WHERE id = :id")
    suspend fun deletePatch(id: Long)

    // M8 Projects
    @Query("SELECT * FROM m8_projects ORDER BY updatedAt DESC")
    fun observeM8Projects(): Flow<List<M8ProjectEntity>>

    @Query("SELECT COUNT(*) FROM m8_projects")
    suspend fun countM8Projects(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertM8Project(project: M8ProjectEntity): Long

    // SMK-37 Presets
    @Query("SELECT * FROM smk_presets ORDER BY updatedAt DESC")
    fun observeSmkPresets(): Flow<List<SmkPresetEntity>>

    @Query("SELECT COUNT(*) FROM smk_presets")
    suspend fun countSmkPresets(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmkPreset(preset: SmkPresetEntity): Long

    // Rig Routing Config
    @Query("SELECT * FROM rig_routings WHERE id = 1 LIMIT 1")
    fun observeRouting(): Flow<RigRoutingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRouting(routing: RigRoutingEntity)
}

package com.example.data

import com.example.data.RigJsonCodec.toEntity
import com.example.data.RigJsonCodec.toModel
import com.example.model.FactoryPatches
import com.example.model.FmPatch
import com.example.model.M8Project
import com.example.model.MidiClockMode
import com.example.model.SmkMappingPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class RigRoutingState(
    val name: String = "FM-1 + M8 + SMK-37 LIVE",
    val clockMode: MidiClockMode = MidiClockMode.SEND_M8,
    val activeRoutes: Set<String> = RigJsonCodec.defaultRoutes(),
    val fm1Channel: Int = 1,
    val m8ControlChannel: Int = 2,
    val smkChannel: Int = 1
)

class RigRepository(private val dao: RigDao) {

    val patches: Flow<List<FmPatch>> = dao.observePatches().map { list ->
        list.map { it.toModel() }
    }

    val m8Projects: Flow<List<M8Project>> = dao.observeM8Projects().map { list ->
        list.map { it.toModel() }
    }

    val smkPresets: Flow<List<SmkMappingPreset>> = dao.observeSmkPresets().map { list ->
        list.map { it.toModel() }
    }

    val routingState: Flow<RigRoutingState> = dao.observeRouting().map { entity ->
        if (entity == null) {
            RigRoutingState()
        } else {
            RigRoutingState(
                name = entity.name,
                clockMode = runCatching { MidiClockMode.valueOf(entity.clockMode) }.getOrDefault(MidiClockMode.SEND_M8),
                activeRoutes = RigJsonCodec.decodeRoutes(entity.routesJson),
                fm1Channel = entity.fm1Channel,
                m8ControlChannel = entity.m8ControlChannel,
                smkChannel = entity.smkChannel
            )
        }
    }

    suspend fun ensureSeeded() {
        if (dao.countPatches() == 0) {
            dao.upsertPatches(FactoryPatches.patches.map { it.toEntity() })
        }
        if (dao.countM8Projects() == 0) {
            dao.upsertM8Project(M8Project().toEntity())
        }
        if (dao.countSmkPresets() == 0) {
            dao.upsertSmkPreset(SmkMappingPreset().toEntity())
        }
        dao.upsertRouting(RigJsonCodec.defaultRoutingEntity())
    }

    suspend fun savePatch(patch: FmPatch): Long =
        dao.upsertPatch(patch.copy(updatedAt = System.currentTimeMillis()).toEntity())

    suspend fun savePatches(patches: List<FmPatch>) {
        val now = System.currentTimeMillis()
        dao.upsertPatches(patches.mapIndexed { idx, p ->
            p.copy(id = 0L, isFactory = false, updatedAt = now + idx).toEntity()
        })
    }

    suspend fun deletePatch(id: Long) = dao.deletePatch(id)

    suspend fun saveM8Project(project: M8Project): Long = dao.upsertM8Project(project.toEntity())

    suspend fun saveSmkPreset(preset: SmkMappingPreset): Long = dao.upsertSmkPreset(preset.toEntity())

    suspend fun saveRouting(state: RigRoutingState) {
        dao.upsertRouting(
            RigRoutingEntity(
                id = 1L,
                name = state.name,
                clockMode = state.clockMode.name,
                routesJson = RigJsonCodec.encodeRoutes(state.activeRoutes),
                fm1Channel = state.fm1Channel,
                m8ControlChannel = state.m8ControlChannel,
                smkChannel = state.smkChannel,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}

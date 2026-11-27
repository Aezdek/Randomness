package xyz.aezdek.lockin.data.store

import kotlinx.coroutines.flow.Flow
import xyz.aezdek.lockin.model.sync.StudyDoc

/** The single on-device copy of the study data. Writes are atomic and serialised. */
interface DocStore {
    val data: Flow<StudyDoc>
    suspend fun update(transform: (StudyDoc) -> StudyDoc): StudyDoc
}

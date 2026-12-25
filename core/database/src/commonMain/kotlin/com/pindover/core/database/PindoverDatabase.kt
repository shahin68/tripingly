package com.pindover.core.database

import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import com.pindover.core.database.dao.TripDao
import com.pindover.core.database.entity.MarkerEntity
import com.pindover.core.database.entity.TripDayEntity
import com.pindover.core.database.entity.TripEntity
import com.pindover.core.database.entity.TripMemberEntity

/**
 * A cache of the server's data, so schema changes are destructive (the builders use
 * `fallbackToDestructiveMigration`): nothing here is lost that the server doesn't have.
 */
@Database(
    entities = [TripEntity::class, TripDayEntity::class, MarkerEntity::class, TripMemberEntity::class],
    version = 26,
)
@ConstructedBy(PindoverDatabaseConstructor::class)
abstract class PindoverDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
}

@Suppress("KotlinNoActualForExpect")
expect object PindoverDatabaseConstructor : RoomDatabaseConstructor<PindoverDatabase> {
    override fun initialize(): PindoverDatabase
}

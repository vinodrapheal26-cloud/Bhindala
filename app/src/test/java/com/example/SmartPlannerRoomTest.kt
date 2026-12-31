package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BhindlaDatabase
import com.example.data.local.GoalSubtaskEntity
import com.example.data.local.HabitLogEntity
import com.example.data.local.RoutineVersionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartPlannerRoomTest {

    private lateinit var db: BhindlaDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, BhindlaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `habit logs store independently per ownerUid and preserve history`() = runBlocking {
        db.habitLogDao().upsert(HabitLogEntity("userA", "sched1", "2027-01-01", "COMPLETED"))
        db.habitLogDao().upsert(HabitLogEntity("userB", "sched1", "2027-01-01", "NOT_COMPLETED"))
        db.habitLogDao().upsert(HabitLogEntity("userA", "sched1", "2026-12-31", "COMPLETED"))

        val aJan = db.habitLogDao().getOne("userA", "sched1", "2027-01-01")
        val bJan = db.habitLogDao().getOne("userB", "sched1", "2027-01-01")
        val aPrevMonth = db.habitLogDao().getOne("userA", "sched1", "2026-12-31")
        val aUnmarked = db.habitLogDao().getOne("userA", "sched1", "2027-01-02")

        assertEquals("COMPLETED", aJan?.status)
        assertEquals("NOT_COMPLETED", bJan?.status)
        assertEquals("COMPLETED", aPrevMonth?.status)
        assertNull(aUnmarked)
    }

    @Test
    fun `routine versions persist ordered timing history`() = runBlocking {
        db.routineVersionDao().upsert(
            RoutineVersionEntity("v1", "sched1", "userA", "2027-01-01", "Wake Up", "04:00 AM", "04:30 AM", "1,2,3,4,5,6,7", true, 1L)
        )
        db.routineVersionDao().upsert(
            RoutineVersionEntity("v2", "sched1", "userA", "2027-02-01", "Wake Up", "05:00 AM", "05:30 AM", "1,2,3,4,5,6,7", true, 2L)
        )

        val versions = db.routineVersionDao().getForSchedule("sched1")
        assertEquals(2, versions.size)
        assertEquals("04:00 AM", versions[0].startTime)
        assertEquals("05:00 AM", versions[1].startTime)
    }

    @Test
    fun `goal subtasks persist and toggle cleanly`() = runBlocking {
        db.goalSubtaskDao().upsert(GoalSubtaskEntity("st1", "mg1", "userA", "Hindi File", false, 0))
        db.goalSubtaskDao().upsert(GoalSubtaskEntity("st2", "mg1", "userA", "English File", true, 1))

        val loaded = db.goalSubtaskDao().observeAll().first()
        assertEquals(2, loaded.size)
        assertEquals(1, loaded.count { it.completed })

        db.goalSubtaskDao().deleteById("st1")
        assertEquals(1, db.goalSubtaskDao().getForGoal("mg1").size)
    }
}

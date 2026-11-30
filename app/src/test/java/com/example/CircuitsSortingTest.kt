package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.Circuit
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.ui.screens.circuits.CircuitSortMode
import com.example.ui.screens.circuits.CircuitsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CircuitsSortingTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var storeScope: CoroutineScope
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var repository: LuzIslaRepository

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { tmpFolder.newFile("circuits_sort_${System.nanoTime()}.preferences_pb") }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        storeScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `circuits editor sorts by manual order, name, and modality with inactive last`() = runBlocking {
        repository.upsertGroup(
            ScheduleGroup(
                id = "g1",
                name = "G1",
                referenceEpochMillis = 1_700_000_000_000L
            )
        )
        repository.upsertGroup(
            ScheduleGroup(
                id = "g2",
                name = "G2",
                referenceEpochMillis = 1_700_000_000_000L
            )
        )

        val fixtures = listOf(
            Circuit(
                code = "N01",
                customName = "Alfa",
                scheduleType = ScheduleType.NONE,
                isActive = true,
                displayOrder = 0
            ),
            Circuit(
                code = "C01",
                customName = "Zulu",
                scheduleType = ScheduleType.CUSTOM,
                isActive = true,
                displayOrder = 1
            ),
            Circuit(
                code = "F01",
                customName = "Delta",
                scheduleType = ScheduleType.FIXED,
                isActive = true,
                displayOrder = 2
            ),
            Circuit(
                code = "R02",
                customName = "Bravo",
                groupId = "g2",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                displayOrder = 3
            ),
            Circuit(
                code = "R01",
                customName = "Eco",
                groupId = "g1",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                displayOrder = 4
            ),
            Circuit(
                code = "X99",
                customName = "Apagado",
                groupId = "g1",
                scheduleType = ScheduleType.ROTATING,
                isActive = false,
                displayOrder = 0
            )
        )
        fixtures.forEach { repository.upsertCircuit(it) }

        val vm = CircuitsViewModel(context, repository, prefsRepo)

        val manualState = vm.uiState.first { !it.isLoading && it.circuits.size == 6 }
        assertEquals(CircuitSortMode.MANUAL, manualState.sortMode)
        assertEquals(
            listOf("N01", "C01", "F01", "R02", "R01", "X99"),
            manualState.circuits.map { it.code }
        )

        vm.setSortMode(CircuitSortMode.NAME)
        val nameState = vm.uiState.first { it.sortMode == CircuitSortMode.NAME }
        assertEquals(
            listOf("N01", "R02", "F01", "R01", "C01", "X99"),
            nameState.circuits.map { it.code }
        )

        vm.setSortMode(CircuitSortMode.MODALITY)
        val modalityState = vm.uiState.first { it.sortMode == CircuitSortMode.MODALITY }
        assertEquals(
            listOf("R01", "R02", "F01", "C01", "N01", "X99"),
            modalityState.circuits.map { it.code }
        )
    }
}

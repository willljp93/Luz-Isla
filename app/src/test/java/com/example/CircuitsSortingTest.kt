package com.example

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LuzIslaRepository
import com.example.domain.model.Circuit
import com.example.domain.model.CircuitRelation
import com.example.domain.model.ManualException
import com.example.domain.model.RelationType
import com.example.domain.model.ScheduleGroup
import com.example.domain.model.ScheduleType
import com.example.ui.screens.circuits.CircuitModalityFilter
import com.example.ui.screens.circuits.CircuitSortMode
import com.example.ui.screens.circuits.CircuitsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    private val viewModelStores = mutableListOf<ViewModelStore>()

    private fun createViewModel(store: ViewModelStore = ViewModelStore()): CircuitsViewModel {
        viewModelStores += store
        return ViewModelProvider(
            store,
            CircuitsViewModel.Factory(context, repository, prefsRepo)
        )[CircuitsViewModel::class.java]
    }

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val dataStoreFile = tmpFolder.newFile("circuits_sort_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = storeScope,
            produceFile = { dataStoreFile }
        )
        prefsRepo = UserPreferencesRepository(dataStore)
        repository = LuzIslaRepository(db, prefsRepo)
    }

    @After
    fun tearDown() {
        viewModelStores.forEach { it.clear() }
        viewModelStores.clear()
        storeScope.cancel()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `circuits editor defaults to official code natural order and supports manual, name, and modality with inactive last`(): Unit = runBlocking { withTimeout(15_000) {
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
                code = "N10",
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
                code = "N2",
                customName = "Bravo",
                groupId = "g2",
                scheduleType = ScheduleType.ROTATING,
                isActive = true,
                displayOrder = 3
            ),
            Circuit(
                code = "N1",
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

        val vm = createViewModel()

        val defaultState = vm.uiState.first { !it.isLoading && it.circuits.size == 6 }
        assertEquals(CircuitSortMode.CODE, defaultState.sortMode)
        assertEquals(
            listOf("C01", "F01", "N1", "N2", "N10", "X99"),
            defaultState.circuits.map { it.code }
        )

        vm.setSortMode(CircuitSortMode.MANUAL).join()
        val manualState = vm.uiState.first { !it.isLoading && it.sortMode == CircuitSortMode.MANUAL }
        assertEquals(
            listOf("N10", "C01", "F01", "N2", "N1", "X99"),
            manualState.circuits.map { it.code }
        )
        assertEquals(CircuitSortMode.MANUAL.name, prefsRepo.getSnapshot().circuitSortModeKey)

        vm.setSortMode(CircuitSortMode.NAME).join()
        val nameState = vm.uiState.first { !it.isLoading && it.sortMode == CircuitSortMode.NAME }
        assertEquals(
            listOf("N10", "N2", "F01", "N1", "C01", "X99"),
            nameState.circuits.map { it.code }
        )
        assertEquals(CircuitSortMode.NAME.name, prefsRepo.getSnapshot().circuitSortModeKey)

        vm.setSortMode(CircuitSortMode.MODALITY).join()
        val modalityState = vm.uiState.first { !it.isLoading && it.sortMode == CircuitSortMode.MODALITY }
        assertEquals(
            listOf("N1", "N2", "F01", "C01", "N10", "X99"),
            modalityState.circuits.map { it.code }
        )
        assertEquals(CircuitSortMode.MODALITY.name, prefsRepo.getSnapshot().circuitSortModeKey)
    } }

    @Test
    fun `natural code sorting handles case, A1-A100-B10 sequence, unknown preference fallback, and preserves manual displayOrder`(): Unit = runBlocking { withTimeout(15_000) {
        // Fallback when stored key is unrecognized
        prefsRepo.setCircuitSortMode("UNSUPPORTED_LEGACY_KEY")
        assertEquals("CODE", prefsRepo.getSnapshot().circuitSortModeKey)

        val codes = listOf("B10", "A100", "a2", "A10", "B1", "A3", "a20", "A1", "B2")
        codes.forEachIndexed { index, code ->
            repository.upsertCircuit(
                Circuit(
                    code = code,
                    customName = "Circuito $index",
                    scheduleType = ScheduleType.FIXED,
                    isActive = true,
                    isFavorite = code.startsWith("B", ignoreCase = true),
                    displayOrder = index
                )
            )
        }

        val store1 = ViewModelStore()
        val vm = createViewModel(store1)
        val initial = vm.uiState.first { !it.isLoading && it.circuits.size == codes.size }
        assertEquals(CircuitSortMode.CODE, initial.sortMode)
        assertEquals(
            listOf("A1", "A2", "A3", "A10", "A20", "A100", "B1", "B2", "B10"),
            initial.circuits.map { it.code }
        )
        assertTrue(CircuitsViewModel.compareCodesNaturally("a2", "A1") > 0)
        assertTrue(CircuitsViewModel.compareCodesNaturally("a2", "A10") < 0)
        assertTrue(CircuitsViewModel.compareCodesNaturally("a10", "b2") < 0)

        // Favorites + search continue working inside CODE sort
        vm.setFavoritesOnly(true)
        val favOnly = vm.uiState.first { it.favoritesOnly && it.circuits.size == 3 }
        assertEquals(listOf("B1", "B2", "B10"), favOnly.circuits.map { it.code })
        vm.setFavoritesOnly(false)

        vm.updateSearch("a2")
        val filtered = vm.uiState.first { it.searchQuery == "a2" && !it.favoritesOnly && it.circuits.size == 2 }
        assertEquals(listOf("A2", "A20"), filtered.circuits.map { it.code })
        vm.updateSearch("")

        // Switching to MANUAL preserves original displayOrder and allows manual move without corruption
        vm.setSortMode(CircuitSortMode.MANUAL).join()
        val manualBefore = vm.uiState.first {
            !it.isLoading &&
                it.sortMode == CircuitSortMode.MANUAL &&
                it.searchQuery.isEmpty() &&
                !it.favoritesOnly
        }
        assertEquals(codes.map { it.uppercase() }, manualBefore.circuits.map { it.code })

        vm.moveOrder("A100", up = true)
        val manualMoved = vm.uiState.first {
            it.sortMode == CircuitSortMode.MANUAL &&
                it.circuits.map { c -> c.code }.take(2) == listOf("A100", "B10")
        }
        val persistedManualOrder = manualMoved.circuits.map { it.code }
        assertEquals(CircuitSortMode.MANUAL.name, prefsRepo.getSnapshot().circuitSortModeKey)

        // Recreate ViewModel to verify persisted sortMode (MANUAL) survives restart
        // Clear previous ViewModel to prevent leaked jobs/observers across restart simulation
        store1.clear()
        viewModelStores.remove(store1)

        val storeRestored = ViewModelStore()
        val vmRestored = createViewModel(storeRestored)
        val restoredManual = vmRestored.uiState.first {
            !it.isLoading && it.sortMode == CircuitSortMode.MANUAL && it.circuits.size == codes.size
        }
        assertEquals(CircuitSortMode.MANUAL, restoredManual.sortMode)
        assertEquals(persistedManualOrder, restoredManual.circuits.map { it.code })

        // Switch back to CODE and confirm manual displayOrder stays intact when returning to MANUAL
        vmRestored.setSortMode(CircuitSortMode.CODE).join()
        assertEquals(CircuitSortMode.CODE.name, prefsRepo.getSnapshot().circuitSortModeKey)
        val backToCode = vmRestored.uiState.first {
            !it.isLoading && it.sortMode == CircuitSortMode.CODE && it.circuits.size == codes.size
        }
        assertEquals(
            listOf("A1", "A2", "A3", "A10", "A20", "A100", "B1", "B2", "B10"),
            backToCode.circuits.map { it.code }
        )

        vmRestored.setSortMode(CircuitSortMode.MANUAL).join()
        assertEquals(CircuitSortMode.MANUAL.name, prefsRepo.getSnapshot().circuitSortModeKey)
        val backToManual = vmRestored.uiState.first {
            !it.isLoading && it.sortMode == CircuitSortMode.MANUAL && it.circuits.size == codes.size
        }
        assertEquals(persistedManualOrder, backToManual.circuits.map { it.code })
    } }

    @Test
    fun `customized filter includes only relation source circuits and manual exceptions excluding relation targets`(): Unit = runBlocking { withTimeout(15_000) {
        repository.upsertCircuit(Circuit(code = "SRC", customName = "Origen relación", scheduleType = ScheduleType.ROTATING))
        repository.upsertCircuit(Circuit(code = "TGT", customName = "Destino referencia", scheduleType = ScheduleType.ROTATING))
        repository.upsertCircuit(Circuit(code = "EXC", customName = "Con excepción", scheduleType = ScheduleType.FIXED))
        repository.upsertCircuit(Circuit(code = "PLAIN", customName = "Normal", scheduleType = ScheduleType.FIXED))

        repository.upsertRelation(
            CircuitRelation(
                id = "rel-1",
                sourceCircuitCode = "SRC",
                targetCircuitCode = "TGT",
                relationType = RelationType.MISMO_HORARIO,
                syncRuleEnabled = true
            )
        )
        repository.upsertManualException(
            ManualException(
                id = "exc-1",
                circuitCode = "EXC",
                dateEpochDay = 20_000L,
                startMinuteOfDay = 0,
                endMinuteOfDay = 120,
                hasService = true
            )
        )

        val vm = createViewModel()
        val initial = vm.uiState.first { !it.isLoading && it.allCircuits.size == 4 }
        assertEquals(2, initial.modalityFilterCounts[CircuitModalityFilter.CUSTOMIZED])

        vm.selectModalityFilter(CircuitModalityFilter.CUSTOMIZED)
        val filtered = vm.uiState.first { it.selectedModalityFilter == CircuitModalityFilter.CUSTOMIZED }
        assertEquals(listOf("EXC", "SRC"), filtered.circuits.map { it.code })
    } }
}

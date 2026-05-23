package com.example.luxuryhotelmanager.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.data.repository.RoomRepository
import com.example.luxuryhotelmanager.export.ExcelExporter
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.*

data class DashboardState(
    val activeGuests: Int = 0, val todayCheckIns: Int = 0, val todayCheckOuts: Int = 0,
    val availableRooms: Int = 0, val occupiedRooms: Int = 0, val totalRooms: Int = 0,
    val todayRevenue: Double = 0.0, val monthlyRevenue: Double = 0.0,
    val pendingPayments: Int = 0, val occupancyRate: Float = 0f
)

class DashboardViewModel(
    private val guestRepo: GuestRepository,
    private val roomRepo: RoomRepository
) : ViewModel() {
    private val _state = MutableStateFlow(DashboardState())
    val state = _state.asStateFlow()

    init { loadDashboard() }

    private fun loadDashboard() {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val startOfDay = cal.timeInMillis
        val endOfDay = startOfDay + 86400000L
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val startOfMonth = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val endOfMonth = cal.timeInMillis

        viewModelScope.launch {
            // Combine first 5 guest-related flows
            val guestStats = combine(
                guestRepo.getActiveGuestCount(),
                guestRepo.getTodayCheckInCount(startOfDay, endOfDay),
                guestRepo.getTodayCheckOutCount(startOfDay, endOfDay),
                guestRepo.getPendingPaymentCount(),
                guestRepo.getTodayRevenue(startOfDay, endOfDay)
            ) { active, checkIns, checkOuts, pending, todayRev ->
                Triple(active to checkIns, checkOuts to pending, todayRev)
            }

            // Combine room + monthly revenue flows
            val roomStats = combine(
                roomRepo.getAvailableRoomCount(),
                roomRepo.getOccupiedRoomCount(),
                roomRepo.getTotalRoomCount(),
                guestRepo.getMonthlyRevenue(startOfMonth, endOfMonth)
            ) { available, occupied, total, monthRev ->
                val occ = if (total > 0) occupied.toFloat() / total.toFloat() else 0f
                listOf(available.toDouble(), occupied.toDouble(), total.toDouble(), monthRev, occ.toDouble())
            }

            // Combine the two combined flows into a single atomic emission
            combine(guestStats, roomStats) { (guestPair1, guestPair2, todayRev), roomList ->
                val (active, checkIns) = guestPair1
                val (checkOuts, pending) = guestPair2
                val available = roomList[0].toInt()
                val occupied  = roomList[1].toInt()
                val total     = roomList[2].toInt()
                val monthRev  = roomList[3]
                val occ       = roomList[4].toFloat()
                DashboardState(
                    activeGuests    = active,
                    todayCheckIns   = checkIns,
                    todayCheckOuts  = checkOuts,
                    pendingPayments = pending,
                    availableRooms  = available,
                    occupiedRooms   = occupied,
                    totalRooms      = total,
                    todayRevenue    = todayRev,
                    monthlyRevenue  = monthRev,
                    occupancyRate   = occ
                )
            }.collect { newState -> _state.value = newState }
        }
    }

    /** Export guests by date range to Excel. Returns the generated file or null. */
    suspend fun exportGuestsByDateRange(context: Context, startMs: Long, endMs: Long): File? {
        val guests = guestRepo.getGuestsByDateRange(startMs, endMs)
        return ExcelExporter.exportByDateRange(context, guests, startMs, endMs)
    }

    class Factory(private val gR: GuestRepository, private val rR: RoomRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = DashboardViewModel(gR, rR) as T
    }
}

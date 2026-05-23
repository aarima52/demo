package com.example.luxuryhotelmanager.ui.advancebooking

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.luxuryhotelmanager.data.entity.AdvanceBookingEntity
import com.example.luxuryhotelmanager.data.repository.AdvanceBookingRepository
import com.example.luxuryhotelmanager.reminder.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AdvanceBookingViewModel(
    private val repository: AdvanceBookingRepository
) : ViewModel() {

    private val _bookings = MutableStateFlow<List<AdvanceBookingEntity>>(emptyList())
    val bookings: StateFlow<List<AdvanceBookingEntity>> = _bookings.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getUpcomingBookings().collect {
                _bookings.value = it
            }
        }
    }

    fun addAdvanceBooking(context: Context, booking: AdvanceBookingEntity) {
        viewModelScope.launch {
            val id = repository.insertBooking(booking)
            if (booking.reminderTimeMs > System.currentTimeMillis()) {
                val scheduler = ReminderScheduler(context)
                scheduler.scheduleReminder(id, booking.guestName, booking.reminderTimeMs)
            }
        }
    }

    fun markAsCheckedIn(context: Context, booking: AdvanceBookingEntity) {
        viewModelScope.launch {
            repository.updateBooking(booking.copy(status = "CHECKED_IN"))
            // Cancel reminder since they arrived
            ReminderScheduler(context).cancelReminder(booking.id)
        }
    }

    fun deleteBooking(context: Context, booking: AdvanceBookingEntity) {
        viewModelScope.launch {
            repository.deleteBooking(booking)
            ReminderScheduler(context).cancelReminder(booking.id)
        }
    }

    class Factory(private val repository: AdvanceBookingRepository) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AdvanceBookingViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return AdvanceBookingViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

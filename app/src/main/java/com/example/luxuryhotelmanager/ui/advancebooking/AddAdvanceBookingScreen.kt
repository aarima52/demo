package com.example.luxuryhotelmanager.ui.advancebooking

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.data.entity.AdvanceBookingEntity
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.GoldGradientButton
import com.example.luxuryhotelmanager.ui.components.LuxuryTextField
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAdvanceBookingScreen(
    viewModel: AdvanceBookingViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var guestName by remember { mutableStateOf("") }
    var mobileNumber by remember { mutableStateOf("") }
    var roomPreferences by remember { mutableStateOf("") }
    var advanceAmount by remember { mutableStateOf("") }

    var checkInTimeMs by remember { mutableStateOf(System.currentTimeMillis() + 86400000L) } // Tomorrow
    var checkOutTimeMs by remember { mutableStateOf(System.currentTimeMillis() + 172800000L) } // Day after
    var reminderTimeMs by remember { mutableStateOf(System.currentTimeMillis() + 3600000L) } // 1 hour from now

    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Advance Booking", color = OffWhite) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = LuxuryGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RichBlack)
            )
        },
        containerColor = RichBlack
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scrollState)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Guest Details", style = MaterialTheme.typography.titleMedium, color = LuxuryGold, fontWeight = FontWeight.Bold)

            LuxuryTextField(
                value = guestName,
                onValueChange = { guestName = it },
                label = "Guest Full Name",
                leadingIcon = Icons.Default.Person
            )

            LuxuryTextField(
                value = mobileNumber,
                onValueChange = { mobileNumber = it },
                label = "Mobile Number",
                leadingIcon = Icons.Default.Phone,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )

            LuxuryTextField(
                value = roomPreferences,
                onValueChange = { roomPreferences = it },
                label = "Room Preferences (e.g. Deluxe, Sea view)",
                leadingIcon = Icons.Default.Bed
            )

            LuxuryTextField(
                value = advanceAmount,
                onValueChange = { advanceAmount = it },
                label = "Advance Amount Paid (₹)",
                leadingIcon = Icons.Default.CurrencyRupee,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Spacer(Modifier.height(8.dp))
            Text("Stay Dates", style = MaterialTheme.typography.titleMedium, color = LuxuryGold, fontWeight = FontWeight.Bold)

            DateTimePickerField(
                context = context,
                label = "Expected Check-in",
                currentMs = checkInTimeMs,
                onTimeSelected = { checkInTimeMs = it }
            )

            DateTimePickerField(
                context = context,
                label = "Expected Check-out",
                currentMs = checkOutTimeMs,
                onTimeSelected = { checkOutTimeMs = it }
            )

            Spacer(Modifier.height(8.dp))
            Text("Reminder Settings", style = MaterialTheme.typography.titleMedium, color = LuxuryGold, fontWeight = FontWeight.Bold)
            Text("Set an exact time to receive a notification reminder for this booking.", color = CoolGray, style = MaterialTheme.typography.bodySmall)

            DateTimePickerField(
                context = context,
                label = "Reminder Time",
                currentMs = reminderTimeMs,
                onTimeSelected = { reminderTimeMs = it }
            )

            Spacer(Modifier.height(24.dp))

            GoldGradientButton(
                text = "Save Booking & Set Reminder",
                icon = Icons.Default.Save,
                modifier = Modifier.fillMaxWidth(),
                enabled = guestName.isNotBlank() && mobileNumber.isNotBlank(),
                onClick = {
                    val amount = advanceAmount.toDoubleOrNull() ?: 0.0
                    if (amount < 0) {
                        Toast.makeText(context, "Invalid advance amount", Toast.LENGTH_SHORT).show()
                        return@GoldGradientButton
                    }
                    if (reminderTimeMs < System.currentTimeMillis()) {
                        Toast.makeText(context, "Reminder time cannot be in the past", Toast.LENGTH_SHORT).show()
                        return@GoldGradientButton
                    }

                    val booking = AdvanceBookingEntity(
                        guestName = guestName.trim(),
                        mobileNumber = mobileNumber.trim(),
                        roomPreferences = roomPreferences.trim(),
                        expectedCheckInTime = checkInTimeMs,
                        expectedCheckOutTime = checkOutTimeMs,
                        advanceAmountPaid = amount,
                        reminderTimeMs = reminderTimeMs,
                        status = "UPCOMING"
                    )
                    
                    viewModel.addAdvanceBooking(context, booking)
                    Toast.makeText(context, "Booking Saved!", Toast.LENGTH_SHORT).show()
                    onBack()
                }
            )
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun DateTimePickerField(
    context: Context,
    label: String,
    currentMs: Long,
    onTimeSelected: (Long) -> Unit
) {
    val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val calendar = Calendar.getInstance().apply { timeInMillis = currentMs }

    OutlinedButton(
        onClick = {
            DatePickerDialog(
                context,
                { _, year, month, dayOfMonth ->
                    calendar.set(Calendar.YEAR, year)
                    calendar.set(Calendar.MONTH, month)
                    calendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)

                    TimePickerDialog(
                        context,
                        { _, hourOfDay, minute ->
                            calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                            calendar.set(Calendar.MINUTE, minute)
                            onTimeSelected(calendar.timeInMillis)
                        },
                        calendar.get(Calendar.HOUR_OF_DAY),
                        calendar.get(Calendar.MINUTE),
                        false
                    ).show()
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).apply {
                datePicker.minDate = System.currentTimeMillis() - 1000 // Cannot pick past dates
            }.show()
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = OffWhite),
        shape = MaterialTheme.shapes.medium
    ) {
        Icon(Icons.Default.Event, null, tint = LuxuryGold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = CoolGray)
            Text(dateFormat.format(Date(currentMs)), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

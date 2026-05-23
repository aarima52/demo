package com.example.luxuryhotelmanager.ui.scanner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.theme.*
import com.example.luxuryhotelmanager.ui.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrReviewScreen(
    extractedData: ExtractedIdData,
    onConfirmed: (ExtractedIdData) -> Unit,
    onRescan: () -> Unit,
    onBack: () -> Unit
) {
    var fullName by remember { mutableStateOf(extractedData.fullName) }
    var dob by remember { mutableStateOf(extractedData.dob) }
    var gender by remember { mutableStateOf(extractedData.gender) }
    var address by remember { mutableStateOf(extractedData.address) }
    var documentNumber by remember { mutableStateOf(extractedData.documentNumber) }
    var mobileNumber by remember { mutableStateOf(extractedData.mobileNumber) }
    var fatherName by remember { mutableStateOf(extractedData.fatherName) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Review Scanned Data", color = OffWhite) },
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
            Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Brush.verticalGradient(listOf(RichBlack, DarkCharcoal)))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LuxuryCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DocumentScanner, null, tint = LuxuryGold, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "OCR Review — ${extractedData.documentType.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = LuxuryGold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Please review and correct the scanned fields before proceeding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = CoolGray
                )
                if (extractedData.confidenceScore > 0f) {
                    Spacer(Modifier.height(6.dp))
                    val confColor = when {
                        extractedData.confidenceScore >= 0.8f -> LuxuryGreen
                        extractedData.confidenceScore >= 0.5f -> LuxuryOrange
                        else -> LuxuryRed
                    }
                    Text(
                        "OCR Confidence: ${(extractedData.confidenceScore * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = confColor
                    )
                }
            }

            LuxuryCard {
                Text("Guest Information", color = LuxuryGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))

                LuxuryTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = "Full Name",
                    leadingIcon = Icons.Default.Person
                )
                Spacer(Modifier.height(10.dp))

                LuxuryTextField(
                    value = dob,
                    onValueChange = { dob = it },
                    label = "Date of Birth (DD/MM/YYYY)",
                    leadingIcon = Icons.Default.CalendarToday
                )
                Spacer(Modifier.height(10.dp))

                LuxuryTextField(
                    value = gender,
                    onValueChange = { gender = it },
                    label = "Gender",
                    leadingIcon = Icons.Default.Person
                )
                Spacer(Modifier.height(10.dp))

                LuxuryTextField(
                    value = fatherName,
                    onValueChange = { fatherName = it },
                    label = "Father / Parent Name",
                    leadingIcon = Icons.Default.FamilyRestroom
                )
                Spacer(Modifier.height(10.dp))

                LuxuryTextField(
                    value = mobileNumber,
                    onValueChange = { mobileNumber = it },
                    label = "Mobile Number",
                    leadingIcon = Icons.Default.Phone
                )
                Spacer(Modifier.height(10.dp))

                LuxuryTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = "Address",
                    leadingIcon = Icons.Default.Home,
                    singleLine = false,
                    maxLines = 3
                )
            }

            LuxuryCard {
                Text("Document Details", color = LuxuryGold, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))

                LuxuryTextField(
                    value = documentNumber,
                    onValueChange = { documentNumber = it },
                    label = "Document Number",
                    leadingIcon = Icons.Default.Badge
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onRescan,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LuxuryOrange)
                ) {
                    Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rescan")
                }
                GoldGradientButton(
                    text = "Confirm & Use",
                    onClick = {
                        val updated = extractedData.copy(
                            fullName = fullName,
                            dob = dob,
                            gender = gender,
                            address = address,
                            documentNumber = documentNumber,
                            mobileNumber = mobileNumber,
                            fatherName = fatherName,
                            parentName = fatherName
                        )
                        onConfirmed(updated)
                    },
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Check
                )
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

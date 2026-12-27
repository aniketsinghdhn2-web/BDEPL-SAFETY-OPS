package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.IdProofType
import com.example.data.JobRole
import com.example.data.ShiftOption
import com.example.data.UserProfile
import com.example.data.ZoneOption
import com.example.ui.components.ShiftSelectorRow
import com.example.ui.components.ZoneSelectorRow
import com.example.util.PhotoProofPickerSection

@Composable
fun OnboardingScreen(
    existingProfile: UserProfile?,
    fallbackName: String,
    email: String,
    isSubmitting: Boolean,
    onSubmitProfile: (
        displayName: String,
        jobRole: JobRole,
        spNumber: String,
        workOrderNo: String,
        idProofType: IdProofType,
        idProofNumber: String,
        profilePhotoBase64: String,
        idProofPhotoBase64: String,
        assignedZone: ZoneOption,
        shiftPreference: ShiftOption,
    ) -> Unit,
    onSignOut: () -> Unit,
) {
    var displayName by remember(existingProfile) {
        mutableStateOf(
            existingProfile?.displayName?.ifBlank { fallbackName } ?: fallbackName
        )
    }
    var selectedRole by remember(existingProfile) {
        mutableStateOf(JobRole.fromRaw(existingProfile?.jobRole ?: JobRole.OPERATOR.code))
    }
    var spNumber by remember(existingProfile) {
        mutableStateOf(existingProfile?.spNumber?.ifBlank { existingProfile.employeeCode }.orEmpty())
    }
    var workOrderNo by remember(existingProfile) {
        mutableStateOf(existingProfile?.workOrderNo.orEmpty())
    }
    var idProofType by remember(existingProfile) {
        mutableStateOf(IdProofType.fromRaw(existingProfile?.idProofType ?: IdProofType.SP_CARD.code))
    }
    var idProofNumber by remember(existingProfile) {
        mutableStateOf(existingProfile?.idProofNumber.orEmpty())
    }
    var profilePhotoBase64 by remember(existingProfile) {
        mutableStateOf(existingProfile?.profilePhotoBase64.orEmpty())
    }
    var idProofPhotoBase64 by remember(existingProfile) {
        mutableStateOf(existingProfile?.idProofPhotoBase64.orEmpty())
    }
    var selectedZone by remember(existingProfile) {
        mutableStateOf(ZoneOption.fromRaw(existingProfile?.assignedZone ?: ZoneOption.PLANT_10KM.code))
    }
    var selectedShift by remember(existingProfile) {
        mutableStateOf(ShiftOption.fromRaw(existingProfile?.shiftPreference ?: ShiftOption.SHIFT_A.code))
    }

    val hasValidName = displayName.trim().length >= 2
    val hasWorkRef = spNumber.isNotBlank() || workOrderNo.isNotBlank() || idProofNumber.isNotBlank()
    val canSubmit = hasValidName && hasWorkRef && !isSubmitting

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Complete Your Profile",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Select your role and submit your work credentials for administrator verification. Once approved, you will gain access to the Black Diamond Operations Hub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Personal & Role Section
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "1. Role & Basic Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 80) displayName = it },
                        label = { Text("Full Name *") },
                        placeholder = { Text("Enter your full name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )

                    Text(
                        text = "Select Your Role / Profile *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        JobRole.entries.forEach { role ->
                            FilterChip(
                                selected = selectedRole == role,
                                onClick = { selectedRole = role },
                                label = { Text(role.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_role_${role.code.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "Assigned Site / Zone",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ZoneSelectorRow(selected = selectedZone, onSelect = { selectedZone = it })

                    Text(
                        text = "Preferred Shift",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    ShiftSelectorRow(selected = selectedShift, onSelect = { selectedShift = it })
                }
            }

            // Work Credentials & ID Proof Section
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "2. Work Reference & ID Proof",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Provide at least one identifier (SP Number, Work Order Number, or ID Proof Number).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = spNumber,
                        onValueChange = { if (it.length <= 48) spNumber = it.uppercase() },
                        label = { Text("SP Number / Employee ID") },
                        placeholder = { Text("e.g., SP-2048") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_sp_input")
                    )

                    OutlinedTextField(
                        value = workOrderNo,
                        onValueChange = { if (it.length <= 64) workOrderNo = it.uppercase() },
                        label = { Text("Work Order Number") },
                        placeholder = { Text("e.g., WO/TSL/2026/089") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_wo_input")
                    )

                    Text(
                        text = "ID Proof Type",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IdProofType.entries.forEach { proof ->
                            FilterChip(
                                selected = idProofType == proof,
                                onClick = { idProofType = proof },
                                label = { Text(proof.label) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("onboarding_idtype_${proof.code.lowercase()}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = idProofNumber,
                        onValueChange = { if (it.length <= 48) idProofNumber = it.uppercase() },
                        label = { Text("${idProofType.label} Number") },
                        placeholder = { Text(idProofType.hint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_idnum_input")
                    )

                    if (idProofType == IdProofType.AADHAAR_MASKED) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PrivacyTip,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Privacy Notice: For Aadhaar verification, please enter only the last 4 digits and upload a masked copy with the first 8 digits covered.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Photos Section
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "3. Photo Verification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    PhotoProofPickerSection(
                        photoBase64 = profilePhotoBase64,
                        photoCaption = "",
                        onPhotoChanged = { profilePhotoBase64 = it },
                        onCaptionChanged = {},
                        title = "Profile Photo (Optional)",
                        showCaption = false
                    )

                    HorizontalDivider()

                    PhotoProofPickerSection(
                        photoBase64 = idProofPhotoBase64,
                        photoCaption = "",
                        onPhotoChanged = { idProofPhotoBase64 = it },
                        onCaptionChanged = {},
                        title = "ID Proof / SP Card / Work Order Photo (Optional)",
                        showCaption = false
                    )
                }
            }

            Button(
                onClick = {
                    onSubmitProfile(
                        displayName,
                        selectedRole,
                        spNumber,
                        workOrderNo,
                        idProofType,
                        idProofNumber,
                        profilePhotoBase64,
                        idProofPhotoBase64,
                        selectedZone,
                        selectedShift
                    )
                },
                enabled = canSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("onboarding_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Submitting...")
                } else {
                    Text("Submit Profile for Approval")
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_signout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

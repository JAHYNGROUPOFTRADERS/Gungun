package com.gungun.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gungun.music.R
import com.gungun.music.domain.model.AppSettings
import com.gungun.music.ui.components.GlassButton
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunRadii
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

@Composable
fun AccountScreen(
    settings: AppSettings,
    onSaveProfile: (name: String, age: String, bio: String) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 160.dp)
) {
    val palette = GungunTheme.palette
    var isEditing by remember { mutableStateOf(false) }
    var draftName by remember(settings.userName) { mutableStateOf(settings.userName) }
    var draftAge by remember(settings.userAge) { mutableStateOf(settings.userAge) }
    var draftBio by remember(settings.userBio) { mutableStateOf(settings.userBio) }

    val displayName = settings.userName.ifBlank { "Music Lover" }
    val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "G"
    val context = LocalContext.current
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "2.0.4"
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.glassBorderStrong,
        focusedContainerColor = palette.surfaceGlassElevated,
        unfocusedContainerColor = palette.surfaceGlass,
        focusedTextColor = palette.primaryText,
        unfocusedTextColor = palette.primaryText
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = GungunSpacing.md,
            end = GungunSpacing.md,
            top = GungunSpacing.sm,
            bottom = contentPadding.calculateBottomPadding()
        ),
        verticalArrangement = Arrangement.spacedBy(GungunSpacing.md)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Account",
                    style = MaterialTheme.typography.displayLarge,
                    color = palette.primaryText
                )
                if (!isEditing) {
                    GlassIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "Edit profile",
                        onClick = {
                            draftName = settings.userName
                            draftAge = settings.userAge
                            draftBio = settings.userBio
                            isEditing = true
                        }
                    )
                }
            }
        }

        // Profile Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                if (!isEditing) {
                    Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent.copy(alpha = 0.22f))
                                    .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = initial,
                                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accent
                                )
                            }
                            Spacer(modifier = Modifier.width(GungunSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = palette.primaryText
                                )
                                if (settings.userAge.isNotBlank()) {
                                    Text(
                                        text = "Age: ${settings.userAge}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.secondaryText
                                    )
                                }
                            }
                        }

                        if (settings.userBio.isNotBlank()) {
                            Text(
                                text = settings.userBio,
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.primaryText
                            )
                        } else {
                            Text(
                                text = "Tap the pencil icon to add your age and bio.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.secondaryText
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                        Text(
                            text = "Edit Profile",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.accent
                        )
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { draftName = it },
                            label = { Text("Name", color = palette.secondaryText) },
                            singleLine = true,
                            shape = RoundedCornerShape(GungunRadii.md),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draftAge,
                            onValueChange = { value ->
                                draftAge = value.filter { it.isDigit() }.take(3)
                            },
                            label = { Text("Age", color = palette.secondaryText) },
                            singleLine = true,
                            shape = RoundedCornerShape(GungunRadii.md),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = draftBio,
                            onValueChange = { draftBio = it },
                            label = { Text("Bio", color = palette.secondaryText) },
                            placeholder = { Text("Write something about yourself…", color = palette.secondaryText) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(GungunRadii.md),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(GungunSpacing.xs)
                        ) {
                            GlassButton(
                                text = "Cancel",
                                icon = Icons.Rounded.Close,
                                onClick = { isEditing = false },
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(
                                text = "Save",
                                icon = Icons.Rounded.Check,
                                primary = true,
                                onClick = {
                                    onSaveProfile(draftName, draftAge, draftBio)
                                    isEditing = false
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // About & Version section (ONLY shown at the bottom of Account)
        item {
            Spacer(modifier = Modifier.height(GungunSpacing.sm))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_gungun_logo),
                            contentDescription = "Stealth logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(GungunRadii.md))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Stealth",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.primaryText
                            )
                            Text(
                                text = "Your Music. Your Mood. Your Rules.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.accent
                            )
                            Text(
                                text = "Version $versionName",
                                style = GungunMonoStyle,
                                color = palette.secondaryText
                            )
                        }
                    }
                    Text(
                        text = "made by Yathartha and it's a gift to 28th april",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.secondaryText
                    )
                }
            }
        }
    }
}

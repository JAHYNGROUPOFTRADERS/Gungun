package com.gungun.music.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.gungun.music.ui.components.GlassCard
import com.gungun.music.ui.components.GlassIconButton
import com.gungun.music.ui.components.GungunBackground
import com.gungun.music.ui.theme.GungunMonoStyle
import com.gungun.music.ui.theme.GungunSpacing
import com.gungun.music.ui.theme.GungunTheme

data class OpenSourceNotice(
    val name: String,
    val artifact: String,
    val version: String,
    val developer: String,
    val licenseName: String,
    val licenseUrl: String,
    val repoUrl: String,
    val note: String? = null
)

private val verifiedNotices = listOf(
    OpenSourceNotice(
        name = "AndroidX Core KTX",
        artifact = "androidx.core:core-ktx",
        version = "1.20.0",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "AndroidX Lifecycle",
        artifact = "androidx.lifecycle:lifecycle-runtime-{ktx,compose}",
        version = "2.11.1",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "AndroidX Activity Compose",
        artifact = "androidx.activity:activity-compose",
        version = "1.13.1",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "Jetpack Compose BOM & Material 3",
        artifact = "androidx.compose:compose-bom",
        version = "2026.11.01",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "AndroidX Media3 (ExoPlayer & Session)",
        artifact = "androidx.media3:media3-{exoplayer,session,ui,ui-compose-material3}",
        version = "1.11.0",
        developer = "Google / Media3",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/androidx/media"
    ),
    OpenSourceNotice(
        name = "AndroidX Room",
        artifact = "androidx.room:room-{runtime,ktx,compiler}",
        version = "2.8.5",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "AndroidX Navigation Compose",
        artifact = "androidx.navigation:navigation-compose",
        version = "2.10.2",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "AndroidX DataStore Preferences",
        artifact = "androidx.datastore:datastore-preferences",
        version = "1.2.1",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support"
    ),
    OpenSourceNotice(
        name = "AndroidX WorkManager",
        artifact = "androidx.work:work-runtime-ktx",
        version = "2.12.0",
        developer = "Google / AndroidX",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://android.googlesource.com/platform/frameworks/support",
        note = "Scheduled for removal (unused in source)."
    ),
    OpenSourceNotice(
        name = "Kotlin Standard Library",
        artifact = "org.jetbrains.kotlin:kotlin-stdlib",
        version = "2.3.20",
        developer = "JetBrains",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/JetBrains/kotlin"
    ),
    OpenSourceNotice(
        name = "Kotlinx Coroutines",
        artifact = "org.jetbrains.kotlinx:kotlinx-coroutines-{core,android}",
        version = "1.11.0",
        developer = "JetBrains",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/Kotlin/kotlinx.coroutines"
    ),
    OpenSourceNotice(
        name = "Kotlinx Serialization JSON (transitive)",
        artifact = "org.jetbrains.kotlinx:kotlinx-serialization-json-jvm",
        version = "1.9.0",
        developer = "JetBrains",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/Kotlin/kotlinx.serialization"
    ),
    OpenSourceNotice(
        name = "Coil 3",
        artifact = "io.coil-kt.coil3:coil-{compose,network-okhttp}",
        version = "3.7.0",
        developer = "Coil Contributors",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/coil-kt/coil"
    ),
    OpenSourceNotice(
        name = "OkHttp (transitive)",
        artifact = "com.squareup.okhttp3:okhttp-android",
        version = "5.1.0",
        developer = "Square, Inc.",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/square/okhttp"
    ),
    OpenSourceNotice(
        name = "Retrofit & Gson Converter",
        artifact = "com.squareup.retrofit2:{retrofit,converter-gson}",
        version = "3.0.0",
        developer = "Square, Inc.",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        repoUrl = "https://github.com/square/retrofit",
        note = "Scheduled for removal (unused in source)."
    ),
    OpenSourceNotice(
        name = "Protocol Buffers Java (transitive)",
        artifact = "com.google.protobuf:protobuf-java",
        version = "4.32.0",
        developer = "Google",
        licenseName = "BSD 3-Clause License",
        licenseUrl = "https://github.com/protocolbuffers/protobuf/blob/main/LICENSE",
        repoUrl = "https://github.com/protocolbuffers/protobuf"
    ),
    OpenSourceNotice(
        name = "Echo Common Library",
        artifact = "dev.brahmkshatriya.echo:common-android",
        version = "1.0.0",
        developer = "Shivam (brahmkshatriya)",
        licenseName = "Unabandon Public License",
        licenseUrl = "https://github.com/brahmkshatriya/echo/blob/main/LICENSE.md",
        repoUrl = "https://github.com/brahmkshatriya/echo",
        note = "Review UPL license obligations before public/commercial distribution."
    ),
    OpenSourceNotice(
        name = "JUnit 4 (test only)",
        artifact = "junit:junit",
        version = "4.13.2",
        developer = "JUnit Team",
        licenseName = "Eclipse Public License 1.0",
        licenseUrl = "https://www.eclipse.org/legal/epl-v10.html",
        repoUrl = "https://github.com/junit-team/junit4"
    )
)

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit
) {
    val palette = GungunTheme.palette
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    GungunBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = GungunSpacing.md, vertical = GungunSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Open Source Licenses", style = MaterialTheme.typography.titleLarge, color = palette.primaryText)
                    Text("${verifiedNotices.size} verified libraries", style = GungunMonoStyle, color = palette.secondaryText)
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = GungunSpacing.md,
                    end = GungunSpacing.md,
                    bottom = 48.dp
                ),
                verticalArrangement = Arrangement.spacedBy(GungunSpacing.sm)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Note: Third-party streaming packages containing FFmpegKit, jsoup, BouncyCastle, and script engines were removed from Stealth's bundled assets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.secondaryText
                        )
                    }
                }
                items(verifiedNotices, key = { it.artifact }) { notice ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(notice.name, style = MaterialTheme.typography.titleMedium, color = palette.primaryText)
                                    Text("${notice.developer} · v${notice.version}", style = MaterialTheme.typography.bodySmall, color = palette.accent)
                                }
                                IconButton(onClick = { openUrl(notice.licenseUrl) }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Open license for ${notice.name}",
                                        tint = palette.accent
                                    )
                                }
                            }
                            Text(notice.artifact, style = GungunMonoStyle, color = palette.secondaryText)
                            Text("License: ${notice.licenseName}", style = MaterialTheme.typography.bodySmall, color = palette.primaryText)
                            Text("Source: ${notice.repoUrl}", style = MaterialTheme.typography.bodySmall, color = palette.secondaryText)
                            notice.note?.let { n ->
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(n, style = MaterialTheme.typography.bodySmall, color = palette.warning)
                            }
                        }
                    }
                }
            }
        }
    }
}

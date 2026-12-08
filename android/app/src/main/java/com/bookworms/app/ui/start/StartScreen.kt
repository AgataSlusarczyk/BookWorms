package com.bookworms.app.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.bookworms.app.R
import com.bookworms.app.data.ServerStatus
import com.bookworms.app.ui.components.mistedBackground
import com.bookworms.app.ui.theme.BookWormsTheme
import kotlinx.coroutines.delay

// The first thing the app shows: the logo while it asks whether the server is there (at most 3 seconds).
// Then the screens already know – without the server they show what's saved on the phone at once.
// Stays for a short while even when the server answers right away, so it doesn't just flash.
@Composable
fun StartScreen(onReady: () -> Unit) {
    // null = still asking.
    var reachable by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        val started = System.currentTimeMillis()
        val answer = ServerStatus.check()
        reachable = answer
        // Without the server, the message stays a moment longer, so it can be read.
        val shownFor = if (answer) MinShownMillis else MinShownOfflineMillis
        delay((shownFor - (System.currentTimeMillis() - started)).coerceAtLeast(0))
        onReady()
    }
    StartContent(reachable)
}

@Composable
private fun StartContent(reachable: Boolean?) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .mistedBackground()
            .padding(32.dp),
    ) {
        // TODO: replace with the real logo, like in AppHeader.
        Icon(
            painter = painterResource(R.drawable.ic_logo_placeholder),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(32.dp))
        if (reachable == false) {
            Text(
                stringResource(R.string.start_offline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        } else {
            CircularProgressIndicator(modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.start_connecting),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private const val MinShownMillis = 1500L
private const val MinShownOfflineMillis = 2500L

@Preview(device = "id:pixel_8")
@Composable
private fun StartScreenPreview() {
    BookWormsTheme { StartContent(reachable = null) }
}

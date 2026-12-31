package com.gery711k.destinator.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gery711k.destinator.ui.components.ActionCard

@Composable
fun ThirdScreen(
    isInterceptionInProgress: Boolean,
    onPushProtected: () -> Unit,
    onPop: () -> Unit
) {
    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Third Destination",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(
                    text = "Authenticated Route",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                ActionCard(
                    title = "Push ProtectedDestination",
                    subtitle = "Navigate further into the protected flow (intercepted)",
                    badge = "🛡️ Secure",
                    isLoading = isInterceptionInProgress,
                    onClick = onPushProtected
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                ActionCard(
                    title = "Pop Back",
                    subtitle = "Return to previous screen in backstack",
                    badge = "⬅️ Back",
                    isLoading = false,
                    onClick = onPop
                )
            }
        }
    }
}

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
fun RandomScreen(
    isInterceptionInProgress: Boolean,
    onPopToHome: () -> Unit,
    onPushProtected: () -> Unit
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
                    text = "Random Destination",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(
                    text = "Bottom Sheet Scene",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                ActionCard(
                    title = "Push ProtectedDestination",
                    subtitle = "Replace top sheet with protected route (intercepted)",
                    badge = "🛡️ Secure",
                    isLoading = isInterceptionInProgress,
                    onClick = onPushProtected
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                ActionCard(
                    title = "Pop Back to Home",
                    subtitle = "Return to root destination",
                    badge = "🏠 Home",
                    isLoading = false,
                    onClick = onPopToHome
                )
            }
        }
    }
}

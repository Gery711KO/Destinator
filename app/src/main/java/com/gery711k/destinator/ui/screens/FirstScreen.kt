package com.gery711k.destinator.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gery711k.destinator.ui.components.ActionCard

@Composable
fun FirstScreen(
    isInterceptionInProgress: Boolean,
    onPushThird: () -> Unit,
    onPushHeavyCalculation: () -> Unit,
    onResetSequence: () -> Unit,
    onSimulateDeepLink: () -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Destinator Hub",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "First Destination (Root)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                text = "● Root",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Navigation Flows",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                ActionCard(
                    title = "Push ThirdDestination (Intercepted)",
                    subtitle = "Triggers authentication interceptor & redirect flow",
                    badge = "🔒 Auth",
                    isLoading = isInterceptionInProgress,
                    onClick = onPushThird
                )

                Spacer(modifier = Modifier.height(12.dp))

                ActionCard(
                    title = "Test Sequence Reset",
                    subtitle = "Resets stack to [First, Third, Protected, Random]",
                    badge = "🔄 Reset",
                    isLoading = false,
                    onClick = onResetSequence
                )

                Spacer(modifier = Modifier.height(12.dp))

                ActionCard(
                    title = "Simulate Deep Link",
                    subtitle = "Resolves uri 'destinator://screen/third'",
                    badge = "🔗 Link",
                    isLoading = false,
                    onClick = onSimulateDeepLink
                )

                Spacer(modifier = Modifier.height(12.dp))

                ActionCard(
                    title = "Run Dynamic Calculation (Intercepted)",
                    subtitle = "Triggers loading interceptor and computation sequence",
                    badge = "⚡ Calc",
                    isLoading = isInterceptionInProgress,
                    onClick = onPushHeavyCalculation
                )
            }
        }
    }
}

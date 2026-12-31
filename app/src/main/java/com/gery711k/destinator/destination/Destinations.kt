package com.gery711k.destinator.destination

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object FirstDestination : NavKey

@Serializable
data object SecondDestination : NavKey

@Serializable
data object ThirdDestination : NavKey

@Serializable
data object ProtectedDestination : NavKey

@Serializable
data object RandomDestination : NavKey

@Serializable
data object RandomDestination2 : NavKey

@Serializable
data class CalculationLoadingDestination(
    val calculationName: String,
    val inputNumber: Int
) : NavKey

@Serializable
data class HeavyCalculationDestination(
    val calculationName: String,
    val inputNumber: Int,
    val resultValue: String? = null
) : NavKey

package com.creationers.noorprayer.ui.feature.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.creationers.noorprayer.domain.PrayerCalculationConfig
import com.creationers.noorprayer.ui.components.AsrMadhabSelectorBlock
import com.creationers.noorprayer.ui.components.CalculationLivePreviewStrip
import com.creationers.noorprayer.ui.components.CalculationMethodSelectorList
import com.creationers.noorprayer.ui.components.SwissInsetGroup
import com.creationers.noorprayer.ui.components.SwissSectionLabel
import com.creationers.noorprayer.viewmodel.PrayerDashboardUiState

@Composable
internal fun OnboardingMadhabMethodStep(
    uiState: PrayerDashboardUiState,
    onUpdateCalculationConfig: (PrayerCalculationConfig) -> Unit
) {
    OnboardingStepHeader(
        title = "Madhab & Calculation",
        arabicLabel = "طريقة الحساب",
        subtitle = "Choose your Asr juristic school and prayer calculation convention, or set your own custom Fajr & Isha degrees."
    )

    CalculationLivePreviewStrip(
        city = uiState.selectedCity,
        config = uiState.calculationConfig
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(title = "Asr Juristic Method")
        SwissInsetGroup {
            Box(modifier = Modifier.padding(16.dp)) {
                AsrMadhabSelectorBlock(
                    selectedMadhab = uiState.calculationConfig.asrMadhab,
                    onSelectMadhab = { madhab ->
                        onUpdateCalculationConfig(uiState.calculationConfig.copy(asrMadhab = madhab))
                    }
                )
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwissSectionLabel(
            title = "Calculation Convention",
            trailingText = uiState.calculationConfig.angleSpecLabel
        )
        CalculationMethodSelectorList(
            config = uiState.calculationConfig,
            onUpdateConfig = onUpdateCalculationConfig
        )
    }
}

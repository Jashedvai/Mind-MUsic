package com.example.feature.equalizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.HardwareLed
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoHorizontalSlider
import com.example.core.designsystem.SkeuoPanel
import com.example.core.designsystem.SkeuoPhysicalButton
import com.example.core.designsystem.SkeuoToggleSwitch
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.EqualizerState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
  state: EqualizerState,
  onBack: () -> Unit,
  onToggleEnabled: (Boolean) -> Unit,
  onBandLevelChange: (Int, Int) -> Unit,
  onBassChange: (Int) -> Unit,
  onTrebleChange: (Int) -> Unit,
  onBalanceChange: (Float) -> Unit,
  onApplyPreset: (EqualizerPreset) -> Unit,
  onSaveCustomPreset: (String) -> Unit,
  onDeleteCustomPreset: (Long) -> Unit,
  onReset: () -> Unit,
) {
  BackHandler(onBack = onBack)
  val colors = LocalMindColors.current
  var showSaveDialog by remember { mutableStateOf(false) }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      Modifier
        .fillMaxSize()
        .background(colors.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier
          .widthIn(max = 600.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        SkeuoPhysicalButton(
          onClick = onBack,
          size = 48.dp,
          contentDescription = stringResource(R.string.cd_back),
          icon = Icons.AutoMirrored.Rounded.ArrowBack,
        )
        Text("Equalizer DSP", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        SkeuoPhysicalButton(
          onClick = onReset,
          size = 48.dp,
          contentDescription = "Reset equalizer",
          icon = Icons.Rounded.Refresh,
          modifier = Modifier.testTag("eq_reset_btn"),
        )
      }

      // Master Enable & Status
      SkeuoPanel(style = ChassisStyle.ELEVATED, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(16.dp),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            HardwareLed(
              active = state.enabled && state.isSupportedByCurrentSource,
              label =
                when {
                  !state.isSupportedByCurrentSource -> "External stream"
                  state.enabled -> "Media3 AudioProcessor active"
                  else -> "Media3 DSP standby"
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = state.statusMessage,
              style = MaterialTheme.typography.bodySmall,
              color = if (state.isSupportedByCurrentSource) colors.secondaryText else colors.warning,
            )
          }
          SkeuoToggleSwitch(
            checked = state.enabled,
            onCheckedChange = onToggleEnabled,
            contentDescription = "Enable equalizer DSP",
            modifier = Modifier.testTag("eq_enable_switch"),
          )
        }
      }

      // Built-in & Custom Presets
      SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Presets", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
            SkeuoChipButton(
              label = "Save preset",
              selected = false,
              leadingIcon = Icons.Rounded.Add,
              onClick = { showSaveDialog = true },
              modifier = Modifier.testTag("eq_save_preset_btn"),
            )
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            state.builtInPresets.forEach { preset ->
              SkeuoChipButton(
                label = preset.name,
                selected = state.activePresetName == preset.name,
                onClick = { onApplyPreset(preset) },
              )
            }
            state.customPresets.forEach { preset ->
              Row(verticalAlignment = Alignment.CenterVertically) {
                SkeuoChipButton(
                  label = preset.name,
                  selected = state.activePresetName == preset.name,
                  onClick = { onApplyPreset(preset) },
                )
                IconButton(onClick = { onDeleteCustomPreset(preset.id) }) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset", tint = colors.danger)
                }
              }
            }
          }
        }
      }

      // Skeuomorphic 5-Band Equalizer Console
      SkeuoFiveBandEqualizer(
        bands = state.bands,
        enabled = state.enabled && state.isSupportedByCurrentSource,
        isMedia3ProcessorActive = state.isSupportedByCurrentSource,
        onBandLevelChange = onBandLevelChange,
      )

      // Bass, Treble & Balance
      SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Tone and balance", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)

          Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Bass boost", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = "${state.bassStrength / 10}% (vs 0%)",
              style = MaterialTheme.typography.labelMedium,
              color = if (state.bassStrength > 0) colors.accentCyan else colors.secondaryText,
            )
          }
          SkeuoHorizontalSlider(
            value = state.bassStrength.toFloat(),
            onValueChange = { onBassChange(it.toInt()) },
            valueRange = 0f..1000f,
            enabled = state.enabled && state.isSupportedByCurrentSource,
            contentDescription = "Bass boost",
          )

          Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Treble contour", style = MaterialTheme.typography.bodyMedium)
            Text(
              text = String.format(Locale.US, "%+.1f dB (vs 0.0 dB)", state.trebleMb / 100f),
              style = MaterialTheme.typography.labelMedium,
              color = if (state.trebleMb != 0) colors.accentCyan else colors.secondaryText,
            )
          }
          SkeuoHorizontalSlider(
            value = state.trebleMb.toFloat(),
            onValueChange = { onTrebleChange(it.toInt()) },
            valueRange = -1500f..1500f,
            enabled = state.enabled && state.isSupportedByCurrentSource,
            contentDescription = "Treble contour",
          )

          Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Channel balance", style = MaterialTheme.typography.bodyMedium)
            Text(
              text =
                when {
                  state.balance < -0.05f -> "L ${(state.balance * -100).toInt()}% (vs Center)"
                  state.balance > 0.05f -> "R ${(state.balance * 100).toInt()}% (vs Center)"
                  else -> "Center"
                },
              style = MaterialTheme.typography.labelMedium,
              color = colors.secondaryText,
            )
          }
          SkeuoHorizontalSlider(
            value = state.balance,
            onValueChange = onBalanceChange,
            valueRange = -1f..1f,
            enabled = state.enabled && state.isSupportedByCurrentSource,
            contentDescription = "Channel balance",
          )
        }
      }
    }
  }

  if (showSaveDialog) {
    var presetName by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      title = { Text("Save preset") },
      text = {
        OutlinedTextField(
          value = presetName,
          onValueChange = { presetName = it },
          label = { Text("Preset name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          enabled = presetName.isNotBlank(),
          onClick = {
            onSaveCustomPreset(presetName.trim())
            showSaveDialog = false
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
      },
    )
  }
}

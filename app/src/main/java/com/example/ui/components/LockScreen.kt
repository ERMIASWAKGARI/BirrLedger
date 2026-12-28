package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage

@Composable
fun LockScreen(
  errorMessage: String?,
  onUnlockClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val lang = LocalAppLanguage.current
  Box(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(88.dp),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(14.dp)) {
          Image(
            painter = painterResource(R.drawable.ic_launcher_art),
            contentDescription = AppStrings.lockTitle(lang),
            colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
      Spacer(Modifier.height(24.dp))
      Text(
        text = AppStrings.lockTitle(lang),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(10.dp))
      Text(
        text = AppStrings.lockSubtitle(lang),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!errorMessage.isNullOrBlank()) {
        Spacer(Modifier.height(14.dp))
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          textAlign = TextAlign.Center,
        )
      }
      Spacer(Modifier.height(28.dp))
      Button(
        onClick = onUnlockClick,
        modifier = Modifier.heightIn(min = 52.dp).testTag("unlock_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Fingerprint,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(AppStrings.lockButton(lang))
      }
    }
  }
}

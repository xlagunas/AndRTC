package cat.xlagunas.designsystem.platform

import androidx.compose.ui.Modifier

/**
 * Lets the E2E flows (Maestro) find the test tags of this part of the screen. Android has to expose
 * them as resource ids; on iOS they already are accessibility identifiers.
 */
expect fun Modifier.exposeTestTags(): Modifier

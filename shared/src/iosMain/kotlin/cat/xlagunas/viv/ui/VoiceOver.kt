package cat.xlagunas.viv.ui

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityIsVoiceOverRunning
import platform.UIKit.UIAccessibilityVoiceOverStatusDidChangeNotification

/** Whether VoiceOver is on. It follows the setting for as long as the app runs, so create it once. */
fun voiceOverState(): State<Boolean> {
    val running = mutableStateOf(UIAccessibilityIsVoiceOverRunning())
    NSNotificationCenter.defaultCenter.addObserverForName(
        name = UIAccessibilityVoiceOverStatusDidChangeNotification,
        `object` = null,
        queue = NSOperationQueue.mainQueue,
    ) { running.value = UIAccessibilityIsVoiceOverRunning() }
    return running
}

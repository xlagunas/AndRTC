package cat.xlagunas.designsystem

import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziOptions.CompareOptions

val vivRoborazziOptions =
    RoborazziOptions(
        compareOptions = CompareOptions(changeThreshold = 0.01f),
    )

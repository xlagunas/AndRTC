package cat.xlagunas.conference.ui

import cat.xlagunas.designsystem.components.VivCallControlLabels

/** The English copy of `values/strings.xml`, which Robolectric cannot read in this dynamic feature. */
internal val callScreenTestTexts =
    CallScreenTexts(
        calling = "Calling…",
        connecting = "Connecting…",
        failed = "Couldn't start the call",
        noAnswer = "No answer",
        controls =
            VivCallControlLabels(
                mic = "Microphone",
                camera = "Camera",
                flipCamera = "Flip camera",
                hangUp = "Hang up",
                on = "On",
                off = "Off",
            ),
    )

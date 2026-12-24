package cat.xlagunas.conference.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import cat.xlagunas.conference.domain.CallContact
import cat.xlagunas.conference.domain.CallTarget
import cat.xlagunas.core.navigation.ConferenceEntry
import kotlin.test.Test

class ConferenceEntryDecisionTest {
    @Test
    fun givenTheInAppEntryComponent_whenClassifying_thenInApp() {
        assertThat(conferenceEntryKind(ConferenceEntry.IN_APP_ENTRY_CLASS)).isEqualTo(ConferenceEntryKind.InApp)
    }

    @Test
    fun givenTheExportedActivityComponent_whenClassifying_thenExternal() {
        assertThat(conferenceEntryKind("cat.xlagunas.conference.ui.ConferenceActivity"))
            .isEqualTo(ConferenceEntryKind.External)
    }

    @Test
    fun givenNoComponent_whenClassifying_thenExternal() {
        assertThat(conferenceEntryKind(null)).isEqualTo(ConferenceEntryKind.External)
    }

    @Test
    fun givenInAppContactExtras_whenDeciding_thenStartsTheOutgoingCall() {
        assertThat(conferenceEntryDecision(ConferenceEntryKind.InApp, null, 10, "Jordi", "jordi"))
            .isEqualTo(ConferenceEntryDecision.Start(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi"))))
    }

    @Test
    fun givenInAppEntryWithImage_whenParsed_thenContactHasIt() {
        val picture = "https://example.com/jordi.png"

        assertThat(conferenceEntryDecision(ConferenceEntryKind.InApp, null, 10, "Jordi", "jordi", picture))
            .isEqualTo(
                ConferenceEntryDecision.Start(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi", picture))),
            )
    }

    @Test
    fun givenInAppEntryWithoutImage_whenParsed_thenStillAnOutgoingCall() {
        assertThat(conferenceEntryDecision(ConferenceEntryKind.InApp, null, 10, "Jordi", "jordi", null))
            .isEqualTo(ConferenceEntryDecision.Start(CallTarget.Outgoing(CallContact(10, "Jordi", "jordi"))))
    }

    @Test
    fun givenInAppRoom_whenDeciding_thenJoinsWithoutConfirmation() {
        // The notification Answer action: the tap on Answer is the user's consent.
        assertThat(conferenceEntryDecision(ConferenceEntryKind.InApp, "room-9", null, null, null))
            .isEqualTo(ConferenceEntryDecision.Start(CallTarget.Incoming("room-9")))
    }

    @Test
    fun givenExternalRoomLink_whenDeciding_thenAsksToConfirmTheJoin() {
        assertThat(conferenceEntryDecision(ConferenceEntryKind.External, "room-9", null, null, null))
            .isEqualTo(ConferenceEntryDecision.ConfirmJoin(CallTarget.Incoming("room-9")))
    }

    @Test
    fun givenExternalContactExtras_whenDeciding_thenIgnoresThem() {
        assertThat(conferenceEntryDecision(ConferenceEntryKind.External, null, 10, "Jordi", "jordi")).isNull()
    }

    @Test
    fun givenExternalRoomLinkWithContactExtras_whenDeciding_thenOnlyConfirmsTheRoom() {
        assertThat(conferenceEntryDecision(ConferenceEntryKind.External, "room-9", 10, "Jordi", "jordi"))
            .isEqualTo(ConferenceEntryDecision.ConfirmJoin(CallTarget.Incoming("room-9")))
    }

    @Test
    fun givenNothing_whenDeciding_thenNull() {
        assertThat(conferenceEntryDecision(ConferenceEntryKind.InApp, null, null, null, null)).isNull()
        assertThat(conferenceEntryDecision(ConferenceEntryKind.External, null, null, null, null)).isNull()
    }

    @Test
    fun givenAConfirmJoin_whenCheckingConfirmation_thenNeedsIt() {
        assertThat(ConferenceEntryDecision.ConfirmJoin(CallTarget.Incoming("room-9")).needsConfirmation)
            .isEqualTo(true)
        assertThat(ConferenceEntryDecision.Start(CallTarget.Incoming("room-9")).needsConfirmation)
            .isEqualTo(false)
    }
}

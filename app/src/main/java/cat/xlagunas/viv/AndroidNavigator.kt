package cat.xlagunas.viv

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commit
import cat.xlagunas.contact.ui.ContactFragment
import cat.xlagunas.core.navigation.ConferenceEntry
import cat.xlagunas.core.navigation.Navigator
import cat.xlagunas.user.login.LoginFragment
import cat.xlagunas.user.profile.ProfileFragment
import cat.xlagunas.user.register.RegisterFragment
import co.touchlab.kermit.Logger
import javax.inject.Inject
import kotlin.reflect.KClass

private val log = Logger.withTag("AndroidNavigator")

class AndroidNavigator
    @Inject
    constructor(private val activityProvider: TopActivityProvider) :
    Navigator {
        override fun startCall(
            contactId: Long,
            contactName: String,
            contactUsername: String,
        ) {
            val activity =
                activityProvider.topActivity ?: run {
                    log.w("Ignoring startCall without a top activity")
                    return
                }
            val intent =
                Intent()
                    .setClassName(activity, ConferenceEntry.IN_APP_ENTRY_CLASS)
                    // With the activity's singleTop, a second tap while the call opens reuses it.
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(ConferenceEntry.EXTRA_CONTACT_ID, contactId)
                    .putExtra(ConferenceEntry.EXTRA_CONTACT_NAME, contactName)
                    .putExtra(ConferenceEntry.EXTRA_CONTACT_USERNAME, contactUsername)
            try {
                activity.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                // Only when the conference feature is not installed, e.g. a local install of the base APK.
                log.e("Cannot start the call: the conference feature is not installed", e)
            }
        }

        override fun navigateToContacts() {
            navigateToFragment(ContactFragment::class)
        }

        override fun navigateToProfile() {
            navigateToFragment(ProfileFragment::class, true)
        }

        override fun navigateToLogin() {
            navigateToFragment(LoginFragment::class)
        }

        override fun navigateToRegistration() {
            navigateToFragment(RegisterFragment::class, true)
        }

        private fun navigateToFragment(
            fragmentClass: KClass<out Fragment>,
            addToBackStack: Boolean = false,
        ) {
            val activity = activityProvider.topActivity
            val fragmentTag = fragmentClass.simpleName

            log.d(
                "replacing ${activity?.supportFragmentManager?.findFragmentById(
                    R.id.my_nav_host_fragment,
                )}fragment to ${fragmentClass.simpleName}",
            )
            val fragmentManager = activity?.supportFragmentManager ?: return
            // A root destination (contacts, Log in) starts a fresh stack, so back never returns to
            // a screen of the previous session, such as You after logging out.
            if (!addToBackStack) fragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
            fragmentManager.commit {
                replace(R.id.my_nav_host_fragment, fragmentClass.java, bundleOf(), fragmentTag)
                if (addToBackStack) addToBackStack(fragmentTag)
            }
        }
    }

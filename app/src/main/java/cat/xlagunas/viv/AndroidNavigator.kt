package cat.xlagunas.viv

import android.content.Intent
import android.net.Uri
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.commit
import cat.xlagunas.call.CallConfirmationDialog
import cat.xlagunas.contact.ui.ContactFragment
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
        override fun startCall(roomId: String) {
            val intent =
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://viv.xlagunas.dev/conference?roomId=$roomId"),
                ).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            activityProvider.topActivity?.startActivity(intent)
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

        override fun requestCall(
            userId: Long,
            contactName: String,
        ) {
            val dialog = CallConfirmationDialog.newInstance(userId, contactName)
            dialog.show(activityProvider.topActivity?.supportFragmentManager!!, "CallConfirmationDialog")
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

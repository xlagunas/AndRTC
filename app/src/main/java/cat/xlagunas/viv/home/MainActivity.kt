package cat.xlagunas.viv.home

import android.os.Bundle
import android.view.View
import androidx.annotation.LayoutRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.contact.ui.ContactFragment
import cat.xlagunas.core.common.viewModelProviderFactory
import cat.xlagunas.user.login.LoginFragment
import cat.xlagunas.user.profile.ProfileFragment
import cat.xlagunas.user.register.RegisterFragment
import cat.xlagunas.viv.R
import cat.xlagunas.viv.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var mainViewModel: MainViewModel
    private lateinit var binding: ActivityMainBinding
    private var startPending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        // The first fragment sets the real visibility on resume; avoids a frame with the bar before Log in.
        if (savedInstanceState == null) binding.content.bottomBar.visibility = View.GONE

        supportFragmentManager.registerFragmentLifecycleCallbacks(callbacks, false)

        mainViewModel = ViewModelProvider(this, viewModelProviderFactory()).get(MainViewModel::class.java)

        // Keep the splash (only the mark) until the start destination has been decided.
        // Restored activities (process death) never resolve a start destination, so they don't wait.
        val awaitsStart = savedInstanceState == null
        splash.setKeepOnScreenCondition { awaitsStart && !mainViewModel.startResolved.value }
        // Navigation needs the resumed activity (TopActivityProvider), so it starts in onResume.
        startPending = savedInstanceState == null

        binding.content.bottomBar.setOnNavigationItemSelectedListener {
            ifNotSelected(it.itemId) { itemId ->
                when (itemId) {
                    R.id.action_contact -> mainViewModel.navigateToContacts()
                    R.id.action_profile -> mainViewModel.navigateToProfile()
                }
            }
            true
        }
    }

    override fun onResume() {
        super.onResume()
        if (startPending) {
            startPending = false
            mainViewModel.resolveStartDestination()
        }
    }

    private val callbacks =
        object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentResumed(
                fm: FragmentManager,
                f: Fragment,
            ) {
                // Log in and Register are chrome-free: no bottom bar while they are on screen.
                binding.content.bottomBar.visibility =
                    if (f is LoginFragment || f is RegisterFragment) View.GONE else View.VISIBLE
                val nextItem =
                    when (f) {
                        is ContactFragment -> R.id.action_contact
                        is LoginFragment, is ProfileFragment -> R.id.action_profile
                        else -> -1
                    }
                if (nextItem < 0) return
                ifNotSelected(nextItem) {
                    binding.content.bottomBar.selectedItemId = nextItem
                }
            }
        }

    private fun ifNotSelected(
        @LayoutRes menuId: Int,
        action: (Int) -> Unit,
    ) {
        if (binding.content.bottomBar.selectedItemId != menuId) {
            action.invoke(menuId)
        }
    }
}

package cat.xlagunas.viv.home

import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.contact.ui.ContactFragment
import cat.xlagunas.core.common.viewModelProviderFactory
import cat.xlagunas.user.profile.ProfileFragment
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

        supportFragmentManager.registerFragmentLifecycleCallbacks(callbacks, false)

        mainViewModel = ViewModelProvider(this, viewModelProviderFactory()).get(MainViewModel::class.java)

        // Keep the splash (only the mark) until the start destination has been decided.
        // Restored activities (process death) never resolve a start destination, so they don't wait.
        val awaitsStart = savedInstanceState == null
        splash.setKeepOnScreenCondition { awaitsStart && !mainViewModel.startResolved.value }
        // Navigation needs the resumed activity (TopActivityProvider), so it starts in onResume.
        startPending = savedInstanceState == null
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
                if (f.id != binding.content.myNavHostFragment.id) return
                // Contacts and You draw their own top bar.
                val showAppBar = f !is ProfileFragment && f !is ContactFragment
                binding.appBar.isVisible = showAppBar
                binding.content.root.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                    topMargin = if (showAppBar) actionBarSize() else 0
                }
            }
        }

    private fun actionBarSize(): Int {
        val attrs = obtainStyledAttributes(intArrayOf(android.R.attr.actionBarSize))
        return attrs.getDimensionPixelSize(0, 0).also { attrs.recycle() }
    }
}

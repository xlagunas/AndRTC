package cat.xlagunas.viv.home

import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.IconButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.contact.ui.ContactFragment
import cat.xlagunas.core.common.viewModelProviderFactory
import cat.xlagunas.designsystem.components.VivAvatar
import cat.xlagunas.designsystem.theme.VivTheme
import cat.xlagunas.user.profile.ProfileFragment
import cat.xlagunas.viv.databinding.ActivityMainBinding
import cat.xlagunas.core.R as CoreR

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

        setUpProfileAvatar()
    }

    @OptIn(ExperimentalComposeUiApi::class)
    private fun setUpProfileAvatar() {
        binding.profileAvatar.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        binding.profileAvatar.setContent {
            VivTheme {
                val user by mainViewModel.currentUser.collectAsState()
                val current = user ?: return@VivTheme
                val description = stringResource(CoreR.string.action_open_profile)
                IconButton(
                    onClick = { mainViewModel.navigateToProfile() },
                    modifier =
                        Modifier
                            .semantics {
                                testTagsAsResourceId = true
                                contentDescription = description
                            }.testTag("action_profile"),
                ) {
                    VivAvatar(
                        name = listOf(current.firstName, current.lastName).filter { it.isNotBlank() }.joinToString(" "),
                        key = current.username,
                        size = 32.dp,
                    )
                }
            }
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
                if (f.id != binding.content.myNavHostFragment.id) return
                // The avatar entry to You lives on the home screen (contacts) only.
                binding.profileAvatar.isVisible = f is ContactFragment
                // You draws its own top bar with a back arrow.
                val showAppBar = f !is ProfileFragment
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

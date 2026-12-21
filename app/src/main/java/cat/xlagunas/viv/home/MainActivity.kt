package cat.xlagunas.viv.home

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModelProvider
import cat.xlagunas.core.common.viewModelProviderFactory
import cat.xlagunas.viv.R

class MainActivity : AppCompatActivity() {
    private lateinit var mainViewModel: MainViewModel
    private var startPending = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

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
}

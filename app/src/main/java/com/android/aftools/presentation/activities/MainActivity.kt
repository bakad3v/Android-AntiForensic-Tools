package com.android.aftools.presentation.activities

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import com.android.aftools.BuildConfig
import com.android.aftools.R
import com.android.aftools.databinding.MainActivityBinding
import com.android.aftools.presentation.viewmodels.MainVM
import com.android.aftools.presentation.viewmodels.MainVM.Companion.UPDATE_POPUP_REQUEST
import com.bakasoft.setupwizard.R as WizardR
import com.sonozaki.activitystate.ActivityState
import com.sonozaki.activitystate.ActivityStateHolder
import com.sonozaki.dialogs.DialogLauncher
import com.sonozaki.dialogs.QuestionDialog
import com.sonozaki.entities.Theme
import com.sonozaki.settings.R as SettingsR
import com.sonozaki.utils.TopLevelFunctions.launchLifecycleAwareCoroutine
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import org.woheller69.freeDroidWarn.FreeDroidWarn


@AndroidEntryPoint
class MainActivity : AppCompatActivity(), ActivityStateHolder {
    private lateinit var controller: NavController
    private var _mainBinding: MainActivityBinding? = null
    private val mainBinding
        get() = _mainBinding ?: throw RuntimeException("MainActivityBinding == null")
    private val viewModel: MainVM by viewModels()
    private var drawerReady = false
    private val dialogLauncher by lazy {
        DialogLauncher(supportFragmentManager, this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FreeDroidWarn.showWarningOnUpgrade(this, BuildConfig.VERSION_CODE);
        observeAppUISettings()
        _mainBinding =
            MainActivityBinding.inflate(layoutInflater)
        setupInsets()
        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.navHostFragment)
                    as NavHostFragment
        controller = navHostFragment.navController
        setContentView(mainBinding.root)
        observeActivityState()
        observeDialogActions()
        setupDialogsListeners()
    }

    private fun setupDialogsListeners() {
        QuestionDialog.setupListener(
            supportFragmentManager,
            UPDATE_POPUP_REQUEST,
            this
            ) {
            controller.navigate(R.id.appUpdaterFragment)
        }
    }

    private fun observeDialogActions() {
        lifecycleScope.launch {
            viewModel.dialogActions.collect {
                dialogLauncher.launchDialogFromAction(it)
            }
        }
    }

    /**
     * Function for changing app UI settings
     */
    private fun observeAppUISettings() {
        launchLifecycleAwareCoroutine {
            viewModel.uiSettings.collect {
                setupScreenshots(it.allowScreenshots)
                AppCompatDelegate.setDefaultNightMode(it.theme.asMode())
            }
        }
    }

    /**
     * Allow or disable screenshots for the app.
     */
    private fun setupScreenshots(screenshotsAllowed: Boolean) {
        if (!screenshotsAllowed) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /**
     * Function for setting up navigation. If screen size is large, navigation drawer is visible.
     */
    private fun setupDrawer() {
        mainBinding.navigationView.inflateMenu(R.menu.main_menu)
        mainBinding.navigationView.setupWithNavController(controller)
    }

    private fun Theme.asMode(): Int {
        return when (this) {
            Theme.DARK_THEME -> AppCompatDelegate.MODE_NIGHT_YES
            Theme.LIGHT_THEME -> AppCompatDelegate.MODE_NIGHT_NO
            Theme.SYSTEM_THEME -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
    }

    /**
     * Function for setting activity state from fragments
     */
    override fun setActivityState(state: ActivityState) {
        viewModel.setActivityState(state)
    }

    /**
     * Function for changing toolbar and navigation drawer settings after opening new fragment
     */
    private fun observeActivityState() {
        launchLifecycleAwareCoroutine {
            viewModel.activityState.collect {
                when (it) {
                    is ActivityState.NoActionBarActivityState -> setupNoActionBarFragment()
                    is ActivityState.NormalActivityState -> setupNormalFragment(it)
                    is ActivityState.NoActionBarNoDrawerActivityState -> setupNoActionBarNoDrawerFragment()
                }
            }
        }
    }

    private fun setupNoActionBarFragment() {
        mainBinding.toolbar2.menu.clear()
        setSupportActionBar(null)
        mainBinding.toolbar2.visibility = View.GONE
    }

    private fun setupNormalFragment(state: ActivityState.NormalActivityState) {
        mainBinding.toolbar2.visibility = View.VISIBLE
        mainBinding.toolbar2.title = state.title
        if (supportActionBar == null) {
            setSupportActionBar(mainBinding.toolbar2)
        }
        mainBinding.navigationView.visibility = View.VISIBLE
        setupToolbarMenu()
        if (!drawerReady) {
            setupDrawer()
            drawerReady = true
        }
    }

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(mainBinding.myAppBarLayout) { view, insets ->
            val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.systemBars() + WindowInsetsCompat.Type.displayCutout())
            // Adjust padding to avoid overlap
            view.setPadding(0, statusBarInsets.top, statusBarInsets.right, statusBarInsets.bottom)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(mainBinding.navigationView) { view, insets ->
            val statusBarInsets =
                insets.getInsets(WindowInsetsCompat.Type.systemBars() + WindowInsetsCompat.Type.displayCutout())
            // Adjust padding to avoid overlap
            view.setPadding(statusBarInsets.left, 0, 0, statusBarInsets.bottom)
            insets
        }

    }

    private fun setupToolbarMenu() {
        // Wizard action pages should offer Up even when the drawer usually treats them as top-level.
        val openedFromWizard = controller.previousBackStackEntry?.destination?.id == WizardR.id.setupWizardFragment
        val isWizardAction = when (controller.currentDestination?.id) {
            R.id.profilesFragment, SettingsR.id.dataDestructionSettingsFragment,
            R.id.rootFragment, R.id.setupFilesFragment -> true
            else -> false
        }
        if (openedFromWizard && isWizardAction) {
            setupToolbarUp()
        } else if (mainBinding.bigLayout == null) {
            val conf = AppBarConfiguration(
                setOf(
                    R.id.wizardGraph,
                    R.id.settingsGraph,
                    R.id.profilesFragment,
                    R.id.setupPassFragment,
                    R.id.rootFragment,
                    R.id.setupFilesFragment,
                    R.id.logsFragment,
                    R.id.appUpdaterFragment,
                    R.id.aboutFragment
                ), mainBinding.drawer
            )
            NavigationUI.setupWithNavController(mainBinding.toolbar2, controller, conf)
        } else {
            setupSettingsBackOnLargeLayout()
        }
    }

    private fun setupSettingsBackOnLargeLayout() {
        // These settings pages still need an Up button to return to the wizard or settings.
        val toolbar = mainBinding.toolbar2
        when (controller.currentDestination?.id) {
            SettingsR.id.permissionSettingsFragment, SettingsR.id.triggerSettingsFragment,
            SettingsR.id.multiuserSettingsFragment,
            SettingsR.id.passwordLengthEditorFragment, SettingsR.id.duressPasswordEditorFragment -> setupToolbarUp()
            else -> {
                toolbar.navigationIcon = null
                toolbar.setNavigationOnClickListener(null)
            }
        }
    }

    private fun setupToolbarUp() {
        with(mainBinding.toolbar2) {
            setNavigationIcon(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            setNavigationContentDescription(androidx.navigation.ui.R.string.nav_app_bar_navigate_up_description)
            setNavigationOnClickListener { controller.navigateUp() }
        }
    }

    private fun setupNoActionBarNoDrawerFragment() {
        mainBinding.toolbar2.menu.clear()
        setSupportActionBar(null)
        mainBinding.navigationView.visibility = View.GONE
        mainBinding.toolbar2.visibility = View.GONE
    }

    override fun onDestroy() {
        _mainBinding = null
        super.onDestroy()
    }

}

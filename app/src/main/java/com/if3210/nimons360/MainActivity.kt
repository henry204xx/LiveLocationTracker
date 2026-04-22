package com.if3210.nimons360

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.if3210.nimons360.data.repository.ProfileRepository
import com.if3210.nimons360.databinding.ActivityMainBinding
import com.if3210.nimons360.model.NetworkStatus
import com.if3210.nimons360.sensor.NetworkSensor
import com.if3210.nimons360.ui.auth.AuthFlowViewModel
import com.if3210.nimons360.ui.common.ReconnectAware
import com.if3210.nimons360.ui.common.OfflinePopupEventBus
import com.if3210.nimons360.ui.createfamily.CreateFamilyFragment
import com.if3210.nimons360.ui.families.FamiliesFragment
import com.if3210.nimons360.ui.home.HomeFragment
import com.if3210.nimons360.ui.map.MapFragment
import com.if3210.nimons360.ui.profile.ProfileFragment
import com.if3210.nimons360.ui.common.OfflinePopupController
import com.if3210.nimons360.util.enablePressFeedback
import com.if3210.nimons360.util.Result
import com.if3210.nimons360.util.toAvatarInitial
import com.if3210.nimons360.ui.familydetail.FamilyDetailEntrySource
import com.if3210.nimons360.ui.familydetail.FamilyDetailFragment
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Locale
import kotlin.math.abs

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    companion object {
        private const val BOTTOM_NAV_EFFECTS_DURATION_MS = 200L
        private const val BOTTOM_NAV_LABEL_ACTIVE_LETTER_SPACING_EM = 0.015f
        private const val BOTTOM_NAV_LABEL_ACTIVE_WEIGHT = 700
        private const val BOTTOM_NAV_LABEL_INACTIVE_LETTER_SPACING_EM = 0.025f
        private const val BOTTOM_NAV_LABEL_INACTIVE_WEIGHT = 500
        private const val BOTTOM_NAV_SPATIAL_DURATION_MS = 500L
        private const val KEY_CURRENT_DESTINATION = "key_current_destination"
        private const val TAG = "MainActivity"
    }

    private enum class BottomNavSource(val logValue: String) {
        INITIAL("initial"),
        PROFILE("profile"),
        RESTORE("restore"),
        TAP("tap"),
    }

    private data class BottomNavRequest(
        val destination: AppDestination,
        val source: BottomNavSource,
    )

    enum class AppDestination(
        val labelRes: Int,
        val activeIconRes: Int,
        val inactiveIconRes: Int,
    ) {
        HOME(
            labelRes = R.string.home,
            activeIconRes = R.drawable.ic_home_active,
            inactiveIconRes = R.drawable.ic_home_inactive,
        ),
        MAP(
            labelRes = R.string.map,
            activeIconRes = R.drawable.ic_map_active,
            inactiveIconRes = R.drawable.ic_map_inactive,
        ),
        FAMILIES(
            labelRes = R.string.families,
            activeIconRes = R.drawable.ic_families_active,
            inactiveIconRes = R.drawable.ic_families_inactive,
        ),
        PROFILE(
            labelRes = R.string.profile,
            activeIconRes = R.drawable.ic_account_box,
            inactiveIconRes = R.drawable.ic_account_box,
        ),
    }

    data class TopBarConfig(
        val title: String = "",
        val isVisible: Boolean = false,
        val showBackButton: Boolean = false,
        val showAvatar: Boolean = false,
        val showAddButton: Boolean = false,
        val onBackClick: (() -> Unit)? = null,
        val onAvatarClick: (() -> Unit)? = null,
        val onAddClick: (() -> Unit)? = null,
    )

    private val authFlowViewModel: AuthFlowViewModel by viewModels()
    @Inject
    lateinit var profileRepository: ProfileRepository
    @Inject
    lateinit var networkSensor: NetworkSensor
    @Inject
    lateinit var offlinePopupEventBus: OfflinePopupEventBus

    private lateinit var binding: ActivityMainBinding
    private var baseTopBarPaddingTop = 0
    private var baseFabBottomMargin = 0
    private var baseBottomNavMarginBottom = 0
    private var backClickAction: (() -> Unit)? = null
    private var avatarClickAction: (() -> Unit)? = null
    private var addClickAction: (() -> Unit)? = null
    private val bottomNavEffectsInterpolator = PathInterpolator(0.34f, 0.8f, 0.34f, 1f)
    private val destinationState = MutableStateFlow(AppDestination.HOME)
    private val bottomNavRequests = MutableSharedFlow<BottomNavRequest>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    private val bottomNavSpatialInterpolator = PathInterpolator(0.38f, 1.21f, 0.22f, 1f)
    private val tabColorAnimators = mutableMapOf<Int, ValueAnimator>()
    private val tabLabelTypographyAnimators = mutableMapOf<Int, ValueAnimator>()
    private var avatarFetchJob: Job? = null
    private lateinit var offlinePopupController: OfflinePopupController
    private var previousNetworkStatus: NetworkStatus? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        offlinePopupController = OfflinePopupController(binding.offlinePopup.root)

        destinationState.value = savedInstanceState
            ?.getString(KEY_CURRENT_DESTINATION)
            ?.let { destinationName ->
                AppDestination.entries.firstOrNull { it.name == destinationName }
            }
            ?: AppDestination.HOME

        baseTopBarPaddingTop = binding.topBar.paddingTop
        baseFabBottomMargin = (binding.createFamilyFab.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin
        baseBottomNavMarginBottom = (binding.bottomNavBar.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin

        binding.homeTab.setOnClickListener {
            requestDestination(AppDestination.HOME, BottomNavSource.TAP)
        }
        binding.mapTab.setOnClickListener {
            requestDestination(AppDestination.MAP, BottomNavSource.TAP)
        }
        binding.familiesTab.setOnClickListener {
            requestDestination(AppDestination.FAMILIES, BottomNavSource.TAP)
        }

        binding.homeAvatar.setOnClickListener {
            avatarClickAction?.invoke() ?: navigateToProfileTab()
        }
        binding.topBarBackButton.setOnClickListener {
            backClickAction?.invoke()
        }
        binding.createFamilyFab.setOnClickListener { addClickAction?.invoke() }
        binding.topBarBackButton.enablePressFeedback(pressedScale = 0.92f, pressedAlpha = 0.86f)
        binding.homeAvatar.enablePressFeedback(pressedScale = 0.93f, pressedAlpha = 0.88f)
        binding.createFamilyFab.enablePressFeedback(pressedScale = 0.92f, pressedAlpha = 0.86f)

        applySystemInsets()
        observeBottomNavRequests()

        if (savedInstanceState == null) {
            requestDestination(AppDestination.HOME, BottomNavSource.INITIAL)
        } else {
            requestDestination(destinationState.value, BottomNavSource.RESTORE)
        }

        lifecycleScope.launch {
            authFlowViewModel.uiState.collectLatest { state ->
                if (!state.isCheckingAuth && !state.isAuthenticated) {
                    openAuthAndFinish()
                }
            }
        }

        observeNetworkStatus()
        observeOfflinePopupRequests()
    }

    private fun observeNetworkStatus() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                networkSensor.networkStatus.collectLatest { status ->
                    offlinePopupController.onNetworkStatusChanged(status)
                    val previousStatus = previousNetworkStatus
                    previousNetworkStatus = status
                    if (previousStatus is NetworkStatus.Disconnected && status is NetworkStatus.Connected) {
                        onReconnected()
                    }
                }
            }
        }
    }

    private fun onReconnected() {
        refreshHomeAvatarInitial()
        (supportFragmentManager.findFragmentById(R.id.fragment_container) as? ReconnectAware)
            ?.onReconnected()
    }

    private fun observeOfflinePopupRequests() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                offlinePopupEventBus.showRequests.collectLatest {
                    offlinePopupController.onServerDataRequired()
                }
            }
        }
    }

    fun navigateToProfileTab() {
        requestDestination(AppDestination.PROFILE, BottomNavSource.PROFILE)
    }

    fun navigateToHomeTab() {
        requestDestination(AppDestination.HOME, BottomNavSource.TAP)
    }

    fun setTopBarConfig(config: TopBarConfig) {
        binding.topBar.visibility = if (config.isVisible) View.VISIBLE else View.GONE
        binding.headerTitle.text = config.title
        binding.topBarBackButton.visibility = if (config.showBackButton) View.VISIBLE else View.GONE
        binding.homeAvatar.visibility = if (config.showAvatar) View.VISIBLE else View.GONE
        binding.createFamilyFab.visibility = if (config.showAddButton) View.VISIBLE else View.GONE
        backClickAction = config.onBackClick
        avatarClickAction = config.onAvatarClick
        addClickAction = config.onAddClick

        if (config.showAvatar) {
            refreshHomeAvatarInitial()
        }
    }

    fun setShellChromeVisible(isVisible: Boolean) {
        binding.topBar.visibility = if (isVisible) View.VISIBLE else View.GONE
        binding.bottomNavBar.visibility = if (isVisible) View.VISIBLE else View.GONE
        binding.createFamilyFab.visibility = if (isVisible) View.VISIBLE else View.GONE
    }

    fun openFamilyDetail(
        familyId: Int,
        source: FamilyDetailEntrySource,
        openJoinOnEnter: Boolean = false,
    ) {
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.fragment_container,
                FamilyDetailFragment.newInstance(
                    familyId = familyId,
                    source = source,
                    openJoinOnEnter = openJoinOnEnter,
                ),
            )
            addToBackStack(FamilyDetailFragment::class.java.simpleName)
        }
    }

    fun openCreateFamily() {
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(
                R.id.fragment_container,
                CreateFamilyFragment(),
            )
            addToBackStack(CreateFamilyFragment::class.java.simpleName)
        }
    }

    private fun refreshHomeAvatarInitial() {
        avatarFetchJob?.cancel()
        avatarFetchJob = lifecycleScope.launch {
            when (val result = profileRepository.getProfile()) {
                is Result.Success -> {
                    binding.homeAvatar.text = result.data.fullName.toAvatarInitial()
                }

                is Result.Error,
                Result.Loading -> {
                    binding.homeAvatar.text = getString(R.string.profile_avatar_placeholder)
                }
            }
        }
    }

    private fun renderFragment(fragment: Fragment) {
        val current = supportFragmentManager.findFragmentById(R.id.fragment_container)
        if (current?.javaClass == fragment.javaClass) return

        supportFragmentManager.commit {
            setReorderingAllowed(true)
            replace(R.id.fragment_container, fragment)
        }
    }

    private fun observeBottomNavRequests() {
        lifecycleScope.launch {
            bottomNavRequests.collectLatest { request ->
                handleBottomNavRequest(request)
            }
        }
    }

    private fun requestDestination(destination: AppDestination, source: BottomNavSource) {
        val request = BottomNavRequest(destination = destination, source = source)

        if (!bottomNavRequests.tryEmit(request)) {
            lifecycleScope.launch {
                bottomNavRequests.emit(request)
            }
        }
    }

    private fun handleBottomNavRequest(request: BottomNavRequest) {
        val previousDestination = destinationState.value
        val nextDestination = request.destination
        val hasRenderedFragment = supportFragmentManager.findFragmentById(R.id.fragment_container) != null
        val isReselect = previousDestination == nextDestination && hasRenderedFragment
        val startedAtNanos = SystemClock.elapsedRealtimeNanos()

        Timber.tag(TAG).i(
            "event=bottom_nav_transition_start source=%s previous_tab=%s next_tab=%s is_reselect=%s has_fragment=%s",
            request.source.logValue,
            previousDestination.logValue(),
            nextDestination.logValue(),
            isReselect,
            hasRenderedFragment,
        )

        val shouldAnimateMotion = request.source != BottomNavSource.INITIAL && request.source != BottomNavSource.RESTORE

        if (isReselect) {
            updateTabSelection(nextDestination, animateMotion = false)
            Timber.tag(TAG).i(
                "event=bottom_nav_transition_noop source=%s previous_tab=%s next_tab=%s result_status=noop latency_ms=%d",
                request.source.logValue,
                previousDestination.logValue(),
                nextDestination.logValue(),
                elapsedMs(startedAtNanos),
            )
            return
        }

        runCatching {
            destinationState.value = nextDestination
            updateTabSelection(nextDestination, animateMotion = shouldAnimateMotion)
            renderFragment(nextDestination.toFragment())
        }.onSuccess {
            Timber.tag(TAG).i(
                "event=bottom_nav_transition_success source=%s previous_tab=%s next_tab=%s result_status=success latency_ms=%d",
                request.source.logValue,
                previousDestination.logValue(),
                nextDestination.logValue(),
                elapsedMs(startedAtNanos),
            )
        }.onFailure { throwable ->
            Timber.tag(TAG).e(
                throwable,
                "event=bottom_nav_transition_failed source=%s previous_tab=%s next_tab=%s result_status=failed latency_ms=%d",
                request.source.logValue,
                previousDestination.logValue(),
                nextDestination.logValue(),
                elapsedMs(startedAtNanos),
            )
        }
    }

    private fun elapsedMs(startedAtNanos: Long): Long {
        return (SystemClock.elapsedRealtimeNanos() - startedAtNanos) / 1_000_000L
    }

    private fun AppDestination.logValue(): String {
        return name.lowercase(Locale.US)
    }

    private fun updateTabSelection(destination: AppDestination, animateMotion: Boolean) {
        val activeColor = ContextCompat.getColor(this, R.color.color_21_101_192)
        val inactiveColor = ContextCompat.getColor(this, R.color.color_73_69_79)

        styleTab(
            iconView = binding.homeIcon,
            labelView = binding.homeLabel,
            isSelected = destination == AppDestination.HOME,
            activeIconRes = AppDestination.HOME.activeIconRes,
            inactiveIconRes = AppDestination.HOME.inactiveIconRes,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            animateMotion = animateMotion,
        )
        styleTab(
            iconView = binding.mapIcon,
            labelView = binding.mapLabel,
            isSelected = destination == AppDestination.MAP,
            activeIconRes = AppDestination.MAP.activeIconRes,
            inactiveIconRes = AppDestination.MAP.inactiveIconRes,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            animateMotion = animateMotion,
        )
        styleTab(
            iconView = binding.familiesIcon,
            labelView = binding.familiesLabel,
            isSelected = destination == AppDestination.FAMILIES,
            activeIconRes = AppDestination.FAMILIES.activeIconRes,
            inactiveIconRes = AppDestination.FAMILIES.inactiveIconRes,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            animateMotion = animateMotion,
        )

        animateActiveIndicator(destination, animateMotion)
    }

    private fun styleTab(
        iconView: ImageView,
        labelView: TextView,
        isSelected: Boolean,
        activeIconRes: Int,
        inactiveIconRes: Int,
        activeColor: Int,
        inactiveColor: Int,
        animateMotion: Boolean,
    ) {
        val targetColor = if (isSelected) activeColor else inactiveColor
        val targetLetterSpacing = if (isSelected) {
            BOTTOM_NAV_LABEL_ACTIVE_LETTER_SPACING_EM
        } else {
            BOTTOM_NAV_LABEL_INACTIVE_LETTER_SPACING_EM
        }
        val targetWeight = if (isSelected) {
            BOTTOM_NAV_LABEL_ACTIVE_WEIGHT
        } else {
            BOTTOM_NAV_LABEL_INACTIVE_WEIGHT
        }

        iconView.setImageResource(if (isSelected) activeIconRes else inactiveIconRes)
        animateTabColor(iconView, labelView, targetColor, animateMotion)
        animateTabLabelTypography(
            labelView = labelView,
            targetWeight = targetWeight,
            targetLetterSpacing = targetLetterSpacing,
            animateMotion = animateMotion,
        )
    }

    private fun animateTabColor(
        iconView: ImageView,
        labelView: TextView,
        targetColor: Int,
        animateMotion: Boolean,
    ) {
        tabColorAnimators.remove(iconView.id)?.cancel()
        val startColor = labelView.currentTextColor

        if (!animateMotion || startColor == targetColor) {
            setTabColor(iconView, labelView, targetColor)
            return
        }

        val animator = ValueAnimator.ofArgb(startColor, targetColor).apply {
            duration = BOTTOM_NAV_EFFECTS_DURATION_MS
            interpolator = bottomNavEffectsInterpolator
            addUpdateListener { valueAnimator ->
                val animatedColor = valueAnimator.animatedValue as Int
                setTabColor(iconView, labelView, animatedColor)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    tabColorAnimators.remove(iconView.id)
                }

                override fun onAnimationCancel(animation: Animator) {
                    tabColorAnimators.remove(iconView.id)
                }
            })
        }

        tabColorAnimators[iconView.id] = animator
        animator.start()
    }

    private fun setTabColor(iconView: ImageView, labelView: TextView, color: Int) {
        iconView.imageTintList = ColorStateList.valueOf(color)
        labelView.setTextColor(color)
    }

    private fun animateTabLabelTypography(
        labelView: TextView,
        targetWeight: Int,
        targetLetterSpacing: Float,
        animateMotion: Boolean,
    ) {
        tabLabelTypographyAnimators.remove(labelView.id)?.cancel()
        val startWeight = labelView.typeface?.weight ?: BOTTOM_NAV_LABEL_INACTIVE_WEIGHT
        val startLetterSpacing = labelView.letterSpacing

        if (!animateMotion || (startWeight == targetWeight && abs(startLetterSpacing - targetLetterSpacing) < 0.0001f)) {
            setTabLabelTypography(labelView, targetWeight, targetLetterSpacing)
            return
        }

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = BOTTOM_NAV_EFFECTS_DURATION_MS
            interpolator = bottomNavEffectsInterpolator
            addUpdateListener { valueAnimator ->
                val fraction = valueAnimator.animatedValue as Float
                val animatedWeight = startWeight + ((targetWeight - startWeight) * fraction).toInt()
                val animatedLetterSpacing = startLetterSpacing + ((targetLetterSpacing - startLetterSpacing) * fraction)
                setTabLabelTypography(labelView, animatedWeight, animatedLetterSpacing)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    tabLabelTypographyAnimators.remove(labelView.id)
                }

                override fun onAnimationCancel(animation: Animator) {
                    tabLabelTypographyAnimators.remove(labelView.id)
                }
            })
        }

        tabLabelTypographyAnimators[labelView.id] = animator
        animator.start()
    }

    private fun setTabLabelTypography(labelView: TextView, weight: Int, letterSpacing: Float) {
        val currentTypeface = labelView.typeface
        val isItalic = currentTypeface?.isItalic == true
        labelView.typeface = Typeface.create(currentTypeface, weight, isItalic)
        labelView.letterSpacing = letterSpacing
    }

    private fun animateActiveIndicator(destination: AppDestination, animateMotion: Boolean) {
        val indicator = binding.bottomNavActiveIndicator
        val targetTab = destination.toBottomNavTabViewOrNull()

        indicator.animate().cancel()

        if (targetTab == null) {
            if (animateMotion) {
                indicator.animate()
                    .alpha(0f)
                    .setDuration(BOTTOM_NAV_EFFECTS_DURATION_MS)
                    .setInterpolator(bottomNavEffectsInterpolator)
                    .start()
            } else {
                indicator.alpha = 0f
            }
            return
        }

        if (indicator.width == 0 || targetTab.width == 0) {
            binding.bottomNavBar.post {
                animateActiveIndicator(destination, animateMotion = false)
            }
            return
        }

        val targetTranslationX = targetTab.left + (targetTab.width - indicator.width) / 2f
        if (!animateMotion) {
            indicator.translationX = targetTranslationX
            indicator.alpha = 1f
            return
        }

        indicator.animate()
            .translationX(targetTranslationX)
            .alpha(1f)
            .setDuration(BOTTOM_NAV_SPATIAL_DURATION_MS)
            .setInterpolator(bottomNavSpatialInterpolator)
            .start()
    }

    private fun AppDestination.toBottomNavTabViewOrNull(): View? {
        return when (this) {
            AppDestination.HOME -> binding.homeTab
            AppDestination.MAP -> binding.mapTab
            AppDestination.FAMILIES -> binding.familiesTab
            AppDestination.PROFILE -> null
        }
    }

    private fun AppDestination.toFragment(): Fragment {
        return when (this) {
            AppDestination.HOME -> HomeFragment()
            AppDestination.MAP -> MapFragment()
            AppDestination.FAMILIES -> FamiliesFragment()
            AppDestination.PROFILE -> ProfileFragment()
        }
    }

    private fun openAuthAndFinish() {
        startActivity(
            Intent(this, AuthActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            },
        )
        finish()
    }

    private fun applySystemInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val systemBarsInsets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topBar.updatePadding(top = baseTopBarPaddingTop + systemBarsInsets.top)

            (binding.createFamilyFab.layoutParams as ViewGroup.MarginLayoutParams).apply {
                bottomMargin = baseFabBottomMargin + systemBarsInsets.bottom
                binding.createFamilyFab.layoutParams = this
            }
            (binding.bottomNavBar.layoutParams as ViewGroup.MarginLayoutParams).apply {
                bottomMargin = baseBottomNavMarginBottom + systemBarsInsets.bottom
                binding.bottomNavBar.layoutParams = this
            }
            windowInsets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_CURRENT_DESTINATION, destinationState.value.name)
    }

    override fun onDestroy() {
        tabColorAnimators.values.forEach { animator ->
            animator.cancel()
        }
        tabColorAnimators.clear()

        tabLabelTypographyAnimators.values.forEach { animator ->
            animator.cancel()
        }
        tabLabelTypographyAnimators.clear()

        super.onDestroy()
    }
}

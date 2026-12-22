package com.leekleak.trafficlight.services.overlay

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.leekleak.core.ui.theme.LocalBlurEnabled
import com.leekleak.trafficlight.MainActivity
import com.leekleak.trafficlight.R
import com.leekleak.trafficlight.database.AppPreferenceRepo
import com.leekleak.trafficlight.ui.theme.AppThemeWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.core.annotation.InjectedParam
import timber.log.Timber
import java.util.function.Consumer
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val DEFAULT_Y_DP = 96
private const val BLUR_RADIUS_DP = 24
private const val PRIVATE_FLAG_NO_MOVE_ANIMATION = 0x40
private val CornerRadius = 8.dp

class OverlayWindow(
    @InjectedParam serviceScope: LifecycleCoroutineScope,
    @InjectedParam private val content: OverlayContent,
    context: Context,
    private val appPreferenceRepo: AppPreferenceRepo,
) {
    private val scope = CoroutineScope(serviceScope.coroutineContext + SupervisorJob(serviceScope.coroutineContext[Job]))
    private val windowContext = context.overlayWindowContext()
    private val windowManager = windowContext.getSystemService(WindowManager::class.java)
    private val owner = OverlayOwner()
    private var dialog: Dialog? = null
    private val screenOn = MutableStateFlow(true)
    private val landscape = MutableStateFlow(context.resources.configuration.isLandscape)

    private var crossWindowBlur by mutableStateOf(false)
    private val crossWindowBlurListener = Consumer<Boolean> { crossWindowBlur = it }

    fun show() {
        scope.launch {
            val density = windowContext.resources.displayMetrics.density
            val defaultPosition = 0 to (DEFAULT_Y_DP * density).roundToInt()
            val [x, y] = appPreferenceRepo.overlayPosition.first() ?: defaultPosition

            val root = DragLayout(windowContext).apply {
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                addView(
                    ComposeView(windowContext).apply {
                        setContent {
                            AppThemeWrapper(appPreferenceRepo) {
                                OverlayFrame(crossWindowBlur) { content.Content() }
                            }
                        }
                    }
                )
            }

            val dialog = Dialog(windowContext, R.style.Theme_TrafficLight_Overlay)
            val window = dialog.window ?: return@launch
            dialog.setCancelable(false)
            dialog.setContentView(root)
            window.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            window.addFlags(
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            )
            window.setLayout(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            window.setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            window.setBackgroundDrawable(
                GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = CornerRadius.value * density
                }
            )
            window.disableMoveAnimation()
            window.moveTo(x, y)

            owner.resume()
            try {
                dialog.show()
                // Stay hidden until we know if the content is allowed in the current orientation.
                dialog.hide()
            } catch (e: WindowManager.BadTokenException) {
                Timber.e(e, "Failed to add overlay window")
                owner.destroy()
                return@launch
            } catch (e: SecurityException) {
                Timber.e(e, "Failed to add overlay window due to permissions")
                owner.destroy()
                return@launch
            }
            this@OverlayWindow.dialog = dialog

            launch {
                combine(landscape, content.portraitOnly, screenOn) { landscape, portraitOnly, screenOn ->
                    val visible = !(landscape && portraitOnly)
                    visible to (visible && screenOn)
                }.collect { [visible, active] ->
                    if (visible) dialog.show() else dialog.hide()
                    if (active) content.start(scope) else content.stop()
                }
            }

            launch {
                appPreferenceRepo.overlayPosition.filter { it == null }.collect {
                    window.moveTo(defaultPosition.first, defaultPosition.second)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                windowManager.addCrossWindowBlurEnabledListener(crossWindowBlurListener)
                val blurRadius = (BLUR_RADIUS_DP * density).roundToInt()
                appPreferenceRepo.blur.collect { enabled ->
                    window.setBackgroundBlurRadius(if (enabled) blurRadius else 0)
                }
            }
        }
    }

    fun close() {
        scope.cancel()
        dialog?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                windowManager.removeCrossWindowBlurEnabledListener(crossWindowBlurListener)
            }
            it.dismiss()
            owner.destroy()
        }
        dialog = null
        content.close()
    }

    fun screenStateChange(on: Boolean) {
        screenOn.value = on
    }

    fun configurationChange(configuration: Configuration) {
        landscape.value = configuration.isLandscape
    }

    private fun Window.moveTo(x: Int, y: Int) {
        attributes = attributes.also {
            it.x = x
            it.y = y
        }
    }

    private fun Window.disableMoveAnimation() {
        attributes = attributes.also {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                it.setCanPlayMoveAnimation(false)
            } else {
                try {
                    val privateFlags = WindowManager.LayoutParams::class.java.getField("privateFlags")
                    privateFlags.setInt(it, privateFlags.getInt(it) or PRIVATE_FLAG_NO_MOVE_ANIMATION)
                } catch (e: ReflectiveOperationException) {
                    Timber.e(e, "Failed to disable overlay move animation")
                }
            }
        }
    }

    private fun openApp() {
        windowContext.startActivity(
            Intent(windowContext, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        )
    }

    private inner class DragLayout(context: Context) : FrameLayout(context) {
        private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
        private var downRawX = 0f
        private var downRawY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false

        init {
            setOnClickListener { openApp() }
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            val window = dialog?.window
            if (window == null || !isAttachedToWindow) return true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragging = false
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = window.attributes.x
                    startY = window.attributes.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && hypot(dx, dy) > touchSlop) dragging = true
                    if (dragging) window.moveTo(startX + dx.roundToInt(), startY + dy.roundToInt())
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        val x = window.attributes.x
                        val y = window.attributes.y
                        scope.launch { appPreferenceRepo.setOverlayPosition(x, y) }
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        performClick()
                    }
                }
            }
            return true
        }
    }
}

@Composable
fun OverlayFrame(crossWindowBlur: Boolean = false, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(CornerRadius)
    val blurred = crossWindowBlur && LocalBlurEnabled.current
    Box(
        modifier = Modifier
            .clip(shape)
            .background(colorScheme.surfaceContainer.copy(alpha = if (blurred) 0.6f else 0.9f))
            .border(1.5.dp, colorScheme.outlineVariant.copy(alpha = 0.9f), shape)
    ) {
        content()
    }
}

private val Configuration.isLandscape get() = orientation == Configuration.ORIENTATION_LANDSCAPE

private fun Context.overlayWindowContext(): Context {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return this
    val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    return createDisplayContext(display)
        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
}

private class OverlayOwner : SavedStateRegistryOwner {
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        field = LifecycleRegistry(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    init {
        savedStateRegistryController.performRestore(null)
    }

    fun resume() {
        lifecycle.currentState = Lifecycle.State.RESUMED
    }

    fun destroy() {
        lifecycle.currentState = Lifecycle.State.DESTROYED
    }
}

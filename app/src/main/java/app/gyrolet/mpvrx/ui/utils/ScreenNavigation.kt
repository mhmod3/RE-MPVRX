/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 */

package app.gyrolet.mpvrx.ui.utils

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import app.gyrolet.mpvrx.preferences.PlayerPreferences
import app.gyrolet.mpvrx.preferences.preference.collectAsState
import app.gyrolet.mpvrx.presentation.Screen
import app.gyrolet.mpvrx.presentation.crash.UiDiagnostics
import app.gyrolet.mpvrx.ui.browser.LocalNavigationBarHeight
import app.gyrolet.mpvrx.ui.browser.NavigationBarState
import app.gyrolet.mpvrx.ui.player.BackAnimationStyle
import app.gyrolet.mpvrx.ui.preferences.ScrollableSettingsScreen
import app.gyrolet.mpvrx.ui.theme.AppMotion
import app.gyrolet.mpvrx.ui.tv.TvEdgeToEdgeScreen
import app.gyrolet.mpvrx.ui.tv.TvScreenFocusHost
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

internal val LocalCurrentScreen = staticCompositionLocalOf<Screen?> { null }

/** Keeps the viewport full height and accounts for [LocalNavigationBarHeight] in its content and controls. */
interface BottomOverlayAwareScreen : Screen

private val BackCardFallbackRadius = 24.dp
private val BackCardElevation = 10.dp
private const val OPAQUE_ROOT_KEY = "mpvRx.opaqueRoot"

private val Scene<Screen>.isOpaqueRoot: Boolean
  get() = entries.any { it.metadata[OPAQUE_ROOT_KEY] == true }

/** One host for full screens and nested panes, including system/predictive Back and saved state. */
@Composable
internal fun ScreenNavDisplay(
  backStack: NavBackStack<Screen>,
  modifier: Modifier = Modifier,
  opaqueBackground: Boolean = false,
  /**
   * Entries at or above this screen in the stack are marked opaque roots: the transition slides
   * them instead of fading through. Decided once per entry, so pushing/popping the screen never
   * flips the animation of an entry that is already on screen.
   */
  opaqueFrom: Screen? = null,
  /**
   * TV: inset every entry by the overscan-safe margins, except screens that are full-bleed media
   * or lay out their own safe area ([TvEdgeToEdgeScreen]). Set only by the top-level host.
   */
  tvSafeArea: Boolean = false,
  tvAutoFocus: Boolean = true,
  tvFocusRequestKey: Any? = Unit,
  bottomOverlayClearance: Dp = 0.dp,
  bottomOverlayExempt: Set<Screen> = emptySet(),
  /** Peek without its scrim fade: one pure slide, for panes whose pages are opaque cards. */
  purePeekSlide: Boolean = false,
  onBack: () -> Unit = { backStack.popSafely() },
  content: @Composable (Screen) -> Unit = { it.Content() },
) {
  val preferences = koinInject<PlayerPreferences>()
  val style by preferences.appBackStyle.collectAsState()
  val speed by preferences.animationSpeed.collectAsState()
  val reduceMotion = AppMotion.shouldReduceMotion()
  val layoutDirection = LocalLayoutDirection.current
  val direction = if (layoutDirection == LayoutDirection.Ltr) 1 else -1
  val density = LocalDensity.current
  val peekTravelPx = with(density) { PeekMaxTravel.roundToPx() }
  val cardRadiusPx = with(density) { BackCardFallbackRadius.toPx() }
  val cardElevationPx = with(density) { BackCardElevation.toPx() }
  val view = LocalView.current
  val backGesture = remember { BackGestureMemory() }
  val backPreview = remember { BackPreviewState() }
  val hostBounds = remember { WindowBounds() }
  val pushedEntries = remember { PushedEntries() }
  pushedEntries.observe(backStack.toList())
  val surfaceBackground = MaterialTheme.colorScheme.background

  // Screens at/above [opaqueFrom] (Preferences, Appearance...) cover the browser completely.
  // When both ends of a transition are opaque we use the normal overlapping transition on a
  // solid host background instead of the transparent-slide variants.
  val opaqueFromIndex = opaqueFrom?.let { backStack.indexOf(it) } ?: -1
  val topOpaque = opaqueBackground || (opaqueFromIndex >= 0 && backStack.lastIndex >= opaqueFromIndex)
  // What the top of the stack was before the current transition began; only catches up once the
  // transition has finished, so a transition into the first opaque screen is not treated as opaque.
  var settledTopOpaque by remember { mutableStateOf(topOpaque) }
  val settleMillis = navigationDurationMillis(speed, 440) + 80
  LaunchedEffect(topOpaque, settleMillis) {
    if (topOpaque != settledTopOpaque) {
      delay(settleMillis.toLong())
      settledTopOpaque = topOpaque
    }
  }

  /** True when the screen being navigated to, and the one being left, are both opaque. */
  fun opaqueToOpaque(targetIndex: Int): Boolean =
    opaqueBackground || (settledTopOpaque && opaqueFromIndex >= 0 && targetIndex >= opaqueFromIndex)

  val slidesPages = !reduceMotion && style != BackAnimationStyle.SoftFade

  fun backTransition(
    @NavigationEvent.SwipeEdge edge: Int,
    gesture: Boolean,
    leavingOpaqueRoot: Boolean,
  ): ContentTransform {
    // Peek always slides the leaving page toward the layout's trailing edge, whichever side was
    // swiped, so the main content stays uncovered on the leading side (reversed in RTL). Other
    // styles still follow the Back edge, including the universal direction of a Back press.
    val exitDirection =
      if (style == BackAnimationStyle.Peek || (slidesPages && leavingOpaqueRoot)) {
        direction
      } else {
        screenBackExitDirection(edge)
      }
    return when {
      purePeekSlide && style == BackAnimationStyle.Peek && !reduceMotion ->
        purePeekBack(exitDirection, speed, gesture, peekTravelPx)
      slidesPages && leavingOpaqueRoot ->
        backNavigationTransition(BackAnimationStyle.Peek, exitDirection, speed, gesture, peekTravelPx)
      reduceMotion -> softFadeTransition(speed)
      else -> backNavigationTransition(style, exitDirection, speed, gesture, peekTravelPx)
    }
  }

  NavDisplay(
    backStack = backStack,
    modifier =
      modifier
        .clipToBounds()
        .background(surfaceBackground)
        .onGloballyPositioned { hostBounds.rect = it.boundsInWindow() },
    onBack = onBack,
    sizeTransform = null,
    transitionSpec = {
      // Opening a screen, or a back gesture that was cancelled: no gesture is being finished.
      if (initialState.key != targetState.key) backGesture.forget()
      when {
        purePeekSlide && style == BackAnimationStyle.Peek && !reduceMotion ->
          purePeekForward(direction, speed)
        // Settings is an opaque cover over the browser, so the page underneath can stay in place.
        slidesPages && targetState.isOpaqueRoot ->
          forwardNavigationTransition(BackAnimationStyle.Peek, direction = 1, speed)
        reduceMotion -> softFadeTransition(speed)
        else -> forwardNavigationTransition(style, direction, speed)
      }
    },
    popTransitionSpec = {
      // Also asked while a gesture is held, for the screen it previews; the pop then continues
      // the gesture's motion from wherever it left both screens.
      val held = backGesture.takeIf { it.matches(initialState.key, targetState.key) }
      if (held?.suppressed == true) {
        EnterTransition.None togetherWith ExitTransition.None
      } else {
        backTransition(
          edge = held?.edge ?: NavigationEvent.EDGE_NONE,
          gesture = false,
          leavingOpaqueRoot = initialState.isOpaqueRoot,
        )
      }
    },
    predictivePopTransitionSpec = { edge ->
      // Predictive back: the pop has not been committed yet, so the destination is one below the top.
      backGesture.record(initialState.key, targetState.key, edge, false)
      backTransition(edge, gesture = true, leavingOpaqueRoot = initialState.isOpaqueRoot)
    },
    entryProvider = { route ->
      NavEntry(route, metadata = if (route == opaqueFrom) mapOf(OPAQUE_ROOT_KEY to true) else emptyMap()) {
        val entryColor = MaterialTheme.colorScheme.background
        // Inset-aware lists reserve clearance in their scroll content so the page can continue
        // behind the floating mini-player instead of exposing an empty host-background strip.
        val scrollHandlesOverlay =
          route is BottomOverlayAwareScreen ||
            route is ScrollableSettingsScreen
        val insetByHost =
          bottomOverlayClearance > 0.dp &&
            route !in bottomOverlayExempt &&
            !NavigationBarState.isInSelectionMode &&
            !scrollHandlesOverlay
        val inheritedClearance = LocalNavigationBarHeight.current
        // While a back gesture is held, the screen it would return to waits in PreEnter.
        val enterExit = LocalNavAnimatedContentScope.current.transition
        if (enterExit.currentState == EnterExitState.PreEnter && enterExit.targetState == EnterExitState.PreEnter) {
          DisposableEffect(backPreview, route) {
            backPreview.previewed = route
            onDispose {
              if (backPreview.previewed == route) {
                backPreview.previewed = null
                // A cancelled gesture leaves the previewed page below the top of the stack.
                if (backStack.lastOrNull() != route) backGesture.forget()
              }
            }
          }
        }
        val previewed = backPreview.previewed
        // An entering page is composed before NavDisplay applies its enter transform (offset /
        // alpha) to it, drawing one frame at identity over the page beneath (the entering page
        // flashing in on top). Hold still-entering pages transparent through that first frame;
        // the effect below lifts it from the next frame, when the transform is in place. A held
        // Back gesture stays in PreEnter, so the preview still runs from that next frame on.
        var enteringFirstFrame by remember(route) { mutableStateOf(true) }
        LaunchedEffect(route) { enteringFirstFrame = false }
        val diagnosticName = route::class.simpleName ?: "UnknownScreen"
        DisposableEffect(route) {
          UiDiagnostics.onScreenEntered(diagnosticName)
          onDispose { UiDiagnostics.onScreenExited(diagnosticName) }
        }
        val hideEnteringFirstFrame =
          enteringFirstFrame && enterExit.currentState == EnterExitState.PreEnter
        // The screen Back is taking away, from the first frame of a gesture until it has left.
        val leaving =
          route !in backStack ||
            (
              route == backStack.lastOrNull() &&
                (
                  (previewed != null && previewed != route) ||
                    enterExit.pendingTargetState == EnterExitState.PostExit
                )
            )
        val liftsOff = leaving && !reduceMotion && style == BackAnimationStyle.Expressive
        val cardFraction by animateFloatAsState(
          targetValue = if (liftsOff) 1f else 0f,
          animationSpec = tween(if (liftsOff) 90 else 240),
          label = "backCard",
        )
        // Peek moves one page over or off another: the pushed page, or the one Back takes away. It
        // wears the display's corners while it moves; the page it uncovers stays put underneath.
        val peekMotion = !reduceMotion && (style == BackAnimationStyle.Peek || (slidesPages && route == opaqueFrom))
        val pushedIn =
          route in pushedEntries.added &&
            route == backStack.lastOrNull() &&
            enterExit.targetState == EnterExitState.Visible &&
            enterExit.currentState != EnterExitState.Visible
        val peekMoving by rememberUpdatedState(peekMotion && !liftsOff && (leaving || pushedIn))
        CompositionLocalProvider(
          LocalCurrentScreen provides route,
          LocalNavigationBarHeight provides if (insetByHost) 0.dp else inheritedClearance,
        ) {
          Surface(
            Modifier
              .fillMaxSize()
              .graphicsLayer { alpha = if (hideEnteringFirstFrame) 0f else 1f }
              .backNavigationCard(
                view = view,
                host = hostBounds,
                peek = { peekMoving },
                fraction = { cardFraction },
                fallbackRadiusPx = cardRadiusPx,
                elevationPx = cardElevationPx,
                matchDisplayCorners = style == BackAnimationStyle.Expressive,
              ),
            color = androidx.compose.ui.graphics.Color.Transparent,
            contentColor = androidx.compose.material3.contentColorFor(entryColor),
          ) {
            Box(
              Modifier
                .fillMaxSize()
                .padding(bottom = if (insetByHost) bottomOverlayClearance else 0.dp),
            ) {
              Surface(Modifier.fillMaxSize(), color = entryColor) {
                // TV: predictable initial focus, focus restored on Back, and overscan-safe content.
                TvScreenFocusHost(
                  scope = route,
                  safeArea = tvSafeArea && route !is TvEdgeToEdgeScreen,
                  active = route == backStack.lastOrNull(),
                  autoFocus = tvAutoFocus,
                  focusRequestKey = tvFocusRequestKey,
                ) {
                  content(route)
                }
              }
            }
          }
        }
      }
    },
  )
}

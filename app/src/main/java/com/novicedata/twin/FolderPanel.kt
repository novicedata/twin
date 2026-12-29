package com.novicedata.twin

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.FloatSpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.E
import kotlin.math.roundToInt
import kotlin.math.sqrt
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import com.kyant.backdrop.isRenderEffectSupported
import kotlinx.coroutines.launch

@Composable
internal fun FolderPanel(
    folder: FolderEntry, apps: Map<String, AppEntry>, drag: HomeDragState, page: Int,
    homeDestinations: List<Int>, dockVacancies: List<Int>, onDismiss: () -> Unit,
    onRename: (String) -> Unit, onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    onMoveOut: (String, DropTarget) -> Unit,
    color: Long? = null, onColor: (Long?) -> Unit = {}, onAddApps: (() -> Unit)? = null,
    size: FolderSize? = null, onSize: (FolderSize?) -> Unit = {},
    onReorder: (String, Int) -> Unit = { _, _ -> }, onSortAlphabetically: (() -> Unit)? = null,
    /** Resize, reorder by drag, drag out past the edge and Sort A to Z: [FeatureGate.FOLDER_EDITING]. */
    editing: Boolean = true,
    /** Home receives the drop once the finger leaves this panel. */
    onCarryStart: (() -> Unit)? = null, onCarryFinish: (cancelled: Boolean) -> Unit = {},
    /** The same fixed, reduced-resolution blur that fades in behind the card. */
    folderGround: com.kyant.backdrop.Backdrop? = null,
) {
    // The Performance log counts the frames while the folder opens (its entrance runs well inside this).
    LaunchedEffect(Unit) {
        PerfLog.begin(PerfScenario.FOLDER)
        try { kotlinx.coroutines.delay(700) } finally { PerfLog.end(PerfScenario.FOLDER) }
    }
    var title by rememberSaveable(folder.id) { mutableStateOf(folder.title) }
    // Zoom in from the folder's tile on Home and back into it on close, like iPhone folders.
    val appear = remember(folder.id) { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember(folder.id) { mutableStateOf(false) }
    // True from the moment an app is carried past the card's edge: the panel is drawn at zero opacity but stays, because
    // it is the window that has the finger and has to keep receiving it until the app is let go.
    var carrying by remember(folder.id) { mutableStateOf(false) }
    val carryFade by androidx.compose.animation.core.animateFloatAsState(if (carrying) 0f else 1f,
        TwinMotion.spring(TwinMotion.Quick), label = "folder carry fade")
    // The 0.6.9 motion pass (MO5, the Lab's "Grow from the icon"): the apps arrive together with the
    // panel and leave with it — the one-after-another settle the pass first struck is gone (27.b.8.7.71).
    val pass = TwinMotion.v2
    val still = pass && LocalReduceMotion.current
    // Where along its grow's road the panel steps in (27.b.8.10.8): the lab's folder
    // knob while the lab is on — read here, in composition, so the panel takes a
    // slider's new word the next time it stands — and its baked measure otherwise,
    // the road's head, where the grow stands on its tile whole.
    val panelRecipe = rememberGlassRecipe()
    val growPathStart = panelRecipe.folderGrowPathStart
    // The lab speed applies to opening and closing, leaving predictive back alone.
    val folderSpeed = panelRecipe.folderSpeed
    val close: () -> Unit = {
        if (!closing) { closing = true; scope.launch {
            appear.animateTo(0f, folderCloseSpec(folderSpeed, appear.value))
            onDismiss()
        } }
    }
    val tile = remember(folder.id) { IconBounds.of(folder.id) }
    var panelBounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    DisposableEffect(folder.id) { onDispose { if (title.isNotBlank() && title != folder.title) onRename(title) } }
    DisposableEffect(drag, folder.id) {
        drag.activeSourceScope = folder.id
        onDispose { if (drag.activeSourceScope == folder.id) drag.activeSourceScope = null }
    }
    // The folder's own opening runs at full damping (27.b.8.8.3, the owner's word): the shared
    // Appear token's .78 overshot the panel's standing size by a percent or two at the end of
    // the grow, so the panel swelled once more before it settled. Appear's stiffness, no bounce.
    LaunchedEffect(folder.id) {
        appear.animateTo(1f, FolderOpenSpec(folderSpeed))
    }
    DisposableEffect(folder.id) {
        onDispose(FolderOpening.register(folder.id, appear.asState()))
    }
    val folderLook = LocalFolderLook.current
    val solidGlass = LocalSolidGlass.current
    // The activity the posted ground is keyed by: the same owner the folder's field is registered
    // under (RegisterFolderBlur reads it the same way), so the panel finds the ground Home struck
    // under the key its field stands by.
    val glassOwner = LocalContext.current.asActivity()
    RegisterFolderBlur(homeFolder = true, carryFade = { carryFade }) { appear.value }
    // Mirrors Configuration.fitsRegularHomeLayout() (SizeClass.kt): the same signal every other screen already
    // uses to tell the cover screen apart from the unfolded inner screen, so a resized folder stays hinge-safe -
    // never past the inner screen's own ceiling, and never past the cover screen's narrower one.
    val config = LocalConfiguration.current
    val regular = remember(config) { config.fitsRegularHomeLayout() }
    val minFolderW = 280f; val minFolderH = 220f
    val maxFolderW = if (regular) 640f else 520f
    val maxFolderH = if (regular) 620f else 560f
    // -1 means "not sized yet": the real auto height depends on the title/swatches/Add Apps header's own measured
    // height (it can wrap, grow with text scale, etc.) plus the real inset-adjusted window below, not a flat
    // fraction of the screen - a flat fraction is what used to leave the card with almost no bottom margin, its
    // rounded corners reading as hard edges because there was no visible gap left to round into.
    var folderW by remember(folder.id) { mutableFloatStateOf(size?.width?.coerceIn(minFolderW, maxFolderW) ?: -1f) }
    var folderH by remember(folder.id) { mutableFloatStateOf(size?.height?.coerceIn(minFolderH, maxFolderH) ?: -1f) }
    val density = LocalDensity.current.density
    // Predictive back: the folder shrinks toward its icon as you swipe, and closes (or springs
    // back) when you let go — on the activity's dispatcher now, the one dispatcher there is.
    // The spring back runs at full damping too (27.b.8.8.3): Quick's .8 bounced the panel past
    // its size on the way back.
    PredictiveBack(enabled = !closing, onProgress = { p -> scope.launch { appear.snapTo(1f - .35f * p) } },
        onCancel = { scope.launch { appear.animateTo(1f, TwinMotion.spring(1f to 700f)) } },
        onBack = { close() })
    // No dim is drawn here any more (27.b.8.7.73): the dim stands in Home's window, which reaches the strips this
    // window is kept out of; this box keeps the taps that close the folder and the ground the panel centres on.
    // Keep the full-window hit target, but composite only the moving column.
    Box(Modifier.fillMaxSize()
        .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = stringResource(R.string.close_folder),
            onClick = close,
        )
        .testTag("folder-panel"),
        contentAlignment = Alignment.Center) {
        // The ground above stays full-bleed under the island/camera; only the centered content needs to clear it -
        // same split TopPanels.kt uses. Without this, a short folder centers high enough to land under the island.
        // No imePadding any more (27.b.8.7.78): renaming the folder raised the keyboard and the padding
        // carried the whole panel up the screen with it, the Duo's panel never moving. In the panel's own
        // window the system was told to do nothing for the keyboard (ADJUST_NOTHING), so the panel kept
        // its seat outright. In the activity's window (27.b.8.10.0) the window is adjustResize: the
        // keyboard shrinks the room this box is centred in, and the centred panel would rise by half
        // the loss. The seat is kept by measure instead: the tallest room this configuration has
        // offered is remembered below, and the column is laid half the shrink lower (see seatCompDp),
        // which is the keyboard's half exactly when the keyboard is what shrank the room, and
        // nothing when the room stands whole. The title field rides high above the card besides, so
        // the keyboard never reaches it either way.
        BoxWithConstraints(Modifier.windowInsetsPadding(WindowInsets.twinSafeTop).navigationBarsPadding(), contentAlignment = Alignment.Center) {
        var headerHeightPx by remember { mutableFloatStateOf(0f) }
        // The panel's seat against the keyboard (27.b.8.10.0): the standing room's height for this
        // configuration, and half of whatever the room has lost to the keyboard right now.
        var seatHeight by remember(config.screenWidthDp, config.screenHeightDp) { mutableStateOf(0.dp) }
        if (maxHeight > seatHeight) seatHeight = maxHeight
        val seatCompDp = (seatHeight - maxHeight).value / 2f
        val marginDp = TwinSpace.XL.dp
        // The header (title, swatches, Add Apps) can wrap or grow with text scale, so its real measured height,
        // not a guess, is what the card's own height budgets around - the same margin above and below either side.
        val availableH = (maxHeight - with(LocalDensity.current) { headerHeightPx.toDp() } - marginDp * 2)
            .coerceAtLeast(minFolderH.dp)
        val effectiveMaxFolderH = minOf(maxFolderH.dp, availableH).value
        // A folder nobody has sized by hand opens at the Duo's own card measure —
        // 293 × 348 pt on the inner screens (the re-audit, 27.b.8.4.7) — instead
        // of a share of the window, which made the card a different size on every
        // screen. On the cover the slot sweep (27.b.8.7.46) struck the panel's pixels
        // at two scales (its edges at 2.63 px/pt, its icons at 2.56), and the card
        // takes the mean scale, 2.595: about 296.9 × 353.5 pt. A size set by dragging
        // keeps its own values, as before.
        if (folderW < 0f) folderW = if (regular) 293f else 296.9f
        if (folderH < 0f) folderH = (if (regular) 348f else 353.5f).coerceIn(minFolderH, effectiveMaxFolderH)
        // A fold/unfold while open moves the ceiling live, and so does the header's own height (e.g. Reduce
        // Motion toggling text scale); follow both instead of leaving the card sitting where it no longer fits.
        LaunchedEffect(minFolderW, maxFolderW, minFolderH, effectiveMaxFolderH) {
            folderW = folderW.coerceIn(minFolderW, maxFolderW); folderH = folderH.coerceIn(minFolderH, effectiveMaxFolderH)
        }
        val hinge = LocalHinge.current?.takeIf { it.active && it.vertical }
        val targetDisplacementPx = remember(hinge, regular, tile, config.screenWidthDp, density) {
            val screenWidthPx = config.screenWidthDp * density
            // The half-page rule below is the wide layout's only (27.b.8.4.7): upright,
            // the Duo's card stands at the screen's own centre, and this rule used to
            // catch the upright window too — its wide card only clamped the push to
            // a few dp, where the Duo-measured card would have run the full quarter.
            if (hinge != null && hinge.vertical) {
                val leftHalfCenter = hinge.startPx / 2f
                val rightHalfCenter = (hinge.endPx + screenWidthPx) / 2f
                val isLeft = (tile?.exactCenterX() ?: (screenWidthPx / 2f)) < (hinge.startPx + hinge.endPx) / 2f
                val center = if (isLeft) leftHalfCenter else rightHalfCenter
                center - (screenWidthPx / 2f)
            } else if (regular && config.screenWidthDp >= 600 && config.screenWidthDp > config.screenHeightDp && tile != null) {
                val isLeft = tile.exactCenterX() < screenWidthPx / 2f
                val center = if (isLeft) screenWidthPx / 4f else screenWidthPx * 3f / 4f
                center - (screenWidthPx / 2f)
            } else {
                0f
            }
        }
        // The card still sagged below the window's own centre on device (the check
        // of 27.b.8.4.8): the box the column below centres in is padded by the
        // safe-area insets, whose top outweighs their bottom, so the centre it
        // offers sits low — by 23.2 dp on the cover, 20.6 wide and 2.6 upright,
        // struck off the captures against the window's centre. The column rises
        // by that much, so the card's centre lands on the window's centre; the
        // sideways half-page rule above is untouched.
        val centreLiftDp = when {
            !regular -> 23.2f
            config.screenWidthDp > config.screenHeightDp -> 20.6f
            else -> 2.6f
        }
        val targetX = folderDisplacementDp(targetDisplacementPx / density, config.screenWidthDp.toFloat(), folderW).dp
        val animatedDisplacementDp by animateDpAsState(
            targetValue = targetX,
            animationSpec = TwinMotion.spring(TwinMotion.Settle),
            label = "folder fold displacement" // english-only
        )
        // A sibling of the moving column samples the resting card. Wait for
        // registration so the first composition cannot bake the unfiltered
        // scene and then immediately replace it with the quarter-size field.
        val glass = folderLook.background == FolderBackground.GLASS && !solidGlass
        val fieldVisible by remember(appear) { derivedStateOf { appear.value > 0f } }
        val ground = if (glass && fieldVisible && FolderBlur.isHome(glassOwner))
            folderGround ?: PanelGlass.visibleHome(glassOwner) else null
        val panelShape = FolderGlass.panelShape
        val plate = if (ground != null && isRenderEffectSupported() && !SafeMode.active) {
            key(folder.id, folderW, folderH, config.screenWidthDp, config.screenHeightDp, density, targetX, ground) {
                bakedFolderPlate(
                    bounds = Modifier.offset(x = targetX, y = (seatCompDp - centreLiftDp).dp).size(folderW.dp, folderH.dp)
                ) { folderPanelGlass(ground, folderGround != null, panelRecipe.folderPanelTintAlpha) }
            }
        } else null
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier
            .offset(x = animatedDisplacementDp)
            // The card, not the title-and-card column, is what centres (27.b.8.4.7):
            // the column rises by half the header's measured height (its bottom
            // rest included), so the card's own centre lands where the column's
            // centre is — the Duo's card stands at the screen's centre, title above.
            .offset(y = (-(headerHeightPx / density / 2f) - centreLiftDp + seatCompDp).dp)
            .onGloballyPositioned { panelBounds = it.boundsInWindow() }
            .graphicsLayer {
                val p = appear.value
                val opacity = p.coerceIn(0f, 1f) * carryFade
                alpha = opacity
                if (still) {
                    // Reduce Motion with the pass: the folder fades in where it opens; nothing scales or moves.
                    alpha = opacity * p.coerceIn(0f, 1f)
                } else {
                    // The grow is one road (27.b.8.10.8): the scale runs from the tile's
                    // own share of the panel to the whole while the centre rides from
                    // the tile's centre to the panel's seat, and both read the one
                    // measure q — where the panel stands along the road. The lab's
                    // folder knob names where the panel steps in on that road: q
                    // starts at the knob's word and runs to the road's end from there,
                    // so at every setting the panel stands on the grow's own path,
                    // never in the blend of a slide and a swell the starting-scale
                    // word of 27.b.8.10.7 made — a deep setting stood a near-whole
                    // panel pinned to its tile's centre and let it slide, and at an
                    // edge tile that panel began past the screen's edge, as the owner
                    // saw it. Closing and the predictive swipe run the same q
                    // backwards whole. Where no tile stands there is no road to read:
                    // the scale takes the struck nominal share (the tile's own .2 of
                    // the panel) and the panel grows where it stands, as it did. The
                    // baked picture moves with the grid in both directions.
                    val q = FolderOpening.growProgress(p, growPathStart)
                    val tileShare = if (tile != null && panelBounds.width > 0f)
                        (tile.width().toFloat() / panelBounds.width).coerceIn(0f, 1f) else .2f
                    scaleX = FolderOpening.growScale(q, tileShare)
                    scaleY = scaleX
                    if (tile != null && panelBounds.width > 0f) {
                        translationX = (tile.exactCenterX() - panelBounds.center.x) * (1f - q)
                        translationY = (tile.exactCenterY() - panelBounds.center.y) * (1f - q)
                        // Hand off the tile to the grid first. The plate and title have independent fades.
                        alpha = if (pass) carryFade * FolderOpening.panelAlpha(p)
                            else opacity * (p * 1.8f).coerceIn(0f, 1f)
                    }
                }
            }) {
        // Just the title now (27.b.8.7.78): the options button that kept the row's right end — and
        // the popup under it, with the folder's colour swatches, Sort A to Z and Add Apps — is gone
        // at the owner's word, button and menu together; the Duo's folder carries no such button.
        // The callbacks stay on the panel's signature, simply uninvoked from here.
        // The title stands at the card's own left, the Duo's way (27.b.8.4.7): the
        // row spans the card's width, the name starts about 26 dp in from the
        // card's edge, left-aligned, and the rest between the name's foot and the
        // card's top is about 30 dp. Its size is the Duo's own (27.b.8.7.78): the
        // original's title ink measures 30.2 pt tall against Twin's 24.4 dp at
        // 28 sp — the same font's ink runs .87 of its size — so the field takes
        // 35 sp to stand the Duo's height.
        // The folder's edit mode lives only while the panel stands (27.b.8.12.47): closing the
        // folder leaves it, so there is no Done button to tap — the title is edited by tapping
        // the label itself, in or out of edit mode, and carries no pill or close button.
        var editingFolder by remember(folder.id) { mutableStateOf(false) }
        var menuApp by remember(folder.id) { mutableStateOf<String?>(null) }
        var menuAnchor by remember(folder.id) { mutableStateOf<android.graphics.Rect?>(null) }
        val folderEdit = editingFolder
        val haptic = LocalHapticFeedback.current
        Box(Modifier.width(folderW.dp).padding(bottom = TwinSpace.XL.dp)
            .onGloballyPositioned { headerHeightPx = it.size.height.toFloat() }
            .graphicsLayer {
                if (!pass) return@graphicsLayer
                val p = appear.value
                alpha = FolderOpening.contentAlpha(p, still)
                if (still || alpha == 0f || p >= 1f || panelBounds.width <= 0f || this.size.height <= 0f)
                    return@graphicsLayer

                // The header starts at the top of the column. Undo most of the
                // parent's transform about that same centre, on this layer alone.
                val share = tile?.let { (it.width() / panelBounds.width).coerceIn(0f, 1f) } ?: .2f
                val correction = FolderOpening.titleCorrection(p, growPathStart, share)
                val pivotY = panelBounds.height / 2f
                transformOrigin = TransformOrigin(.5f, pivotY / this.size.height)
                scaleX = 1f + (1f - share) * correction
                scaleY = scaleX
                if (tile != null) {
                    translationX = (panelBounds.center.x - tile.exactCenterX()) * correction
                    // From a high tile the card can pass behind the title.
                    // Preserve the gap below the header in column coordinates.
                    val limit = (pivotY - this.size.height).coerceAtLeast(0f) * (scaleY - 1f)
                    translationY = minOf((panelBounds.center.y - tile.exactCenterY()) * correction, limit)
                }
            }) {
            androidx.compose.foundation.text.BasicTextField(title, { title = it },
                Modifier.align(Alignment.CenterStart).padding(start = 26.dp)
                    .widthIn(max = 320.dp).testTag("folder-name"), singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = TwinFonts.Display, color = Color.White, fontSize = 35.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Start),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { if (title.isNotBlank()) onRename(title) }))
        }
        menuApp?.let { id -> apps[id]?.let { app ->
            val dismiss = { menuApp = null }
            AppContextMenu(app, onHome = true, hidden = false,
                onDismiss = dismiss, onMove = { dismiss(); editingFolder = true; haptic.perform(TwinHaptic.PickedUp) },
                onAddOrRemove = { dismiss(); onMoveOut(id, DropTarget.Remove) },
                onCreateFolder = {}, onWidgets = null, onToggleHidden = {}, onInfo = {}, onRename = {},
                anchor = menuAnchor, folderActions = {
                    if (editing) {
                        homeDestinations.forEach { index ->
                            val destinationPage = homeCellPage(index)
                            MenuRow(if (destinationPage == -1) stringResource(R.string.move_to_the_unfolded_only_page)
                                else stringResource(R.string.move_to_page_1_d, destinationPage + 1), Icons.Rounded.ArrowOutward,
                                tag = "folder-move-$id-page-$destinationPage") {
                                dismiss(); onMoveOut(id, DropTarget.Home(index))
                            }
                        }
                        dockVacancies.firstOrNull()?.let { index ->
                            MenuRow(stringResource(R.string.move_to_dock), Icons.Rounded.ArrowOutward) {
                                dismiss(); onMoveOut(id, DropTarget.Dock(index))
                            }
                        }
                        onSortAlphabetically?.let { sort ->
                            MenuRow(stringResource(R.string.sort_a_to_z), Icons.Rounded.SortByAlpha) { dismiss(); sort() }
                        }
                        onAddApps?.let { add ->
                            MenuRow(stringResource(R.string.add_apps), Icons.Rounded.Add) { dismiss(); add() }
                        }
                    }
                })
        } }
        // The folder's icons wiggle in its own edit mode, on Home's clock.
        ProvideFolderJiggle(folderEdit) { Box {
        val slots = remember(folder) { folder.slots() }
        var draggingAppId by remember(folder.id) { mutableStateOf<String?>(null) }
        var dragOffset by remember(folder.id) { mutableStateOf(Offset.Zero) }
        var previewCell by remember(folder.id) { mutableStateOf<Int?>(null) }
        var grabPoint by remember(folder.id) { mutableStateOf(Offset.Zero) }
        var cardBounds by remember(folder.id) { mutableStateOf(Rect.Zero) }
        val cells = remember(folder.id) { mutableMapOf<Int, FolderReorderCell>() }
        val latestOnReorder by rememberUpdatedState(onReorder)
        val latestCarryStart by rememberUpdatedState(onCarryStart)
        val latestCarryFinish by rememberUpdatedState(onCarryFinish)
        fun toHome(point: Offset) = point - drag.landing.rootInWindow + drag.rootOrigin
        Surface(Modifier.width(folderW.dp).height(folderH.dp)
            .onGloballyPositioned { cardBounds = it.boundsInWindow() }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .testTag("folder-panel-content")
            .then(if (folderLook.background == FolderBackground.CLEAR || plate != null) Modifier
                else Modifier.twinGlassTrim(panelShape, panel = true)),
            color = when (folderLook.background) {
                // A glass card's fill is laid by the boxes inside now (27.b.8.7.83): the
                // gradient frost, or the picture under its lighter veil — the Surface's own
                // colour stands only under the solid card, opaque as it was.
                FolderBackground.GLASS -> if (solidGlass) FolderBackdrop.card(solid = true) else Color.Transparent
                FolderBackground.SOLID -> TwinColors.SecondaryBackground
                FolderBackground.CLEAR -> Color.Transparent
            }, contentColor = Color.White, shape = panelShape,
            border = null) {
            // The card's inside is derived from the Duo's own folder measures (27.b.8.7.76, restruck
            // from the owner's Duo captures; the .4.7 strike stood near these and never exact):
            // the first icon's left edge stands 28 in from the card's edge, and its top 28.4 below
            // the card's top. Across: the side padding is struck so the icon, centred in its cell,
            // lands at the 28 — padding = 28 − (width − 56 − 3 icons) / 4 — and what the width
            // leaves between the margins and the three icons falls evenly into the two gaps.
            // Down (restruck 27.b.8.7.78): the top margin stands at the struck 28.4 and the bottom
            // margin takes the same, measured to the last row's label foot — a row stands at its
            // own struck height (the icon, the SNUG rest under it and the label's one line), and
            // the two gaps between the three rows split what the card's height
            // leaves between the margins and the rows. The .76 split stood each cell at a third
            // of the whole instead, so the label floated high in its zone and the foot margin read
            // 28.4 plus whatever the zone left under the label — visibly deeper than the top.
            // A card dragged wider than the Duo's, or a chosen column count, keeps the adaptive
            // grid it always had.
            val duoCells = folderLook.columns <= 0 && folderW <= 400f
            // 27.b.8.11.33: the unfolded window wears the cover's icon, as Home's grid does — a regular
            // window wider than tall takes the phone figure, the upright one keeping the inner.
            val folderIconDp = if (regular && config.screenWidthDp > config.screenHeightDp) DUO_PHONE_ICON_DP
                else if (regular) DUO_INNER_ICON_DP else DUO_PHONE_ICON_DP
            val gridPadH = (28f - (folderW - 56f - 3f * folderIconDp) / 4f).dp
            // The label's line is Home's own label line (27.b.8.7.79): the folder's names take the
            // same LabelSize measure as Home's tiles, so the row counts the line the way
            // HomeGeometry counts it — the struck line height, turned to dp.
            val folderLabelLine = with(LocalDensity.current) { (LocalLabelSize.current.lineSp * glanceFontFactor(fontScale)).sp.toDp().value }
            val folderRowHeight = (folderIconDp + TwinSpace.SNUG + folderLabelLine).dp
            val folderRowGap = ((folderH - 56.8f - 3f * (folderIconDp + TwinSpace.SNUG + folderLabelLine)) / 2f).dp
            if (plate != null) {
                Box(Modifier.fillMaxSize().folderPlate(plate) { appear.value })
            } else if (glass) {
                // No retries. Keep a painted card while capturing, on failure
                // and on devices without render effects.
                Box(Modifier.fillMaxSize().graphicsLayer {
                    alpha = panelRecipe.panelOpacity
                    renderEffect = panelBrightnessEffect(panelRecipe.panelBrightness)
                }.background(FolderBackdrop.cardBrush(solid = false, tintK = panelRecipe.panelTint)))
            }
            // The one cell, struck once for both arrangements below: a page of the pager and a
            // row of the scrolling grid draw the same child, the same drag struck on it. The
            // apps ride the panel's own grow since 27.b.8.10.11, at the owner's word: they
            // stood in the transformed column all along, but their own late fade — the
            // panel's content measure, struck in 27.b.8.7.71 — held them at nothing until
            // the panel had mostly grown, so they arrived at their full size where they
            // stood instead of growing out of the tile's own direction with it. The fade is
            // gone from the cells: an app is small where the panel is small and large
            // where it is large, on the one measure, and leaves the same way — no layer,
            // spring or backdrop record added for it, the cells drawn live under the
            // column's transform as they already were. The title above the card keeps its
            // own fade, as it stood.
            @Composable
            fun FolderCell(index: Int, appId: String?) {
                DisposableEffect(index) { onDispose { cells.remove(index) } }
                Box(Modifier.fillMaxWidth().then(if (duoCells || appId == null) Modifier.height(folderRowHeight) else Modifier)
                    .onGloballyPositioned { cells[index] = FolderReorderCell(it.boundsInWindow(), it) }) {
                    val app = apps[appId] ?: return@Box
                    var iconBounds by remember(app.id) { mutableStateOf(Rect.Zero) }
                    val isDragging = app.id == draggingAppId
                    val reduceMotion = LocalReduceMotion.current
                    val sourceIndex = slots.indexOf(draggingAppId)
                    val destinationIndex = previewCell?.takeIf { sourceIndex >= 0 && !isDragging }
                        ?.let { folderInsertionIndex(index, sourceIndex, it) } ?: index
                    // The grid stays at its saved positions. Use its unshifted cells as the
                    // hit targets and translate only the icons when the insertion cell changes.
                    val shift = if (destinationIndex == index) Offset.Zero else {
                        val sourceCell = cells[index]?.coordinates
                        val destinationCell = cells[destinationIndex]?.coordinates
                        if (sourceCell?.isAttached == true && destinationCell?.isAttached == true)
                            sourceCell.localPositionOf(destinationCell, Offset.Zero)
                        else Offset.Zero
                    }
                    val previewOffset by key(app.id) {
                        animateOffsetAsState(shift, if (reduceMotion) snap() else TwinMotion.spring(TwinMotion.Snap),
                            label = "folder reorder")
                    }
                    var cellCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    val gesture = if (!folderEdit || !editing) Modifier else Modifier
                        .onGloballyPositioned { cellCoordinates = it }
                        .pointerInput(app.id, folder.id) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (draggingAppId != null || drag.active) return@awaitEachGesture
                                val coordinates = cellCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                                val icon = iconBounds.takeUnless { it.isEmpty } ?: return@awaitEachGesture
                                val held = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
                                val initial = coordinates.localToWindow(down.position)
                                draggingAppId = app.id
                                grabPoint = down.position
                                haptic.perform(TwinHaptic.PickedUp)
                                var cancelled = true
                                try {
                                    var change = held
                                    while (true) {
                                        val windowPoint = coordinates.localToWindow(change.position)
                                        if (!carrying) {
                                            val carry = latestCarryStart
                                            if (carry != null && !cardBounds.isEmpty && !cardBounds.contains(windowPoint)) {
                                                val iconAtPickup = Rect(toHome(icon.topLeft), icon.size)
                                                drag.source = DragRegion(DropTarget.Library(app.id), iconAtPickup, app.id, page, folderId = folder.id)
                                                drag.origin = toHome(initial)
                                                drag.originPage = page
                                                drag.moved = true
                                                drag.landing.begin(scope, iconAtPickup.translate(-drag.rootOrigin),
                                                    drag.origin - drag.rootOrigin, reduceMotion)
                                                previewCell = null
                                                carrying = true
                                                carry()
                                            } else {
                                                dragOffset = change.position - down.position
                                                previewCell = cells.entries.firstOrNull { (target, cell) ->
                                                    target != index && cell.bounds.contains(windowPoint)
                                                }?.key
                                            }
                                        }
                                        if (carrying) {
                                            drag.pointer = toHome(windowPoint)
                                            drag.track(change.uptimeMillis, drag.pointer)
                                        }
                                        change.consume()
                                        if (!change.pressed) {
                                            cancelled = false
                                            if (!carrying) previewCell?.let { target ->
                                                latestOnReorder(app.id, target)
                                                haptic.perform(TwinHaptic.Commit)
                                            }
                                            break
                                        }
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val next = event.changes.firstOrNull { it.id == down.id }
                                        if (dragEnding(next, event.changes.any { it.id != down.id && it.pressed }) == true) break
                                        change = next ?: break
                                    }
                                } finally {
                                    draggingAppId = null
                                    dragOffset = Offset.Zero
                                    previewCell = null
                                    if (carrying) {
                                        carrying = false
                                        latestCarryFinish(cancelled)
                                    }
                                }
                            }
                        }
                    FolderChild(app, onLaunch, folderIconDp,
                        launchBounds = { iconBounds.takeUnless { it.isEmpty }?.toAndroidBounds() },
                        onIconBounds = { if (draggingAppId != app.id) iconBounds = it },
                        onMenu = if (isDragging) null else {
                            {
                                val windowOffset = cellCoordinates?.takeIf { it.isAttached }?.let { it.positionOnScreen() - it.localToWindow(Offset.Zero) }
                                    ?: Offset.Zero
                                menuAnchor = iconBounds.translate(windowOffset).toAndroidBounds()
                                menuApp = app.id
                            }
                        },
                        editing = folderEdit, onRemove = { onMoveOut(app.id, DropTarget.Remove) },
                        lifted = menuApp == app.id,
                        reorderModifier = gesture.onGloballyPositioned { if (!folderEdit || !editing) cellCoordinates = it }
                            .graphicsLayer {
                                if (isDragging) {
                                    translationX = dragOffset.x; translationY = dragOffset.y
                                    val scale = if (reduceMotion) 1f else PressFeedback.LIFT
                                    scaleX = scale; scaleY = scale
                                    transformOrigin = TransformOrigin(grabPoint.x / this.size.width.coerceAtLeast(1f),
                                        grabPoint.y / this.size.height.coerceAtLeast(1f))
                                    alpha = if (carrying) 0f else 1f
                                } else {
                                    translationX = previewOffset.x
                                    translationY = previewOffset.y
                                }
                            }.zIndex(if (isDragging) 1f else 0f))
                }
            }
            if (duoCells) {
                // Pages, the iPhone's way (27.b.8.7.80, the owner's word): past nine the folder
                // turns sideways — pages of the same derived 3 × 3, the margins and the rows
                // struck above and none of them moved, sliding inside the card where the grid
                // scrolled down. The dots standing in the foot margin's own zone, centred in
                // it, tell the page when there is more than one. A picked-up app stills the
                // turning, so a reorder or a carry is never raced by a page sliding away
                // under the finger.
                val pages = remember(slots) { slots.chunked(9) }
                val pagerState = rememberPagerState(pageCount = { pages.size })
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(pagerState, Modifier.fillMaxSize(),
                        userScrollEnabled = draggingAppId == null) { pageIndex ->
                        Column(Modifier.fillMaxSize().padding(start = gridPadH, end = gridPadH, top = 28.4.dp, bottom = 28.4.dp)) {
                            for (row in 0 until 3) {
                                if (row > 0) Spacer(Modifier.height(folderRowGap))
                                Row(Modifier.fillMaxWidth().height(folderRowHeight)) {
                                    for (col in 0 until 3) {
                                        Box(Modifier.weight(1f).fillMaxHeight()) {
                                            val local = row * 3 + col
                                            FolderCell(pageIndex * 9 + local, pages[pageIndex].getOrNull(local))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (pages.size > 1 || folderEdit) {
                        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 11.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(pages.size) { index ->
                                Box(Modifier.size(6.dp).clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (index == pagerState.currentPage) .9f else .35f)))
                            }
                        }
                    }
                }
            } else {
                // A card sized by hand, or a chosen column count, keeps the scrolling grid it
                // always had — the derived 3 × 3, and its pages, belong to the Duo's own card
                // measure alone.
                Column(Modifier.padding(start = 15.dp, end = 15.dp, top = 23.dp, bottom = 15.dp)) {
                    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                    LazyVerticalGrid(if (folderLook.columns > 0) FolderColumns(folderLook.columns) else GridCells.Adaptive(84.dp), Modifier.fillMaxWidth().weight(1f).edgeFade(gridState), state = gridState,
                        contentPadding = PaddingValues(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(TwinSpace.SMALL.dp),
                        verticalArrangement = Arrangement.spacedBy(TwinSpace.COMPACT.dp)) {
                        items(slots.size) { index -> FolderCell(index, slots[index]) }
                    }
                }
                if (folderEdit) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 11.dp).size(6.dp)
                    .background(Color.White.copy(alpha = .9f), CircleShape))
            }
        }
        // No resize handle any more (27.b.8.7.78): the corner arrow and its drag are gone at the
        // owner's word — the Duo's folder is the measure it is. A size already struck by hand is
        // still honoured where the card's measures are struck above; nothing here sets a new one,
        // and the onSize callback stands uninvoked on the panel's signature.
        } }
        }
        }
    }
}

private data class FolderReorderCell(val bounds: Rect, val coordinates: LayoutCoordinates)

/** The chosen number of columns, but never cells too narrow for an icon and its name (small cover screens). */
private data class FolderColumns(val columns: Int) : GridCells {
    override fun androidx.compose.ui.unit.Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val count = columns.coerceAtMost(((availableSize + spacing) / (76.dp.roundToPx() + spacing)).coerceAtLeast(1))
        val cells = availableSize - spacing * (count - 1)
        return List(count) { cells / count + if (it < cells % count) 1 else 0 }
    }
}

@Composable
private fun FolderChild(
    app: AppEntry,
    onLaunch: (AppEntry, android.graphics.Rect?) -> Unit,
    /** The folder's icons are Home's icons (27.b.8.7.46): the screen's Duo measure, passed in
     *  from the panel — the folder keeps no icon size of its own. */
    iconSize: Float,
    /** Where this child stands for a launch (27.b.8.7.70), in the frame launchApp reads: the
     *  panel keeps the bounds record, so the child asks for its own at the tap. Until this
     *  build the tap launched with null, and nothing could open out of the tile. */
    launchBounds: () -> android.graphics.Rect?,
    onIconBounds: (Rect) -> Unit,
    onMenu: (() -> Unit)?,
    editing: Boolean,
    onRemove: () -> Unit,
    /** True while this child's own menu is open (the panel's local menuApp state):
     * the child goes back to its own size, like a Home tile. It must come from menuApp, not from
     * LocalOpenMenuId — that one carries the HOME menu's app (overlays.menu),
     * which the folder menu never sets, so reading it here never returns it to normal. */
    lifted: Boolean = false,
    reorderModifier: Modifier = Modifier,
) {
    // No "..." button on the child any more (27.b.8.7.78): the button and its menu — move to a
    // page, move to the dock, remove — are gone at the owner's word, as the Duo's folder apps
    // carry none. Carrying an app out over the card's edge still moves it, on the panel's drag.
    // And no Surface: a Material3 Surface clips its content to its shape, and the cell's rounded
    // clip was shearing the notification badge where it hangs past the icon's corner — the top
    // of the pill cut flat at the cell's top edge, its upper side bitten by the corner's arc
    // (the owner's captures, 27.b.8.7.78). The surface carried nothing but the white content
    // colour, which the provider below keeps.
    // The child answers a finger the way a Home tile does (27.b.8.12.47): held, it grows and
    // greys while the long press is recognised and returns to its own size when its menu opens
    // (lifted); a tap dips while the app starts. It used to take the default ripple — a grey
    // box over the cell — and pressFeedback never saw the press, so nothing grew. In edit mode
    // the panel's drag owns the finger and lifts the icon itself, so the press does not grow it.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val touch = remember(app.id) { IconTouch() }
    var launching by remember { mutableStateOf(false) }
    LaunchedEffect(launching) { if (launching) { kotlinx.coroutines.delay(PressFeedback.HOLD_MS); launching = false } }
    CompositionLocalProvider(LocalContentColor provides Color.White) {
    Box(reorderModifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.BoxWithConstraints {
            val badgePlacement = FolderBadge.placement(maxWidth.value, iconSize)
            Column(Modifier.fillMaxWidth().testTag("folder-child-${app.id}").iconTouch(touch).combinedClickable(
                interactionSource = interaction, indication = null,
                onClick = { if (!editing) { launching = true; onLaunch(app, launchBounds()) } },
                onLongClick = onMenu)
                .padding(horizontal = TwinSpace.SNUG.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // The child goes back to its own size while its menu is open, like a Home tile (no lift, no shadow):
                // without this the menu opened next to a flat icon once the Dialog's lifted copy was removed.
                // Bounds are read outside the wiggle layer, as on Home, so jiggling doesn't report a new position every frame.
                Box(Modifier.size(iconSize.dp).onGloballyPositioned { onIconBounds(it.boundsInWindow()) }
                    .jiggle(app.id)) {
                    AppIcon(app, null, Modifier.fillMaxSize()
                        .pressFeedback(pressed && !editing, lifted, touch = if (editing) null else touch, launching = launching, cornerShape = TileIconShape, kind = PressFeedback.Kind.APP),
                        shape = TileIconShape, badgePlacement = badgePlacement, dotBadges = false)
                    if (editing) JiggleRemoveButton(stringResource(R.string.remove_from_home_2, app.label), onRemove = onRemove)
                }
                // The label takes Home's own label measure (27.b.8.7.79): the same LabelSize size
                // and line as a Home tile's name, struck the way HomeTiles strikes it — and the
                // panel's row derivation counts this very line, so the last row's foot lands
                // where it is struck. Home's label shadow came with it in 27.b.8.7.80, but its
                // thirty-wide blur merges behind a long name into a grey band on the panel's
                // flat frost (the owner's reading, 27.b.8.7.87), so the folder's names take
                // the tighter folder shadow instead (27.b.8.7.88) — the same colour, hugging
                // the glyphs. Home's own names keep the wide shadow as they stood.
                val labelFactor = glanceFontFactor(LocalDensity.current.fontScale)
                Text(app.label, Modifier.padding(top = TwinSpace.SNUG.dp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                    fontSize = (LocalLabelSize.current.sp * labelFactor).sp,
                    lineHeight = (LocalLabelSize.current.lineSp * labelFactor).sp,
                    style = androidx.compose.ui.text.TextStyle(fontFamily = TwinFonts.Text, shadow = LocalHomeInk.current.folderLabelShadow))
                if (app.isWork || !app.available) Text(if (app.available) profileName(app) else stringResource(R.string.text_1_s_unavailable, profileName(app)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
    }
}

/**
 * An app's badge inside an open folder (#362). The app's "..." button used to own the cell's top-right
 * square, so the badge stood at the top start with a limit struck to stop short of the button; the button
 * is gone (27.b.8.7.78), and the badge takes the top end now (27.b.8.7.80), with the cell's own edge as
 * its limit on both sides.
 */
internal object FolderBadge {
    /**
     * The top end corner (27.b.8.7.80, the owner's word): top-right, mirroring to top-left in
     * right-to-left languages (Alignment and offset both follow the layout direction) — the corner
     * Home's own tiles and the folder's tile itself stand their badges at. It stood at the top start
     * by McCal's pick (12 Oct) while the "..." button owned the top end.
     */
    val CORNER = BadgeCorner.TOP_END

    /** How far right, in dp from the icon's left edge, a badge may reach in a cell [cellWidth] dp wide (icon centered):
     *  the icon's own right edge plus the room before the cell's edge — the mirror of [startLimit].
     *  The icon measure is the caller's — the folder's icons are Home's icons (the Duo constants), so the
     *  badge's limits are struck from the same measure the icon is drawn at, never a size of the badge's own. */
    fun endLimit(cellWidth: Float, icon: Float) = icon + (cellWidth - icon) / 2f

    /** How far left, in dp past the icon's left edge, a badge may hang in a cell [cellWidth] dp wide: the room before the cell's edge. */
    fun startLimit(cellWidth: Float, icon: Float) = (cellWidth - icon) / 2f

    /** The badge's placement for a cell [cellWidth] dp wide, its icon [icon] dp wide. */
    fun placement(cellWidth: Float, icon: Float, corner: BadgeCorner = CORNER) = BadgePlacement(corner, endLimit(cellWidth, icon), startLimit(cellWidth, icon))
}

/** Cubic Hermite segment. Slopes are in units of the whole animation, shared across joins. */
private fun closeSegment(t: Float, start: Float, end: Float, from: Float, to: Float,
    startSlope: Float, endSlope: Float): Float {
    val span = end - start
    val u = (t - start) / span
    return from + (to - from) * u * u * (3f - 2f * u) +
        span * u * (1f - u) * ((1f - u) * startSlope - u * endSlope)
}

// At the default 218 ms, 90% → 50% still takes 65 ms. Moving the single speed
// peak to 45% of the duration gives 50% → 10% 76 ms and leaves no pause at the tile.
private val folderCloseEasing = Easing { t ->
    when {
        t < .15f -> closeSegment(t, 0f, .15f, 0f, .1f, 0f, 1.08f)
        t < .45f -> closeSegment(t, .15f, .45f, .1f, .5f, 1.08f, 1.5f)
        t < .80f -> closeSegment(t, .45f, .80f, .5f, .9f, 1.5f, .9f)
        else -> closeSegment(t, .80f, 1f, .9f, 1f, .9f, 0f)
    }
}

/** Keep the peak speed and shorten a partial close for the distance left after a swipe. */
internal fun folderCloseSpec(speed: Float, remaining: Float): TweenSpec<Float> {
    val stiffness = TwinMotion.Firm.second * speed * MotionSpeed.current.factor
    val duration = 1500 * E * sqrt(remaining.coerceIn(0f, 1f) / stiffness)
    return tween(durationMillis = duration.roundToInt(), easing = folderCloseEasing)
}

/**
 * Keep the spring through halfway and its original duration. Map .85 to .90
 * (about 36 ms earlier at default speed), spending that time easing into the
 * spring cutoff. The two cubics meet at slope 1.25 and end at rest.
 */
internal class FolderOpenSpec(speed: Float) : FloatAnimationSpec {
    private val motion = TwinMotion.spring<Float>(1f to 400f * speed, visibilityThreshold = .01f)
    private val base = FloatSpringSpec(motion.dampingRatio, motion.stiffness, checkNotNull(motion.visibilityThreshold))

    override fun getDurationNanos(initialValue: Float, targetValue: Float, initialVelocity: Float) =
        base.getDurationNanos(initialValue, targetValue, initialVelocity)

    private fun cubic(t: Float) = t * t * (1.25f - .25f * t)
    private fun slope(t: Float) = t * (2.5f - .75f * t)

    override fun getValueFromNanos(playTimeNanos: Long, initialValue: Float, targetValue: Float, initialVelocity: Float): Float {
        val p = base.getValueFromNanos(playTimeNanos, initialValue, targetValue, initialVelocity)
        return when {
            p <= .5f -> p
            p < .85f -> p + .05f * cubic((p - .5f) / .35f)
            else -> 1f - .1f * cubic(((.99f - p) / .14f).coerceAtLeast(0f))
        }
    }

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: Float, targetValue: Float, initialVelocity: Float): Float {
        val v = base.getVelocityFromNanos(playTimeNanos, initialValue, targetValue, initialVelocity)
        val p = base.getValueFromNanos(playTimeNanos, initialValue, targetValue, initialVelocity)
        return when {
            p <= .5f -> v
            p < .85f -> v * (1f + .05f / .35f * slope((p - .5f) / .35f))
            else -> v * (.1f / .14f) * slope(((.99f - p) / .14f).coerceAtLeast(0f))
        }
    }
}

/** Home needs only the first fifth of the panel's motion, in either direction. */
internal object FolderOpening {
    const val HANDOVER = .2f
    var id by mutableStateOf<String?>(null)
        private set
    private var handover by mutableStateOf<State<Float>?>(null)
    val progress: Float get() = handover?.value ?: 0f

    // Read the animation directly on the same frame as the panel. Once the tile
    // is hidden, changes to panel scale no longer invalidate Home's layers.
    fun register(folderId: String, appear: State<Float>): () -> Unit {
        val source = derivedStateOf(structuralEqualityPolicy()) { appear.value.coerceIn(0f, HANDOVER) }
        id = folderId
        handover = source
        return {
            if (handover === source) {
                handover = null
                id = null
            }
        }
    }

    /**
     * Home's current page and whether its workspace stands expanded, published by the screen that
     * owns the pager for as long as it stands (27.b.8.10.0): the panel stands in the activity's
     * stack now, outside that screen, and reads the page it was opened from — the carry's origin
     * page — and the cover page's place in its destinations from here, the way it read the tile's
     * bounds from [IconBounds] all along.
     */
    var page by mutableIntStateOf(0)
    var expanded by mutableStateOf(false)

    /** Home's shown row count on the screen the panel stands over, published with [page]: the
     *  panel's pull-out destinations are struck against the rows the screen it left shows. */
    var homeRows by mutableIntStateOf(0)

    /**
     * The Home screen's own drag finish, registered by the screen that owns the pager while it
     * stands: a carry out of the panel hands its drop back through this, since the panel no
     * longer stands inside the screen that finishes drags. Null while no Home screen stands —
     * a carry cannot be in flight then either.
     */
    var carryFinish: ((cancelled: Boolean) -> Unit)? = null

    /** How visible the folder's tile on Home is while [folderId] opens: it hands over to the panel. */
    fun tileAlpha(folderId: String, openId: String?, progress: Float) =
        if (folderId != openId) 1f else 1f - panelAlpha(progress)

    // Narrow the time both grids are strong. Keep a linear component so even
    // the first tick is visible, with the tile reading the exact complement.
    fun panelAlpha(progress: Float): Float {
        val t = (progress / HANDOVER).coerceIn(0f, 1f)
        return t * (.25f + .75f * t * (3f - 2f * t))
    }

    /** Fade the baked glass and rim together on the same path in either direction. */
    fun plateAlpha(progress: Float): Float {
        val t = ((progress - .5f) / .4f).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** The title settles late and disappears early on the reverse path. Keep the still fade in place. */
    fun contentAlpha(progress: Float, still: Boolean = false): Float {
        if (still) return ((progress - .35f) / .5f).coerceIn(0f, 1f)
        val t = ((progress - .60f) / .35f).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    fun growProgress(progress: Float, pathStart: Float) = pathStart + (1f - pathStart) * progress

    fun growScale(progress: Float, tileShare: Float) = tileShare + (1f - tileShare) * progress

    /** Cancel 85% of the remaining travel in the parent's scaled coordinate space. */
    fun titleCorrection(progress: Float, pathStart: Float, tileShare: Float): Float {
        val remaining = (1f - pathStart) * (1f - progress.coerceIn(0f, 1f))
        val scale = 1f - (1f - tileShare) * remaining
        return .85f * remaining / scale.coerceAtLeast(.6f)
    }

    /**
     * Home's scale while a folder is open: it stands still (27.b.8.7.71). The step back it used to take — six
     * percent — shrank Home's recorded picture with it, and that picture is the one the folder's blur is struck
     * from (FolderBlur), so a rim stood at every edge of the screen that neither the blur nor Twin's own
     * wallpaper reached, its boundary plain against the dimmed, blurred field inside it. The Duo's folder
     * backdrop runs blurred and dimmed to the very edge of the screen; with Home standing still, Twin's does too.
     */
    fun homeScale(progress: Float) = 1f
}

/**
 * How far a folder card may be pushed toward its half of the screen: the room left on each side after a 16 dp margin, so the
 * card never leaves the screen (a 640 dp card does not fit in a 375 dp half). A card wider than the screen minus margins stays centered.
 */
internal fun folderDisplacementDp(wantedDp: Float, screenWidthDp: Float, folderWidthDp: Float, marginDp: Float = 16f): Float {
    val slack = ((screenWidthDp - folderWidthDp) / 2f - marginDp).coerceAtLeast(0f)
    return wantedDp.coerceIn(-slack, slack)
}

package org.nextgen.launcher.ui

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.view.drawToBitmap
import androidx.core.widget.TextViewCompat
import kotlin.math.abs
import kotlin.math.hypot
import org.nextgen.launcher.R
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.gestures.GestureRecognizer
import org.nextgen.launcher.features.themes.ThemeTokens
import org.nextgen.launcher.features.workspace.DragAction
import org.nextgen.launcher.features.workspace.DragAndDropCoordinator
import org.nextgen.launcher.features.workspace.LayoutState

/**
 * Root view. Owns every touch that is more than a plain tap: home-screen gestures, and the
 * long press that opens a menu and turns into a drag when the finger keeps moving.
 */
class DragLayer(
    context: Context,
    private val workspace: WorkspaceView,
    private val dock: DockView,
    private val favourites: FavouritesView,
    private val gestures: GestureRecognizer,
    private val host: Host
) : FrameLayout(context) {

    interface Host {
        val layoutState: LayoutState
        val dockCapacity: Int
        val theme: ThemeTokens

        /** True while [FavouritesView] replaces the pages and the dock. */
        val isListHome: Boolean

        /** False while an overlay covers the home screen. */
        val isHomeExposed: Boolean

        /** The dragged item left its place; overlays should close and the home screen show. */
        fun onDragStarted(item: WorkspaceItem)
        fun onDrop(item: WorkspaceItem, action: DragAction)
        fun onDropRejected()
        fun onRemove(item: WorkspaceItem)
        fun onDragEnded()

        /** Asked when the pointer rests at the right edge of the last page. */
        fun requestExtraPage(): Boolean
    }

    private class Pending(val item: WorkspaceItem?, val visual: View, val isNew: Boolean, val x: Float, val y: Float)
    private class Drag(val item: WorkspaceItem, val isNew: Boolean, val view: ImageView, val grabX: Float, val grabY: Float) {
        var action: DragAction = DragAction.Invalid
        var overRemove = false
        var edge = 0
    }

    val menu = ActionMenuView(context)
    private val removeTarget = context.text(15f, bold = true).apply {
        gravity = Gravity.CENTER
        compoundDrawablePadding = dp(8)
        setPadding(dp(38), 0, dp(38), 0)
        visibility = INVISIBLE // always laid out, so its position is known when a drag starts
    }

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var touchX = 0f
    private var touchY = 0f
    private var downX = 0f
    private var downY = 0f
    private var isTouching = false
    private var observeGestures = false
    private var startedOnEmptySpace = false
    private var pending: Pending? = null
    private var drag: Drag? = null

    /** The item under the finger when the current or latest touch began. */
    var touchedItem: WorkspaceItem? = null
        private set

    val isDragging: Boolean get() = drag != null

    private val flipPage = Runnable {
        val d = drag ?: return@Runnable
        val target = workspace.currentPage + d.edge
        if (target >= workspace.pageCount && !host.requestExtraPage()) return@Runnable
        if (target in 0 until workspace.pageCount) {
            workspace.snapToPage(target)
            updateDrag()
        }
        scheduleFlip()
    }

    /** Adds the layers that must sit above everything else. Call after adding the other children. */
    fun addTopLayers() {
        addView(removeTarget, LayoutParams(dp(180), dp(48), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        addView(menu, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun applyInsets(left: Int, top: Int, right: Int, bottom: Int) {
        (removeTarget.layoutParams as LayoutParams).topMargin = top + dp(8)
        menu.setSafeArea(left, top, right, bottom)
    }

    /**
     * Opens a menu for a long-pressed view. If a finger is down and [item] is given, moving it starts a drag.
     * @param isNew true when the item comes from the drawer and is not on the home screen yet.
     */
    fun showMenu(anchor: Rect, entries: List<MenuEntry>, item: WorkspaceItem? = null, visual: View = this, isNew: Boolean = false) {
        gestures.cancel()
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        menu.show(anchor, entries, host.theme)
        if (isTouching) {
            pending = Pending(item, visual, isNew, touchX, touchY)
            // The pressed view must not also receive the rest of this gesture.
            val now = SystemClock.uptimeMillis()
            val cancel = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, touchX, touchY, 0)
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        touchX = ev.x
        touchY = ev.y
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isTouching = true
                onDown(ev)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> isTouching = false
        }
        if (drag != null) {
            continueDrag(ev)
            return true
        }
        if (pending != null) {
            continueLongPress(ev)
            return true
        }
        if (observeGestures) gestures.onTouchEvent(ev, startedOnEmptySpace)
        return super.dispatchTouchEvent(ev)
    }

    private fun onDown(ev: MotionEvent) {
        downX = ev.x
        downY = ev.y
        pending = null
        val overDock = ev.x >= dock.left && ev.x < dock.right && ev.y >= dock.top && ev.y < dock.bottom
        val isList = host.isListHome
        val area: View = if (isList) favourites else workspace
        val itemView = when {
            isList -> favourites.itemViewAt(ev.x - favourites.left, ev.y - favourites.top)
            overDock -> dock.itemViewAt(ev.x - dock.left, ev.y - dock.top)
            else -> workspace.itemViewAt(ev.x - workspace.left, ev.y - workspace.top)
        }
        touchedItem = itemView?.getTag(R.id.home_item) as? WorkspaceItem
        startedOnEmptySpace = itemView == null && (isList || !overDock) &&
            ev.x >= area.left && ev.x < area.right && ev.y >= area.top && ev.y < area.bottom
        // Lists inside widgets keep their own vertical scrolling.
        val scrollsItself = touchedItem is WorkspaceItem.Widget && itemView != null && canScroll(itemView)
        observeGestures = host.isHomeExposed && !menu.isShowing && !scrollsItself
    }

    private fun canScroll(view: View): Boolean = view.canScrollVertically(1) || view.canScrollVertically(-1) ||
        (view is ViewGroup && (0 until view.childCount).any { canScroll(view.getChildAt(it)) })

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        // A child (page swipe, widget) claimed the gesture, so it is not one of ours.
        if (disallowIntercept && observeGestures) {
            observeGestures = false
            gestures.cancel()
        }
        super.requestDisallowInterceptTouchEvent(disallowIntercept)
    }

    /** Takes vertical swipes and two-finger gestures away from icons so they do not also open an app. */
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!observeGestures) return false
        if (ev.pointerCount >= 2) return true
        val dx = abs(ev.x - downX)
        val dy = abs(ev.y - downY)
        return ev.actionMasked == MotionEvent.ACTION_MOVE && dy > touchSlop * 1.5f && dy > dx * 1.2f
    }

    override fun onTouchEvent(event: MotionEvent): Boolean = true

    private fun continueLongPress(ev: MotionEvent) {
        val p = pending ?: return
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE ->
                if (p.item != null && hypot(ev.x - p.x, ev.y - p.y) > touchSlop) {
                    pending = null
                    menu.dismiss()
                    startDrag(p, p.item)
                }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pending = null
        }
    }

    private fun startDrag(p: Pending, item: WorkspaceItem) {
        val bounds = p.visual.boundsIn(this)
        val view = ImageView(context).apply {
            setImageBitmap(p.visual.drawToBitmap())
            alpha = 0.9f
            scaleX = 1.08f
            scaleY = 1.08f
            elevation = dp(12).toFloat()
        }
        addView(view, LayoutParams(bounds.width(), bounds.height()))
        val inside = bounds.contains(p.x.toInt(), p.y.toInt())
        drag = Drag(
            item, p.isNew, view,
            grabX = if (inside) p.x - bounds.left else bounds.width() / 2f,
            grabY = if (inside) p.y - bounds.top else bounds.height() / 2f
        )
        removeTarget.text = if (p.isNew) "Cancel" else "Remove"
        removeTarget.setCompoundDrawablesRelativeWithIntrinsicBounds(if (p.isNew) R.drawable.ic_close else R.drawable.ic_delete, 0, 0, 0)
        removeTarget.visibility = VISIBLE
        host.onDragStarted(item)
        updateDrag()
    }

    private fun continueDrag(ev: MotionEvent) {
        val d = drag ?: return
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> updateDrag()
            MotionEvent.ACTION_UP -> {
                updateDrag()
                finishDrag()
                when {
                    d.overRemove -> if (!d.isNew) host.onRemove(d.item)
                    d.action == DragAction.Invalid -> host.onDropRejected()
                    else -> host.onDrop(d.item, d.action)
                }
                host.onDragEnded()
            }
            MotionEvent.ACTION_CANCEL -> cancelDrag()
        }
    }

    fun cancelDrag() {
        if (drag == null) return
        finishDrag()
        host.onDragEnded()
    }

    private fun finishDrag() {
        removeCallbacks(flipPage)
        drag?.let { removeView(it.view) }
        drag = null
        removeTarget.visibility = INVISIBLE
        workspace.showHighlight(null)
        dock.showHighlight(null)
        favourites.showHighlight(null)
    }

    private fun updateDrag() {
        val d = drag ?: return
        d.view.translationX = touchX - d.grabX
        d.view.translationY = touchY - d.grabY
        val lp = d.view.layoutParams
        val centreX = touchX - d.grabX + lp.width / 2f
        val centreY = touchY - d.grabY + lp.height / 2f
        val theme = host.theme
        val state = host.layoutState

        d.overRemove = touchY < removeTarget.bottom + dp(8)
        val row: DropRow = if (host.isListHome) favourites else dock
        val rowView = row as View
        val overDock = !d.overRemove && (host.isListHome || dock.visibility == VISIBLE && centreY >= dock.top)
        var highlight: ItemPosition? = null
        d.action = when {
            d.overRemove -> DragAction.Invalid
            overDock -> DragAndDropCoordinator.resolveDockDrop(
                d.item, row.slotAt(centreX - rowView.left, centreY - rowView.top), state.dock, host.dockCapacity
            )
            else -> {
                val page = workspace.currentPageView.coordinator()
                val p = d.item.position
                val (x, y) = page.pointToCell(centreX - workspace.left, centreY - workspace.top, p.spanX, p.spanY)
                highlight = ItemPosition(workspace.currentPage, x, y, p.spanX, p.spanY)
                page.resolveDropAction(d.item, workspace.currentPage, x, y, state.items)
            }
        }
        val valid = d.action != DragAction.Invalid
        workspace.showHighlight(highlight, (if (valid) theme.primary else Color.RED).withAlpha(0x55))
        row.showHighlight(if (overDock) (if (valid) theme.primary else Color.RED).withAlpha(0x55) else null)
        removeTarget.background = rounded(if (d.overRemove) 0xFFD93A3A.toInt() else theme.surface, dp(24), theme.cardBorder)
        val removeColor = if (d.overRemove) Color.WHITE else theme.textPrimary
        removeTarget.setTextColor(removeColor)
        TextViewCompat.setCompoundDrawableTintList(removeTarget, ColorStateList.valueOf(removeColor))

        val edgeWidth = dp(28)
        val edge = when {
            overDock || d.overRemove -> 0
            touchX < edgeWidth -> -1
            touchX > width - edgeWidth -> 1
            else -> 0
        }
        if (edge != d.edge) {
            d.edge = edge
            scheduleFlip()
        }
    }

    private fun scheduleFlip() {
        removeCallbacks(flipPage)
        if (drag?.edge != 0) postDelayed(flipPage, 550)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(flipPage)
        super.onDetachedFromWindow()
    }
}

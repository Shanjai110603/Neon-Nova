package org.nextgen.launcher.ui

import android.content.Context
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.OverScroller
import kotlin.math.abs
import org.nextgen.launcher.core.model.ItemPosition
import org.nextgen.launcher.features.workspace.LayoutState
import org.nextgen.launcher.features.workspace.PageEffect

/**
 * Horizontally paged home screen.
 */
class WorkspaceView(context: Context) : ViewGroup(context) {

    private val scroller = OverScroller(context)
    private val config = ViewConfiguration.get(context)
    private var velocity: VelocityTracker? = null
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var isPaging = false

    private var columns = 0
    private var rows = 0
    private var marginDp = 0

    /** The last page is followed by the first one. */
    private var isEndless = false

    var currentPage = 0
        private set
    val pageCount: Int get() = childCount
    var reducedMotion = false
    private var effect = PageEffect.SLIDE

    var onPageChanged: () -> Unit = {}
    var onEmptySpaceLongClick: () -> Unit = {}

    val currentPageView: WorkspacePageView get() = getChildAt(currentPage) as WorkspacePageView

    fun bind(layout: LayoutState, content: HomeContent, views: HomeItemViews, extraPage: Boolean) {
        if (columns != content.ui.columns || rows != content.ui.rows || marginDp != content.ui.settings.pageMarginDp) {
            marginDp = content.ui.settings.pageMarginDp
            columns = content.ui.columns
            rows = content.ui.rows
            removeAllViews()
        }
        reducedMotion = content.ui.reducedMotion
        effect = if (reducedMotion) PageEffect.SLIDE else PageEffect.of(content.ui.settings.pageEffect)
        isEndless = content.ui.settings.infinitePages && !extraPage
        val wanted = layout.pageCount + if (extraPage) 1 else 0
        while (childCount > wanted) removeViewAt(childCount - 1)
        while (childCount < wanted) addView(newPage())
        val byPage = layout.items.groupBy { it.position.pageIndex }
        for (i in 0 until childCount) (getChildAt(i) as WorkspacePageView).bind(byPage[i].orEmpty(), content, views)
        if (currentPage >= childCount) snapToPage(childCount - 1, animate = false)
        posePages()
        updateAccessibility()
        onPageChanged()
    }

    private fun newPage() = WorkspacePageView(context, columns, rows, marginDp).apply {
        setOnLongClickListener {
            onEmptySpaceLongClick()
            true
        }
    }

    fun snapToPage(page: Int, animate: Boolean = true) {
        val wraps = isEndless && childCount > 1 && animate
        // One step past either end is shown there and becomes the page at the other end once settled.
        val place = if (wraps) page.coerceIn(-1, childCount) else page.coerceIn(0, (childCount - 1).coerceAtLeast(0))
        currentPage = if (childCount == 0) 0 else place.mod(childCount)
        val target = place * width
        scroller.forceFinished(true)
        if (animate && !reducedMotion && width > 0) {
            scroller.startScroll(scrollX, 0, target - scrollX, 0, 280)
            postInvalidateOnAnimation()
        } else {
            scrollTo(currentPage * width, 0)
        }
        updateAccessibility()
        onPageChanged()
    }

    private fun posePages() {
        if (width == 0) return
        for (i in 0 until childCount) {
            val page = getChildAt(i)
            val direct = (i * width - scrollX) / width.toFloat()
            val offset = when {
                !isEndless || childCount < 2 -> direct
                direct > childCount / 2f -> direct - childCount
                direct < -childCount / 2f -> direct + childCount
                else -> direct
            }
            val pose = effect.pose(offset)
            page.alpha = pose.alpha
            page.scaleX = pose.scale
            page.scaleY = pose.scale
            page.translationX = (pose.shift + offset - direct) * width
            page.rotationY = pose.rotation
            page.cameraDistance = width * 8f
            page.pivotX = if (effect != PageEffect.CUBE) width / 2f else if (offset < 0) width.toFloat() else 0f
            page.pivotY = height / 2f
        }
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        posePages()
    }

    /** Only the visible page may be explored by screen readers and keyboards. */
    private fun updateAccessibility() {
        for (i in 0 until childCount) {
            val page = getChildAt(i) as ViewGroup
            page.importantForAccessibility =
                if (i == currentPage) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            page.descendantFocusability = if (i == currentPage) FOCUS_AFTER_DESCENDANTS else FOCUS_BLOCK_DESCENDANTS
        }
    }

    fun itemViewAt(x: Float, y: Float): View? = if (childCount == 0) null else currentPageView.itemViewAt(x, y)

    fun viewFor(itemId: String): View? =
        (0 until childCount).firstNotNullOfOrNull { (getChildAt(it) as WorkspacePageView).viewFor(itemId) }

    fun showHighlight(position: ItemPosition?, color: Int = 0) {
        for (i in 0 until childCount) {
            (getChildAt(i) as WorkspacePageView).showHighlight(position?.takeIf { it.pageIndex == i }, color)
        }
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(if (scroller.isFinished) currentPage * width else scroller.currX, 0)
            postInvalidateOnAnimation()
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                lastX = ev.x
                isPaging = !scroller.isFinished
                if (isPaging && childCount > 0) {
                    // Caught between the last and first page: continue from the real position of the new page.
                    scroller.forceFinished(true)
                    val turn = childCount * width
                    if (scrollX < currentPage * width - turn / 2) scrollTo(scrollX + turn, 0)
                    else if (scrollX > currentPage * width + turn / 2) scrollTo(scrollX - turn, 0)
                }
                velocity?.recycle()
                velocity = VelocityTracker.obtain().apply { addMovement(ev) }
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(ev)
                val dx = abs(ev.x - downX)
                if (!isPaging && dx > config.scaledPagingTouchSlop && dx > abs(ev.y - downY)) startPaging(ev.x)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> isPaging = false
        }
        return isPaging
    }

    private fun startPaging(x: Float) {
        isPaging = true
        lastX = x
        scroller.forceFinished(true)
        parent.requestDisallowInterceptTouchEvent(true)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        velocity?.addMovement(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                if (!isPaging && abs(ev.x - downX) > config.scaledPagingTouchSlop) startPaging(ev.x)
                if (isPaging) {
                    val limit = ((childCount - 1) * width).coerceAtLeast(0)
                    var delta = lastX - ev.x
                    val isPastEnd = scrollX + delta < 0 || scrollX + delta > limit
                    if (isPastEnd && !isEndless) delta /= 3f // resistance past the ends
                    if (isEndless) delta = delta.coerceIn(-width.toFloat() - scrollX, limit + width.toFloat() - scrollX)
                    scrollBy(delta.toInt(), 0)
                    lastX = ev.x
                }
            }
            MotionEvent.ACTION_UP -> {
                velocity?.computeCurrentVelocity(1000, config.scaledMaximumFlingVelocity.toFloat())
                val speed = velocity?.xVelocity ?: 0f
                val page = when {
                    speed < -FLING_VELOCITY -> currentPage + 1
                    speed > FLING_VELOCITY -> currentPage - 1
                    width > 0 -> (scrollX + width / 2).floorDiv(width)
                    else -> currentPage
                }
                isPaging = false
                snapToPage(page)
            }
            MotionEvent.ACTION_CANCEL -> {
                isPaging = false
                snapToPage(currentPage)
            }
        }
        return true
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec))
        val w = MeasureSpec.makeMeasureSpec(measuredWidth, MeasureSpec.EXACTLY)
        val h = MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY)
        for (i in 0 until childCount) getChildAt(i).measure(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) getChildAt(i).layout(i * width, 0, (i + 1) * width, height)
        posePages()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        scroller.forceFinished(true)
        scrollTo(currentPage * w, 0)
    }

    private companion object {
        const val FLING_VELOCITY = 800f
    }
}

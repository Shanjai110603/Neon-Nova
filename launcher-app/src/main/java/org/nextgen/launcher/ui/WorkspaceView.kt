package org.nextgen.launcher.ui

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.Scroller
import org.nextgen.launcher.core.model.AppInfo
import org.nextgen.launcher.core.model.WorkspaceItem
import org.nextgen.launcher.features.icons.IconEngine
import org.nextgen.launcher.features.widgets.WidgetManager
import kotlin.math.abs

/**
 * Paged workspace container supporting fluid multi-page horizontal scrolling,
 * page snapping physics, and page indicator tracking.
 */
class WorkspaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private val scroller = Scroller(context)
    private var velocityTracker: VelocityTracker? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val minFlingVelocity = ViewConfiguration.get(context).scaledMinimumFlingVelocity

    var currentPage = 0
        private set
    var pageCount = 3
        private set

    private var downX = 0f
    private var isDragging = false

    var onPageChangedListener: ((Int) -> Unit)? = null

    private val pages = mutableListOf<WorkspacePageView>()

    fun setupPages(
        count: Int,
        columns: Int = 5,
        rows: Int = 6
    ) {
        pageCount = count
        removeAllViews()
        pages.clear()

        for (i in 0 until count) {
            val pageView = WorkspacePageView(context, i, columns, rows)
            pages.add(pageView)
            addView(pageView)
        }
        requestLayout()
    }

    fun bindPageItems(
        allItems: List<WorkspaceItem>,
        allApps: List<AppInfo>,
        iconEngine: IconEngine,
        widgetManager: WidgetManager,
        onAppClick: (AppInfo) -> Unit,
        onAppLongClick: (AppInfo, android.view.View) -> Unit,
        onFolderClick: (WorkspaceItem.Folder) -> Unit
    ) {
        for (page in pages) {
            val pageItems = allItems.filter { it.position.pageIndex == page.pageIndex }
            page.bindItems(
                pageItems,
                allApps,
                iconEngine,
                widgetManager,
                onAppClick,
                onAppLongClick,
                onFolderClick
            )
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val w = measuredWidth
        val h = measuredHeight
        for (i in 0 until childCount) {
            getChildAt(i).measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = right - left
        val h = bottom - top
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val childLeft = i * w
            child.layout(childLeft, 0, childLeft + w, h)
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                isDragging = false
                if (!scroller.isFinished) scroller.abortAnimation()
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - downX
                if (abs(dx) > touchSlop) {
                    isDragging = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
            }
        }
        return isDragging
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain()
        velocityTracker?.addMovement(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = downX - event.x
                scrollTo((currentPage * width + dx).toInt().coerceIn(0, (pageCount - 1) * width), 0)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                velocityTracker?.computeCurrentVelocity(1000)
                val velocityX = velocityTracker?.xVelocity ?: 0f

                val targetPage = when {
                    velocityX < -minFlingVelocity && currentPage < pageCount - 1 -> currentPage + 1
                    velocityX > minFlingVelocity && currentPage > 0 -> currentPage - 1
                    else -> ((scrollX + width / 2) / width).coerceIn(0, pageCount - 1)
                }
                snapToPage(targetPage)
                velocityTracker?.recycle()
                velocityTracker = null
            }
        }
        return true
    }

    fun snapToPage(page: Int) {
        currentPage = page.coerceIn(0, pageCount - 1)
        val destX = currentPage * width
        val delta = destX - scrollX
        scroller.startScroll(scrollX, 0, delta, 0, 300)
        invalidate()
        onPageChangedListener?.invoke(currentPage)
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.currX, scroller.currY)
            postInvalidateOnAnimation()
        }
    }
}

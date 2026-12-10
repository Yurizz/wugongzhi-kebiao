package com.wgxy.kb

import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

/**
 * 一周一页，交给 ViewPager2 做跟手横滑。
 * 页面高度一致，天数（5 或 7）由每页自己的数据决定。
 */
class WeekPagerAdapter(
    maxWeek: Int,
    private val rowHeight: () -> Float,
    private val dataOf: (Int) -> TimetableData?,
    private val isCurrentWeek: (Int) -> Boolean,
    private val colorsOf: (TimetableData) -> Map<String, Int>,
    private val onCourseClick: (CourseItem) -> Unit,
) : RecyclerView.Adapter<WeekPagerAdapter.Holder>() {

    class Holder(val grid: WeekGridView) : RecyclerView.ViewHolder(grid)

    private val created = ArrayList<WeekGridView>()
    private var total = maxWeek

    fun setMaxWeek(n: Int) {
        if (n == total || n <= 0) return
        total = n
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = total

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val grid = WeekGridView(parent.context)
        grid.layoutParams = RecyclerView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        grid.setRowHeight(rowHeight())
        grid.onCourseClick = onCourseClick
        created.add(grid)
        return Holder(grid)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val week = position + 1
        val grid = holder.grid
        grid.setRowHeight(rowHeight())
        grid.onCourseClick = onCourseClick
        val d = dataOf(week)
        if (d == null) {
            grid.clearData()
        } else {
            grid.setData(d, isCurrentWeek(week), colorsOf(d))
        }
    }

    /** 行高变化后同步到已创建的页面 */
    fun refreshRowHeight() {
        created.forEach { it.setRowHeight(rowHeight()) }
    }
}

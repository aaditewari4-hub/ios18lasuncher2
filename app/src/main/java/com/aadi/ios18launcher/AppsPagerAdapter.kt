package com.aadi.ios18launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class AppsPagerAdapter(
    private val pages: List<List<AppInfo>>,
    private val onAppClick: (AppInfo, View) -> Unit
) : RecyclerView.Adapter<AppsPagerAdapter.PageViewHolder>() {

    class PageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val recyclerView: RecyclerView = view.findViewById(R.id.rvPageApps)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.page_app_grid, parent, false)
        return PageViewHolder(view)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        holder.recyclerView.layoutManager = GridLayoutManager(holder.itemView.context, 4)
        holder.recyclerView.adapter = AppGridAdapter(pages[position], true, onAppClick)
    }

    override fun getItemCount(): Int = pages.size
}

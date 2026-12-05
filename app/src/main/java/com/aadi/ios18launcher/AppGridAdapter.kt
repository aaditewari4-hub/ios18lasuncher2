package com.aadi.ios18launcher

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppGridAdapter(
    private var apps: List<AppInfo>,
    private val showLabels: Boolean = true,
    private val onAppClick: (AppInfo, View) -> Unit
) : RecyclerView.Adapter<AppGridAdapter.AppViewHolder>() {

    class AppViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivAppIcon)
        val tvLabel: TextView = view.findViewById(R.id.tvAppLabel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app_icon, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = apps[position]
        holder.ivIcon.setImageDrawable(app.icon)
        if (showLabels) {
            holder.tvLabel.visibility = View.VISIBLE
            holder.tvLabel.text = app.label
        } else {
            holder.tvLabel.visibility = View.GONE
        }

        holder.itemView.setOnClickListener { view ->
            view.animate()
                .scaleX(0.86f)
                .scaleY(0.86f)
                .setDuration(90)
                .withEndAction {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                    onAppClick(app, view)
                }
                .start()
        }
    }

    override fun getItemCount(): Int = apps.size

    fun updateApps(newApps: List<AppInfo>) {
        apps = newApps
        notifyDataSetChanged()
    }
}

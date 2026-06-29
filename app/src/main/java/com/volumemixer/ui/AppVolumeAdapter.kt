package com.volumemixer.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.volumemixer.databinding.ItemAppVolumeBinding
import com.volumemixer.model.ActiveApp

class AppVolumeAdapter(
    private val onVolumeChanged: (ActiveApp, Int) -> Unit,
    private val onMuteToggled:   (ActiveApp, Boolean) -> Unit
) : ListAdapter<ActiveApp, AppVolumeAdapter.VH>(DIFF) {

    inner class VH(val binding: ItemAppVolumeBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(app: ActiveApp) {
            with(binding) {
                // App icon & name
                if (app.icon != null) ivAppIcon.setImageDrawable(app.icon)
                else ivAppIcon.setImageResource(android.R.drawable.sym_def_app_icon)
                tvAppName.text = app.appName

                // Volume slider — suppress listener while programmatically setting value
                slider.removeCallbacks(null)
                slider.value = app.volumePercent.toFloat().coerceIn(0f, 100f)

                slider.addOnChangeListener { _, value, fromUser ->
                    if (fromUser) onVolumeChanged(app, value.toInt())
                }

                // Mute button state
                updateMuteButton(app.isMuted)
                btnMute.setOnClickListener {
                    val newMuted = !app.isMuted
                    app.isMuted = newMuted
                    updateMuteButton(newMuted)
                    onMuteToggled(app, newMuted)
                }

                // Volume label
                tvVolumeValue.text = "${app.volumePercent}%"
                slider.addOnChangeListener { _, value, _ ->
                    tvVolumeValue.text = "${value.toInt()}%"
                }
            }
        }

        private fun updateMuteButton(muted: Boolean) {
            binding.btnMute.setIconResource(
                if (muted) android.R.drawable.ic_lock_silent_mode
                else       android.R.drawable.ic_lock_silent_mode_off
            )
            binding.btnMute.alpha = if (muted) 0.5f else 1.0f
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemAppVolumeBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) = holder.bind(getItem(position))

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ActiveApp>() {
            override fun areItemsTheSame(a: ActiveApp, b: ActiveApp) = a.uid == b.uid
            override fun areContentsTheSame(a: ActiveApp, b: ActiveApp) =
                a.volumePercent == b.volumePercent && a.isMuted == b.isMuted
        }
    }
}

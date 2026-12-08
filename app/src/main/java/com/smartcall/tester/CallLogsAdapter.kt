package com.smartcall.tester

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CallLogsAdapter(
    private var records: List<CallRecord>,
    private val onOpenContact: ((CallRecord) -> Unit)? = null
) : RecyclerView.Adapter<CallLogsAdapter.CallLogViewHolder>() {

    inner class CallLogViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardLayout: View = view.findViewById(R.id.cardCallRecord)
        val tvAvatar: TextView = view.findViewById(R.id.tvCallAvatar)
        val tvName: TextView = view.findViewById(R.id.tvCallName)
        val tvNumber: TextView = view.findViewById(R.id.tvCallNumber)
        val tvActionBadge: TextView = view.findViewById(R.id.tvCallActionBadge)
        val tvTime: TextView = view.findViewById(R.id.tvCallTime)
        val tvRelativeDate: TextView = view.findViewById(R.id.tvCallRelativeDate)
        val ivOpenContact: ImageView = view.findViewById(R.id.ivOpenContact)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CallLogViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_call_log, parent, false)
        return CallLogViewHolder(view)
    }

    override fun onBindViewHolder(holder: CallLogViewHolder, position: Int) {
        val item = records[position]

        val displayName = if (item.contactName.isNotBlank() && item.contactName != "לא מזוהה") {
            item.contactName
        } else {
            PhoneNormalizer.formatForDisplay(item.rawNumber)
        }
        holder.tvName.text = displayName

        val formattedNum = PhoneNormalizer.formatForDisplay(item.normalizedNumber.ifEmpty { item.rawNumber })
        holder.tvNumber.text = formattedNum

        val initial = if (displayName.isNotBlank()) displayName.trim().take(1) else "?"
        holder.tvAvatar.text = initial

        if (item.isForwarded) {
            holder.tvActionBadge.text = "↪️ הופנה"
            holder.tvActionBadge.setTextColor(0xFFEF4444.toInt()) // Red
        } else {
            holder.tvActionBadge.text = "🔔 צלצל"
            holder.tvActionBadge.setTextColor(0xFF10B981.toInt()) // Green
        }

        holder.tvTime.text = item.getTimeFormatted()
        holder.tvRelativeDate.text = item.getRelativeTimeFormatted()

        val openAction = {
            onOpenContact?.invoke(item)
        }
        holder.cardLayout.setOnClickListener { openAction() }
        holder.ivOpenContact.setOnClickListener { openAction() }
    }

    override fun getItemCount(): Int = records.size

    fun updateData(newRecords: List<CallRecord>) {
        records = newRecords
        notifyDataSetChanged()
    }
}

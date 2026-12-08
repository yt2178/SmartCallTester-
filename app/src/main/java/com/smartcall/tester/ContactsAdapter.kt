package com.smartcall.tester

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ContactsAdapter(
    private var allContacts: List<ContactItem>,
    private val onSelectionChanged: (ContactItem, Boolean) -> Unit,
    private val onDeleteCustom: ((ContactItem) -> Unit)? = null,
    private val onOpenContact: ((ContactItem) -> Unit)? = null
) : RecyclerView.Adapter<ContactsAdapter.ContactViewHolder>() {

    private var filteredContacts: MutableList<ContactItem> = allContacts.toMutableList()

    inner class ContactViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvAvatar: TextView = view.findViewById(R.id.tvAvatar)
        val tvContactName: TextView = view.findViewById(R.id.tvContactName)
        val tvContactNumber: TextView = view.findViewById(R.id.tvContactNumber)
        val tvCustomBadge: TextView = view.findViewById(R.id.tvCustomBadge)
        val btnDeleteCustom: ImageButton = view.findViewById(R.id.btnDeleteCustom)
        val cbSelect: CheckBox = view.findViewById(R.id.cbSelect)
        val layoutCheckbox: View = view.findViewById(R.id.layoutCheckbox)
        val layoutContactDetails: View = view.findViewById(R.id.layoutContactDetails)
        val cardLayout: View = view.findViewById(R.id.cardLayout)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_contact, parent, false)
        return ContactViewHolder(view)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val contact = filteredContacts[position]

        holder.tvContactName.text = contact.name
        holder.tvContactNumber.text = PhoneNormalizer.formatForDisplay(contact.rawNumber)

        // יצירת אות ראשונה עבור האווטאר
        val initial = if (contact.name.isNotBlank()) contact.name.trim().take(1) else "?"
        holder.tvAvatar.text = initial

        // תגית למספר ידני וכפתור מחיקה
        if (contact.isCustom) {
            holder.tvCustomBadge.visibility = View.VISIBLE
            holder.btnDeleteCustom.visibility = View.VISIBLE
            holder.btnDeleteCustom.setOnClickListener {
                onDeleteCustom?.invoke(contact)
            }
        } else {
            holder.tvCustomBadge.visibility = View.GONE
            holder.btnDeleteCustom.visibility = View.GONE
            holder.btnDeleteCustom.setOnClickListener(null)
        }

        // הסרת הליסנר לפני עדכון הסטטוס למניעת אירועים מיותרים
        holder.cbSelect.setOnCheckedChangeListener(null)
        holder.cbSelect.isChecked = contact.isSelected

        val toggleAction = {
            val newState = !contact.isSelected
            contact.isSelected = newState
            holder.cbSelect.isChecked = newState
            onSelectionChanged(contact, newState)
        }

        // לחיצה על שטח תיבת הסימון מסמנת/מבטלת סימון
        holder.layoutCheckbox.setOnClickListener {
            toggleAction()
        }

        // לחיצה על פרטי איש הקשר (שם, מספר, אווטאר) פותחת את כרטיס איש הקשר במכשיר!
        val openAction = {
            onOpenContact?.invoke(contact)
        }
        holder.layoutContactDetails.setOnClickListener {
            openAction()
        }
        holder.tvAvatar.setOnClickListener {
            openAction()
        }
    }

    override fun getItemCount(): Int = filteredContacts.size

    fun updateData(newList: List<ContactItem>) {
        allContacts = newList
        filteredContacts = newList.toMutableList()
        notifyDataSetChanged()
    }

    fun filter(query: String) {
        val trimmed = query.trim().lowercase()
        filteredContacts = if (trimmed.isEmpty()) {
            allContacts.toMutableList()
        } else {
            allContacts.filter {
                it.name.lowercase().contains(trimmed) ||
                it.rawNumber.contains(trimmed) ||
                it.normalizedNumber.contains(trimmed)
            }.toMutableList()
        }
        notifyDataSetChanged()
    }

    fun selectAll(select: Boolean) {
        allContacts.forEach {
            it.isSelected = select
            onSelectionChanged(it, select)
        }
        notifyDataSetChanged()
    }

    fun getSelectedCount(): Int {
        return allContacts.count { it.isSelected }
    }

    fun getTotalCount(): Int {
        return allContacts.size
    }
}

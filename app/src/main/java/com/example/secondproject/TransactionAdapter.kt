package com.example.secondproject

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TransactionAdapter(private val transactions: List<Transaction>) :
    RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    class TransactionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val typeIcon: TextView = view.findViewById(R.id.typeIcon)
        val description: TextView = view.findViewById(R.id.transactionDescription)
        val date: TextView = view.findViewById(R.id.transactionDate)
        val amount: TextView = view.findViewById(R.id.transactionAmount)
        val transactionIdLayout: LinearLayout = view.findViewById(R.id.transactionIdLayout)
        val transactionIdText: TextView = view.findViewById(R.id.transactionIdText)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.transaction_item, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val transaction = transactions[position]

        holder.typeIcon.text = when(transaction.type) {
            "add" -> "💰"
            "send" -> "📤"
            "cashout" -> "💵"
            else -> "💳"
        }

        holder.description.text = transaction.description
        holder.date.text = transaction.date

        val sign = if (transaction.type == "add") "+" else "-"
        holder.amount.text = "$sign$${String.format("%.0f", transaction.amount)}"

        val color = if (transaction.type == "add") {
            android.graphics.Color.parseColor("#10B981")
        } else {
            android.graphics.Color.parseColor("#EF4444")
        }
        holder.amount.setTextColor(color)

        // Show transaction ID
        if (transaction.transactionId!!.isNotEmpty()) {
            holder.transactionIdLayout.visibility = View.VISIBLE
            holder.transactionIdText.text = "ID: ${transaction.transactionId}"
        } else {
            holder.transactionIdLayout.visibility = View.GONE
        }
    }

    override fun getItemCount() = transactions.size
}
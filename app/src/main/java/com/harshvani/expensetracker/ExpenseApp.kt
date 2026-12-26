package com.harshvani.expensetracker

import android.app.Application
import com.harshvani.expensetracker.data.ExpenseDatabase
import com.harshvani.expensetracker.data.ExpenseRepository

class ExpenseApp : Application() {
    val repository by lazy { ExpenseRepository(ExpenseDatabase.create(this)) }

    override fun onCreate() {
        super.onCreate()
        AutoBackup.schedule(this)
    }
}

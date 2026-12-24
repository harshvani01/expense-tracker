package com.harshvani.expensetracker

import android.content.Context
import android.content.SharedPreferences

val Context.settings: SharedPreferences
    get() = getSharedPreferences("settings", Context.MODE_PRIVATE)

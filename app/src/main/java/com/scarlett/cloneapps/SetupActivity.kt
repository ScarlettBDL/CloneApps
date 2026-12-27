package com.scarlett.cloneapps

import android.app.Activity
import android.os.Bundle

class SetupActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Space.finishSetup(this, intent)
        finish()
    }
}

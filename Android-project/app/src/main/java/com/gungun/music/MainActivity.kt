package com.gungun.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.gungun.music.ui.GungunAppRoot
import com.gungun.music.ui.GungunViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: GungunViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GungunAppRoot(viewModel = viewModel)
        }
    }
}

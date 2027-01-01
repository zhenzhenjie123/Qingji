package com.example.qingji

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.qingji.data.QingjiRepository
import com.example.qingji.ui.QingjiRoot
import com.example.qingji.ui.theme.QingjiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val repository = QingjiRepository(applicationContext)
        setContent {
            QingjiTheme {
                QingjiRoot(repository)
            }
        }
    }
}

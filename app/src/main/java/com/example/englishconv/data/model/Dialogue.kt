package com.example.englishconv.data.model

data class Dialogue(
    val id: String,
    val category: String,
    val title: String,
    val level: String,
    val turns: List<Turn>
)

package com.example.englishconv.data.repository

import android.content.Context
import com.example.englishconv.data.model.Dialogue
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class DialogueRepository(private val context: Context) {

    private val gson = Gson()

    fun loadAllDialogues(): List<Dialogue> {
        val files = context.assets.list("dialogues") ?: return emptyList()
        return files
            .filter { it.endsWith(".json") }
            .mapNotNull { loadDialogue("dialogues/$it") }
            .sortedBy { it.id }
    }

    fun loadByCategory(category: String): List<Dialogue> {
        return loadAllDialogues().filter { it.category == category }
    }

    fun loadById(id: String): Dialogue? {
        return loadAllDialogues().find { it.id == id }
    }

    private fun loadDialogue(path: String): Dialogue? {
        return try {
            val json = context.assets.open(path).bufferedReader().use { it.readText() }
            gson.fromJson(json, Dialogue::class.java)
        } catch (e: Exception) {
            null
        }
    }

    fun getCategories(): List<CategoryInfo> = listOf(
        CategoryInfo("daily", "Daily Conversations", "일상 대화"),
        CategoryInfo("movie", "Movie & Drama Lines", "영화/드라마 명대사"),
        CategoryInfo("travel", "Travel English", "여행 영어"),
        CategoryInfo("business", "Business Basic", "기초 비즈니스 영어"),
    )
}

data class CategoryInfo(
    val id: String,
    val titleEn: String,
    val titleKo: String
)

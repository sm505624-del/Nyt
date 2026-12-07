package com.example.data

import com.example.model.CartoonProjectData
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object ProjectSerializer {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val projectAdapter by lazy {
        moshi.adapter(CartoonProjectData::class.java).indent("  ")
    }

    fun toJson(project: CartoonProjectData): String {
        return projectAdapter.toJson(project)
    }

    fun fromJson(json: String): CartoonProjectData? {
        return try {
            projectAdapter.fromJson(json)
        } catch (_: Exception) {
            null
        }
    }
}

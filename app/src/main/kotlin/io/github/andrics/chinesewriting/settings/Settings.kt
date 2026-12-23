package io.github.andrics.chinesewriting.settings

import io.github.andrics.chinesewriting.core.ink.PenInput
import io.github.andrics.chinesewriting.core.practice.Strictness
import kotlinx.serialization.Serializable

enum class ThemeMode { System, Light, Dark }

/** The guide lines inside a writing square. */
enum class GridStyle { Rice, Field, Nine, Plain }

/** What stays on the page after a correct stroke. */
enum class InkStyle { Model, Handwriting }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = false,
    val grid: GridStyle = GridStyle.Rice,
    val ink: InkStyle = InkStyle.Model,
    val strictness: Strictness = Strictness.Normal,
    val penInput: PenInput = PenInput.Auto,
    val leftHanded: Boolean = false,
    val animationSpeed: Float = 1f,
    val autoAdvance: Boolean = false,
    val speakOnFinish: Boolean = true,
    val haptics: Boolean = true,
    val dailyGoal: Int = 20,
)
